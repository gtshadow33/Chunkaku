package com.gtshadow.chunkkeeper.chunks;

public enum Unidad {

    BLOQUES(1),
    CHUNKS(16);

    private final int bloquesPorUnidad;

    Unidad(int bloquesPorUnidad) {
        this.bloquesPorUnidad = bloquesPorUnidad;
    }

    public int getBloquesPorUnidad() {
        return bloquesPorUnidad;
    }

    public int getChunksPorUnidad(){
        return bloquesPorUnidad / Unidad.CHUNKS.bloquesPorUnidad;
    }
}