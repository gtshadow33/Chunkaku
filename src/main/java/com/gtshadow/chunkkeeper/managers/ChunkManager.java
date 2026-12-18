package com.gtshadow.chunkkeeper.managers;

import com.gtshadow.chunkkeeper.config.ChunkKeeperConfig;
import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

public final class ChunkManager {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static boolean generando = false;

    private ChunkManager() {}

    public static void comprobar(MinecraftServer server) {

        if (server == null) {
            return;
        }

        int jugadores = server.getPlayerList()
                .getPlayers()
                .size();

        // Obtener configuración
        boolean soloConJugadores =
                ChunkKeeperConfig.SOLO_CON_JUGADORES.get();

        int limiteJugadores =
                ChunkKeeperConfig.LIMITE_JUGADORES.get();

        // Comprobar si debe generar
        boolean debeGenerar = true;

        if (soloConJugadores && jugadores == 0) {
            debeGenerar = false;
        }

        if (limiteJugadores > 0 && jugadores >= limiteJugadores) {
            debeGenerar = false;
        }

        // Evitar repetir mensajes si no cambia el estado
        if (debeGenerar == generando) {
            return;
        }

        generando = debeGenerar;

        if (generando) {
            LOGGER.info(
                    "[ChunkKeeper] Generation enabled. Players: {}",
                    jugadores
            );
        } else {
            LOGGER.info(
                    "[ChunkKeeper] Generation stopped. Players: {}",
                    jugadores
            );
        }
    }

    public static boolean estaGenerando() {
        return generando;
    }
}