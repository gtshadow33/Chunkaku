package com.gtshadow.chunkaku.managers;

import com.gtshadow.chunkaku.config.ChunkakuConfig;
import com.gtshadow.chunkaku.models.Player;
import com.gtshadow.chunkaku.storage.PlayerStorage;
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
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;


public final class ChunkQueueManager {

    private static final Logger LOGGER = LogUtils.getLogger();


    // =====================================================
    // 1. COLAS Y TURNOS DE LOS JUGADORES
    // =====================================================

    // UUID -> chunks pendientes de consultar en disco.
    private static final Map<UUID, Queue<ChunkTask>> COLAS =
            new HashMap<>();

    // UUID -> chunks que ya se han consultado y están listos
    // para solicitar su generación.
    private static final Map<UUID, Queue<ChunkTask>> LISTOS =
            new HashMap<>();

    // Jugadores que tienen un turno pendiente para consultar disco.
    private static final Queue<UUID> TURNOS_CONSULTA =
            new ArrayDeque<>();

    // Jugadores que tienen un turno pendiente para generar chunks.
    private static final Queue<UUID> TURNOS_GENERACION =
            new ArrayDeque<>();


    // Impiden que un jugador aparezca varias veces
    // en la misma cola de turnos.
    private static final Set<UUID> EN_TURNO_CONSULTA =
            new HashSet<>();

    private static final Set<UUID> EN_TURNO_GENERACION =
            new HashSet<>();


    // =====================================================
    // 2. CONTROL DE LOS CHUNKS
    // =====================================================

    // Chunks registrados para evitar duplicados entre jugadores.
    private static final Set<ChunkKey> REGISTRADOS =
            new HashSet<>();

    // Chunks cuya generación ya se ha solicitado.
    // Guarda también el tick en el que se solicitó.
    private static final Map<ChunkTask, Integer> EN_PROCESO =
            new HashMap<>();

    // Última posición procesada de cada jugador.
    private static final Map<UUID, PlayerCenter> ULTIMAS_POSICIONES =
            new HashMap<>();

    // Número de consultas de disco que siguen ejecutándose.
    private static int enConsulta = 0;

    // Identificador de sesión para invalidar consultas antiguas.
    private static int sesion = 0;

    // Último radio global utilizado para actualizar las posiciones.
    private static int ultimoRadio = -1;


    // =====================================================
    // 3. CONFIGURACIÓN INTERNA
    // =====================================================

    // Ticket utilizado para mantener cargados los chunks
    // mientras Minecraft realiza su generación.
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create(
                    "chunkaku",
                    Comparator.comparingLong(ChunkPos::toLong)
            );


    // =====================================================
    // 4. ESTADÍSTICAS
    // =====================================================

    private static int totalEncolados = 0;
    private static int completados = 0;
    private static int omitidosCargados = 0;
    private static int omitidosDisco = 0;
    private static int errores = 0;


    private ChunkQueueManager() {}


    // =====================================================
    // 5. TICK PRINCIPAL
    // =====================================================

    public static void tick(MinecraftServer server) {

        if (server == null) {
            return;
        }

        // Comprobar si los chunks solicitados ya terminaron
        // o si han superado el tiempo máximo de espera.
        revisarEnProceso(server);

        // Si Chunkaku está detenido, no se añaden nuevos trabajos.
        if (!ChunkManager.estaGenerando()) {
            return;
        }

        // Detener temporalmente el trabajo si hay demasiado lag.
        if (hayLag(server)) {
            return;
        }

        // Actualizar las posiciones de los jugadores
        // cada cierto número de ticks.
        int intervalo =
                ChunkakuConfig.INTERVALO_ACTUALIZACION_TICKS.get();

        if (server.getTickCount() % intervalo == 0) {
            actualizarCola(server);
        }

        // Consultar el disco siempre que haya capacidad disponible.
        consultarDisco(server);

        // Solicitar nuevas generaciones según el intervalo configurado.
        if (server.getTickCount()
                % ChunkakuConfig.INTERVALO_TICKS.get() == 0) {

            procesarColas(server);
        }
    }


