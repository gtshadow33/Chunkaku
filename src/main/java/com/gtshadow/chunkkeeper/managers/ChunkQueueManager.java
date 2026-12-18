package com.gtshadow.chunkkeeper.managers;

import com.gtshadow.chunkkeeper.config.ChunkKeeperConfig;
import com.gtshadow.chunkkeeper.models.Player;
import com.gtshadow.chunkkeeper.storage.PlayerStorage;
import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import org.slf4j.Logger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

public final class ChunkQueueManager {

    private static final Logger LOGGER = LogUtils.getLogger();

    // Cola FIFO de trabajos pendientes
    private static final Queue<ChunkTask> COLA = new ArrayDeque<>();

    // Comprobados en disco: falta generarlos
    private static final Queue<ChunkTask> LISTOS = new ArrayDeque<>();

    // Lecturas de disco en curso; SESION descarta las de una partida anterior
    private static int enConsulta = 0;
    private static int sesion = 0;

    // Chunks pendientes, en proceso o ya completados
    private static final Set<ChunkKey> REGISTRADOS = new HashSet<>();

    // Chunks que actualmente están procesándose
    private static final Map<ChunkTask, Integer> EN_PROCESO = new HashMap<>();

    // Ticket que mantiene el chunk cargando sin bloquear el hilo principal
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("chunkkeeper", Comparator.comparingLong(ChunkPos::toLong));

    private static final int MAX_EN_VUELO = 16;
    private static final int TIMEOUT_TICKS = 20 * 60;

    // Estadísticas de la sesión
    private static int totalEncolados = 0;
    private static int completados = 0;
    private static int errores = 0;
    private static int omitidos = 0;

    private ChunkQueueManager() {}

    // =====================================================
    // TICK PRINCIPAL
    // =====================================================

    public static void tick(MinecraftServer server) {

        if (server == null) {
            return;
        }

        // También con la generación detenida, para liberar tickets
        revisarEnProceso(server);

        if (!ChunkManager.estaGenerando()) {
            return;
        }

        // Cada 5 segundos actualizamos las posiciones
        if (server.getTickCount() % 100 == 0) {
            actualizarCola(server);
        }

        consultarDisco(server);

        if (server.getTickCount() % ChunkKeeperConfig.INTERVALO_TICKS.get() == 0) {
            procesarCola(server);
        }
    }

    // =====================================================
    // ACTUALIZAR COLA
    // =====================================================

    private static void actualizarCola(MinecraftServer server) {

        // Posiciones de jugadores conectados
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            encolar(player.serverLevel(), player.chunkPosition());
        }

