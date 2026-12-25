package com.gtshadow.chunkaku.managers;

import com.gtshadow.chunkaku.config.ChunkakuConfig;
import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

public final class ChunkManager {

    private static final Logger LOGGER = LogUtils.getLogger();

    private boolean generando = false;

    private boolean pause ;

    public void comprobar(MinecraftServer server) {

        if (server == null) {
            return;
        }

        int jugadores = server.getPlayerList()
                .getPlayers()
                .size();

        // Obtener configuración
        boolean soloConJugadores =
                ChunkakuConfig.SOLO_CON_JUGADORES.get();

        int limiteJugadores =
                ChunkakuConfig.LIMITE_JUGADORES.get();

        // Comprobar si debe generar
        boolean debeGenerar = true;

        if (soloConJugadores && jugadores == 0) {
            debeGenerar = false;
        }
        if (pause == true){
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
                    "[Chunkaku] Generation enabled. Players: {}",
                    jugadores
            );
        } else {
            LOGGER.info(
                    "[Chunkaku] Generation stopped. Players: {}",
                    jugadores
            );
        }
    }

    public boolean estaGenerando() {
        return generando;
    }

    public void pause(){
        pause = true;
    }
    public void start(){
        pause = false;
    }

}