    // =====================================================
    // 6. CONTROL DE RENDIMIENTO
    // =====================================================

    private static boolean hayLag(MinecraftServer server) {

        // Minecraft devuelve nanosegundos.
        // Convertimos a milisegundos para compararlos con MAX_MSPT.
        double mspt =
                server.getAverageTickTimeNanos() / 1_000_000.0;

        return mspt > ChunkakuConfig.MAX_MSPT.get();
    }


    // =====================================================
    // 7. ACTUALIZAR POSICIONES DE LOS JUGADORES
    // =====================================================

    private static void actualizarCola(MinecraftServer server) {

        int radio = ChunkakuConfig.RADIO_CHUNKS.get();

        // Contiene las posiciones que se van a procesar.
        // UUID -> posición y dimensión.
        Map<UUID, PlayerCenter> jugadores = new LinkedHashMap<>();


        // -------------------------------------------------
        // 7.1. Obtener jugadores conectados
        // -------------------------------------------------

        // Su posición actual tiene prioridad sobre la guardada.
        for (ServerPlayer player :
                server.getPlayerList().getPlayers()) {

            jugadores.put(
                    player.getUUID(),
                    new PlayerCenter(
                            player.serverLevel().dimension(),
                            player.chunkPosition().x,
                            player.chunkPosition().z
                    )
            );
        }


        // -------------------------------------------------
        // 7.2. Obtener jugadores desconectados
        // -------------------------------------------------

        for (Player guardado :
                PlayerStorage.cargarVigentes(server)) {

            // Si ya está conectado, utilizamos su posición actual.
            if (jugadores.containsKey(guardado.uuid())) {
                continue;
            }

            // Convertir la dimensión guardada en texto
            // a un identificador de Minecraft.
            ResourceLocation dimension =
                    guardado.dimension() == null
                            ? null
                            : ResourceLocation.tryParse(
                                    guardado.dimension()
                            );

            if (dimension == null) {
                continue;
            }

            // Crear la clave que identifica la dimensión.
            ResourceKey<Level> dimensionKey =
                    ResourceKey.create(
                            Registries.DIMENSION,
                            dimension
                    );

            // Comprobar que la dimensión existe en el servidor.
            ServerLevel level = server.getLevel(dimensionKey);

            if (level == null) {
                continue;
            }

            // Convertir las coordenadas de bloques a chunks.
            jugadores.put(
                    guardado.uuid(),
                    new PlayerCenter(
                            dimensionKey,
                            guardado.x() >> 4,
                            guardado.z() >> 4
                    )
            );
        }


        // Quitar de las colas lo que ya no está cerca de nadie.
        purgarLejanos(jugadores.values(), radio);

        // Olvidar a quien ya no cuenta, para volver a encolar
        // su zona si regresa a la misma posición.
        ULTIMAS_POSICIONES.keySet().retainAll(jugadores.keySet());


        // -------------------------------------------------
        // 7.3. Comprobar qué jugadores necesitan actualizarse
        // -------------------------------------------------

        for (Map.Entry<UUID, PlayerCenter> entrada :
                jugadores.entrySet()) {

            UUID uuid = entrada.getKey();
            PlayerCenter centro = entrada.getValue();

            // Recuperar la última posición procesada.
            PlayerCenter anterior =
                    ULTIMAS_POSICIONES.get(uuid);

            // Si la posición y el radio no han cambiado,
            // no necesitamos volver a encolar esa zona.
            if (centro.equals(anterior)
                    && ultimoRadio == radio) {
                continue;
            }

            // Recuperar la dimensión correspondiente.
            ServerLevel level = server.getLevel(
                    centro.dimension()
            );

            if (level == null) {
                continue;
            }

            // Añadir los chunks de la nueva zona a la cola.
            encolar(
                    uuid,
                    level,
                    new ChunkPos(centro.x(), centro.z())
            );

            // Guardar la nueva posición procesada.
            ULTIMAS_POSICIONES.put(uuid, centro);
        }

        // Actualizar el último radio utilizado globalmente.
        ultimoRadio = radio;
    }


