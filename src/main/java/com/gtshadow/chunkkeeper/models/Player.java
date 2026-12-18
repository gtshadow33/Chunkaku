package com.gtshadow.chunkkeeper.models;

import java.util.UUID;

public record Player(
        UUID uuid,
        String nombre,
        String dimension,
        int x,
        int y,
        int z,
        long timestamp
) {

    private static final long TIEMPO_MAXIMO =
            24 * 60 * 60 * 1000L;

    public boolean estaVigente() {
        long ahora = System.currentTimeMillis();

        return ahora >= timestamp
                && ahora - timestamp < TIEMPO_MAXIMO;
    }
}