        // Posiciones guardadas
        for (Player guardado : PlayerStorage.cargarVigentes(server)) {

            ResourceLocation dimension = guardado.dimension() == null
                    ? null
                    : ResourceLocation.tryParse(guardado.dimension());

            if (dimension == null) {
                continue;
            }

            ServerLevel level = server.getLevel(
                    ResourceKey.create(Registries.DIMENSION, dimension)
            );

            if (level != null) {
                encolar(
                        level,
                        new ChunkPos(
                                guardado.x() >> 4,
                                guardado.z() >> 4
                        )
                );
            }
        }
    }

    private static void encolar(ServerLevel level, ChunkPos centro) {

        int radio = ChunkKeeperConfig.RADIO_CHUNKS.get();

        List<ChunkTask> candidatos = new ArrayList<>();

        for (int x = -radio; x <= radio; x++) {
            for (int z = -radio; z <= radio; z++) {

                int chunkX = centro.x + x;
                int chunkZ = centro.z + z;

                if (level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                    continue;
                }

                ChunkKey key = new ChunkKey(
                        level.dimension(),
                        ChunkPos.asLong(chunkX, chunkZ)
                );

                if (!REGISTRADOS.contains(key)) {
                    candidatos.add(new ChunkTask(level.dimension(), chunkX, chunkZ, key));
                }
            }
        }

        // Del centro hacia fuera
        candidatos.sort(Comparator.comparingInt(t ->
                (t.x() - centro.x) * (t.x() - centro.x)
                        + (t.z() - centro.z) * (t.z() - centro.z)));

        for (ChunkTask tarea : candidatos) {
            REGISTRADOS.add(tarea.key());
            COLA.add(tarea);
            totalEncolados++;
        }
    }

    // =====================================================
    // COMPROBAR EN DISCO
    // =====================================================

    private static void consultarDisco(MinecraftServer server) {

        while (!COLA.isEmpty() && enConsulta + LISTOS.size() < MAX_EN_VUELO) {

            ChunkTask tarea = COLA.poll();
            ServerLevel level = server.getLevel(tarea.dimension());

            if (level == null
                    || level.getChunkSource().getChunkNow(tarea.x(), tarea.z()) != null) {

                REGISTRADOS.remove(tarea.key());
                omitidos++;
                continue;
            }

            int sesionActual = sesion;
            enConsulta++;

            // Lee el NBT sin cargar el chunk; la respuesta vuelve al hilo principal
            level.getChunkSource().chunkMap
                    .read(new ChunkPos(tarea.x(), tarea.z()))
                    .whenCompleteAsync((nbt, error) -> {

                        if (sesionActual != sesion) {
                            return;
                        }

                        enConsulta--;

                        if (error != null) {
                            errores++;
                            REGISTRADOS.remove(tarea.key());

                            LOGGER.error(
                                    "[ChunkKeeper][ERROR] Could not read chunk {}, {}",
                                    tarea.x(),
                                    tarea.z(),
                                    error
                            );

                            return;
                        }

                        boolean generado = nbt
                                .map(tag -> tag.getString("Status").equals("minecraft:full"))
                                .orElse(false);

                        if (generado) {
                            // Se queda en REGISTRADOS para no volver a leerlo
                            omitidos++;
                        } else {
                            LISTOS.add(tarea);
                        }
                    }, server);
        }
    }

    // =====================================================
    // PROCESAR COLA
    // =====================================================

    private static void procesarCola(MinecraftServer server) {

        int limite = ChunkKeeperConfig.CHUNKS_POR_TICK.get();
        int solicitados = 0;

        while (solicitados < limite
                && !LISTOS.isEmpty()
                && EN_PROCESO.size() < MAX_EN_VUELO) {

            ChunkTask tarea = LISTOS.poll();
            ServerLevel level = server.getLevel(tarea.dimension());

            if (level == null
                    || level.getChunkSource().getChunkNow(tarea.x(), tarea.z()) != null) {

                REGISTRADOS.remove(tarea.key());
                omitidos++;
                continue;
            }

            ChunkPos pos = new ChunkPos(tarea.x(), tarea.z());
            level.getChunkSource().addRegionTicket(TICKET, pos, 0, pos);
            EN_PROCESO.put(tarea, server.getTickCount());
            solicitados++;
        }
    }

    private static void revisarEnProceso(MinecraftServer server) {

        var iterador = EN_PROCESO.entrySet().iterator();

        while (iterador.hasNext()) {

            var entrada = iterador.next();
            ChunkTask tarea = entrada.getKey();
            ServerLevel level = server.getLevel(tarea.dimension());

            boolean listo = level != null
                    && level.getChunkSource().getChunkNow(tarea.x(), tarea.z()) != null;

            boolean caducado =
                    server.getTickCount() - entrada.getValue() > TIMEOUT_TICKS;

            if (!listo && !caducado) {
                continue;
            }

            if (level != null) {
                ChunkPos pos = new ChunkPos(tarea.x(), tarea.z());
                level.getChunkSource().removeRegionTicket(TICKET, pos, 0, pos);
            }

            if (listo) {
                completados++;
            } else {
                errores++;
                REGISTRADOS.remove(tarea.key());

                LOGGER.warn(
                        "[ChunkKeeper][WARN] Timeout on chunk {}, {}",
                        tarea.x(),
                        tarea.z()
                );
            }

            iterador.remove();
        }
    }

    // =====================================================
    // LIMPIEZA
    // =====================================================

    public static void limpiar() {

        COLA.clear();
        LISTOS.clear();
        enConsulta = 0;
        sesion++;
        REGISTRADOS.clear();
        EN_PROCESO.clear();

        totalEncolados = 0;
        completados = 0;
        errores = 0;
        omitidos = 0;
    }

    // =====================================================
    // CONSULTAS
    // =====================================================

    public static int trabajosPendientes() {
        return COLA.size() + LISTOS.size() + enConsulta;
    }

    public static int trabajosRegistrados() {
        return REGISTRADOS.size();
    }

    public static int trabajosEnProceso() {
        return EN_PROCESO.size();
    }

    public static int trabajosCompletados() {
        return completados;
    }

    public static int trabajosFallidos() {
        return errores;
    }

    public static int trabajosTotales() {
        return totalEncolados;
    }

    public static int trabajosOmitidos() {
        return omitidos;
    }

    // =====================================================
    // MODELOS INTERNOS
    // =====================================================

    private record ChunkKey(
            ResourceKey<Level> dimension,
            long posicion
    ) {}

    private record ChunkTask(
            ResourceKey<Level> dimension,
            int x,
            int z,
            ChunkKey key
    ) {}
}