    // Descarta tareas pendientes fuera del radio de todos los
    // jugadores. No borra nada del mundo.
    private static void purgarLejanos(
            Collection<PlayerCenter> centros,
            int radio) {

        for (var colas : List.of(COLAS, LISTOS)) {
            for (Queue<ChunkTask> cola : colas.values()) {

                cola.removeIf(t -> {

                    boolean util = centros.stream().anyMatch(c ->
                            c.dimension().equals(t.dimension())
                            && Math.abs(c.x() - t.x()) <= radio
                            && Math.abs(c.z() - t.z()) <= radio);

                    if (!util) {
                        REGISTRADOS.remove(t.key());
                        totalEncolados--;
                    }

                    return !util;
                });
            }
        }
    }


    // =====================================================
    // 8. GENERAR CANDIDATOS DE CHUNKS
    // =====================================================

    private static void encolar(
            UUID uuid,
            ServerLevel level,
            ChunkPos centro) {

        int radio = ChunkakuConfig.RADIO_CHUNKS.get();

        List<ChunkTask> candidatos = new ArrayList<>();


        // -------------------------------------------------
        // 8.1. Recorrer la cuadrícula alrededor del jugador
        // -------------------------------------------------

        for (int x = -radio; x <= radio; x++) {

            for (int z = -radio; z <= radio; z++) {

                int chunkX = centro.x + x;
                int chunkZ = centro.z + z;

                // Ignorar chunks que ya están cargados o existen.
                if (level.getChunkSource()
                        .hasChunk(chunkX, chunkZ)) {
                    continue;
                }

                // Identificar el chunk por dimensión y posición.
                ChunkKey key = new ChunkKey(
                        level.dimension(),
                        ChunkPos.asLong(chunkX, chunkZ)
                );

                // Solo añadirlo si todavía no está registrado.
                if (!REGISTRADOS.contains(key)) {

                    candidatos.add(
                            new ChunkTask(
                                    uuid,
                                    level.dimension(),
                                    chunkX,
                                    chunkZ,
                                    key
                            )
                    );
                }
            }
        }


        // -------------------------------------------------
        // 8.2. Ordenar los chunks del centro hacia fuera
        // -------------------------------------------------

        candidatos.sort(Comparator.comparingLong(t -> {

            long dx = (long) t.x() - centro.x;
            long dz = (long) t.z() - centro.z;

            // Distancia al cuadrado.
            // No hace falta calcular la raíz cuadrada.
            return dx * dx + dz * dz;
        }));


        // -------------------------------------------------
        // 8.3. Añadir candidatos a la cola del jugador
        // -------------------------------------------------

        Queue<ChunkTask> cola = COLAS.computeIfAbsent(
                uuid,
                k -> new ArrayDeque<>()
        );

        for (ChunkTask tarea : candidatos) {

            // add() devuelve true únicamente si el chunk
            // no estaba registrado anteriormente.
            if (REGISTRADOS.add(tarea.key())) {

                cola.add(tarea);
                totalEncolados++;
            }
        }

        // Si el jugador tiene trabajo pendiente,
        // asegurarnos de que tenga un turno de consulta.
        registrarTurnoConsulta(uuid);
    }


    // =====================================================
    // 9. REGISTRO DE TURNOS DE LOS JUGADORES
    // =====================================================

    private static void registrarTurnoConsulta(UUID uuid) {

        Queue<ChunkTask> cola = COLAS.get(uuid);

        // Un jugador solo necesita un turno si tiene trabajo.
        // El Set evita que aparezca repetido en la cola.
        if (cola != null
                && !cola.isEmpty()
                && EN_TURNO_CONSULTA.add(uuid)) {

            // Añadir al final para respetar el orden FIFO.
            TURNOS_CONSULTA.add(uuid);
        }
    }


