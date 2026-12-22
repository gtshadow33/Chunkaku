package com.gtshadow.chunkaku.models;

import java.util.UUID;
import com.gtshadow.chunkaku.config.ChunkakuConfig;

public record Player(
        UUID uuid,
        String nombre,
        String dimension,
        int x,
        int y,
        int z,
        long timestamp
) {

    public boolean estaVigente() {
        long ahora = System.currentTimeMillis();
        long tiempoMaximo =
                ChunkakuConfig.TIEMPO_DESCONEXION.get() * 1000L;

        return ahora >= timestamp
                && ahora - timestamp < tiempoMaximo;
    }
}