    private static void registrarTurnoGeneracion(UUID uuid) {

        Queue<ChunkTask> cola = LISTOS.get(uuid);

        if (cola != null
                && !cola.isEmpty()
                && EN_TURNO_GENERACION.add(uuid)) {

            TURNOS_GENERACION.add(uuid);
        }
    }


    // =====================================================
    // 10. CONSULTAR SI LOS CHUNKS EXISTEN EN DISCO
    // =====================================================

    private static void consultarDisco(MinecraftServer server) {

        // No iniciar nuevas consultas si hemos alcanzado
        // el límite global de trabajos simultáneos.
        while (!TURNOS_CONSULTA.isEmpty()
                && enConsulta + trabajosListos()
                + EN_PROCESO.size()
                < ChunkakuConfig.MAX_EN_VUELO.get()) {

            // Obtener el siguiente jugador por orden de turno.
            UUID uuid = TURNOS_CONSULTA.poll();

            EN_TURNO_CONSULTA.remove(uuid);

            Queue<ChunkTask> cola = COLAS.get(uuid);

            if (cola == null || cola.isEmpty()) {
                continue;
            }

            // Sacar un único chunk de la cola del jugador.
            ChunkTask tarea = cola.poll();

            // Si quedan más chunks, el jugador vuelve
            // al final de la cola de turnos.
            registrarTurnoConsulta(uuid);


            // -------------------------------------------------
            // 10.1. Comprobar que la dimensión sigue disponible
            // -------------------------------------------------

            ServerLevel level = server.getLevel(
                    tarea.dimension()
            );

            if (level == null) {
                errores++;
                REGISTRADOS.remove(tarea.key());
                continue;
            }


            // -------------------------------------------------
            // 10.2. Comprobar si ya está cargado en memoria
            // -------------------------------------------------

            if (level.getChunkSource().getChunkNow(
                    tarea.x(), tarea.z()) != null) {

                omitidosCargados++;
                REGISTRADOS.remove(tarea.key());
                continue;
            }


            // -------------------------------------------------
            // 10.3. Leer los datos del chunk en disco
            // -------------------------------------------------

            int sesionActual = sesion;
            enConsulta++;

            // Leer el NBT sin solicitar la carga normal del chunk.
            level.getChunkSource().chunkMap
                    .read(new ChunkPos(tarea.x(), tarea.z()))
                    .whenCompleteAsync((nbt, error) -> {

                        // Ignorar respuestas de sesiones anteriores.
                        if (sesionActual != sesion) {
                            return;
                        }

                        enConsulta--;

                        // Gestionar errores de lectura.
                        if (error != null) {

                            errores++;
                            REGISTRADOS.remove(tarea.key());

                            LOGGER.error(
                                    "[Chunkaku][ERROR] Could not read chunk {}, {}",
                                    tarea.x(),
                                    tarea.z(),
                                    error
                            );

                            return;
                        }


                        // Comprobar si el NBT indica que el chunk
                        // ya ha alcanzado el estado FULL.
                        boolean generado = nbt
                                .map(tag -> tag.getString("Status")
                                        .equals("minecraft:full"))
                                .orElse(false);


                        if (generado) {

                            // Ya existe un chunk completamente generado.
                            omitidosDisco++;
                            REGISTRADOS.remove(tarea.key());

                        } else {

                            // No existe o todavía no está completo.
                            // Pasarlo a la cola de generación.
                            Queue<ChunkTask> listos =
                                    LISTOS.computeIfAbsent(
                                            uuid,
                                            k -> new ArrayDeque<>()
                                    );

                            listos.add(tarea);

                            // El jugador ya tiene trabajo listo.
                            registrarTurnoGeneracion(uuid);
                        }

                    }, server);
        }
    }


    // =====================================================
    // 11. SOLICITAR GENERACIÓN ROUND-ROBIN
    // =====================================================

    private static void procesarColas(MinecraftServer server) {

        // Máximo de solicitudes nuevas por ejecución.
        int limite = ChunkakuConfig.CHUNKS_POR_TICK.get();

        int solicitados = 0;


        // Continuar mientras haya capacidad y jugadores con trabajo.
        while (solicitados < limite
                && !TURNOS_GENERACION.isEmpty()
                && EN_PROCESO.size()
                < ChunkakuConfig.MAX_EN_VUELO.get()) {

            // Obtener al siguiente jugador.
            UUID uuid = TURNOS_GENERACION.poll();

            EN_TURNO_GENERACION.remove(uuid);

            Queue<ChunkTask> cola = LISTOS.get(uuid);

            if (cola == null || cola.isEmpty()) {
                continue;
            }

            // Sacar un chunk de su cola.
            ChunkTask tarea = cola.poll();

            // Si todavía tiene más chunks listos,
            // volverá a participar en el siguiente turno.
            registrarTurnoGeneracion(uuid);


            // -------------------------------------------------
            // 11.1. Comprobar la dimensión
            // -------------------------------------------------

            ServerLevel level = server.getLevel(
                    tarea.dimension()
            );

            if (level == null) {
                errores++;
                REGISTRADOS.remove(tarea.key());
                continue;
            }


            // -------------------------------------------------
            // 11.2. Evitar generar un chunk que ya esté cargado
            // -------------------------------------------------

            if (level.getChunkSource().getChunkNow(
                    tarea.x(), tarea.z()) != null) {

                omitidosCargados++;
                REGISTRADOS.remove(tarea.key());
                continue;
            }


            // -------------------------------------------------
            // 11.3. Solicitar la carga mediante un ticket
            // -------------------------------------------------

            ChunkPos pos = new ChunkPos(
                    tarea.x(),
                    tarea.z()
            );

            level.getChunkSource().addRegionTicket(
                    TICKET,
                    pos,
                    0,
                    pos
            );

            // Registrar el tick de solicitud para controlar
            // posteriormente cuánto tarda en completarse.
            EN_PROCESO.put(
                    tarea,
                    server.getTickCount()
            );

            solicitados++;
        }
    }


    // =====================================================
    // 12. CONTAR LOS CHUNKS LISTOS PARA GENERAR
    // =====================================================

    private static int trabajosListos() {

        int total = 0;

        // Sumar los elementos de todas las colas de jugadores.
        for (Queue<ChunkTask> cola : LISTOS.values()) {
            total += cola.size();
        }

        return total;
    }


    // =====================================================
    // 13. COMPROBAR LAS GENERACIONES EN PROCESO
    // =====================================================

    private static void revisarEnProceso(MinecraftServer server) {

        // Recorrer las generaciones que ya tienen ticket.
        var iterador = EN_PROCESO.entrySet().iterator();

        while (iterador.hasNext()) {

            var entrada = iterador.next();

            ChunkTask tarea = entrada.getKey();


            // -------------------------------------------------
            // 13.1. Comprobar si el chunk ya está cargado
            // -------------------------------------------------

            ServerLevel level = server.getLevel(
                    tarea.dimension()
            );

            boolean listo = level != null
                    && level.getChunkSource().getChunkNow(
                            tarea.x(),
                            tarea.z()
                    ) != null;


            // -------------------------------------------------
            // 13.2. Comprobar si ha superado el tiempo máximo
            // -------------------------------------------------

            int timeout = ChunkakuConfig.TIMEOUT_TICKS.get();

            boolean caducado =
                    server.getTickCount() - entrada.getValue()
                            > timeout;

            // Si no está listo y tampoco ha caducado,
            // todavía debemos esperar.
            if (!listo && !caducado) {
                continue;
            }


            // -------------------------------------------------
            // 13.3. Retirar el ticket
            // -------------------------------------------------

            if (level != null) {

                ChunkPos pos = new ChunkPos(
                        tarea.x(),
                        tarea.z()
                );

                level.getChunkSource().removeRegionTicket(
                        TICKET,
                        pos,
                        0,
                        pos
                );
            }


            // -------------------------------------------------
            // 13.4. Actualizar estadísticas
            // -------------------------------------------------

            if (listo) {

                completados++;

            } else {

                errores++;

                LOGGER.warn(
                        "[Chunkaku][WARN] Timeout on chunk {}, {}",
                        tarea.x(),
                        tarea.z()
                );
            }


            // -------------------------------------------------
            // 13.5. Liberar el registro del chunk
            // -------------------------------------------------

            REGISTRADOS.remove(tarea.key());

            // Eliminar la tarea de EN_PROCESO.
            iterador.remove();
        }
    }


    // =====================================================
    // 14. LIMPIAR EL ESTADO DEL MANAGER
    // =====================================================

    public static void limpiar() {

        // Vaciar las colas de trabajo.
        COLAS.clear();
        LISTOS.clear();

        // Vaciar las colas de turnos.
        TURNOS_CONSULTA.clear();
        TURNOS_GENERACION.clear();

        // Vaciar los controles de turnos duplicados.
        EN_TURNO_CONSULTA.clear();
        EN_TURNO_GENERACION.clear();

        // Liberar los registros de chunks.
        REGISTRADOS.clear();
        EN_PROCESO.clear();

        // Eliminar las últimas posiciones conocidas.
        ULTIMAS_POSICIONES.clear();

        // Reiniciar el contador de consultas.
        enConsulta = 0;

        // Invalidar las consultas de la sesión anterior.
        sesion++;

        // Forzar una nueva actualización del radio.
        ultimoRadio = -1;


        // Reiniciar estadísticas.
        totalEncolados = 0;
        completados = 0;
        omitidosCargados = 0;
        omitidosDisco = 0;
        errores = 0;
    }


    // =====================================================
    // 15. CONSULTAS Y ESTADÍSTICAS
    // =====================================================

    // Total de tareas pendientes de terminar:
    // consultas de disco + colas pendientes + chunks listos.
    public static int trabajosPendientes() {

        int total = enConsulta;

        for (Queue<ChunkTask> cola : COLAS.values()) {
            total += cola.size();
        }

        total += trabajosListos();

        return total;
    }

    // Chunks que ocupan hueco de maxEnVuelo.
    public static int trabajosEnVuelo() {
        return enConsulta + trabajosListos() + EN_PROCESO.size();
    }

    public static int porConsultar() {
        return COLAS.values().stream().mapToInt(Queue::size).sum();
    }

    public static int consultando() {
        return enConsulta;
    }

    public static int listosParaGenerar() {
        return trabajosListos();
    }

    // Número de chunks cuya generación está solicitada.
    public static int trabajosEnProceso() {
        return EN_PROCESO.size();
    }

    // Número de chunks que siguen registrados.
    public static int trabajosRegistrados() {
        return REGISTRADOS.size();
    }

    // Total de chunks que han entrado en las colas.
    public static int trabajosTotales() {
        return totalEncolados;
    }

    // Generaciones que han terminado según el control actual.
    public static int trabajosCompletados() {
        return completados;
    }

    // Total de chunks omitidos.
    public static int trabajosOmitidos() {
        return omitidosCargados + omitidosDisco;
    }

    // Chunks omitidos porque ya estaban cargados.
    public static int trabajosOmitidosCargados() {
        return omitidosCargados;
    }

    // Chunks omitidos porque ya existían completos en disco.
    public static int trabajosOmitidosDisco() {
        return omitidosDisco;
    }

    // Número de errores y timeouts.
    public static int trabajosFallidos() {
        return errores;
    }


    // =====================================================
    // 16. MODELOS INTERNOS
    // =====================================================

    // Identifica un chunk de forma única dentro de una dimensión.
    private record ChunkKey(
            ResourceKey<Level> dimension,
            long posicion
    ) {}

    // Representa un trabajo concreto de Chunkaku.
    private record ChunkTask(
            UUID jugador,
            ResourceKey<Level> dimension,
            int x,
            int z,
            ChunkKey key
    ) {}

    // Última posición procesada de un jugador.
    // El radio no se almacena aquí porque es global.
    private record PlayerCenter(
            ResourceKey<Level> dimension,
            int x,
            int z
    ) {}
}
