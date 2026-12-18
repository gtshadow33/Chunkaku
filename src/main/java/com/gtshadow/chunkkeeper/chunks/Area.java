package com.gtshadow.chunkkeeper.chunks;

public class Area {

    private final int radio;
    private final Unidad unidad;

    public Area(int radio, Unidad unidad) {
        this.radio = radio;
        this.unidad = unidad;
    }

    public int getRadio() {
        return radio;
    }

    public Unidad getUnidad() {
        return unidad;
    }

    public int getRadioBloques() {
        return radio * unidad.getBloquesPorUnidad();
    }

    public int getRadioChunks() {
        return (int) Math.ceil(unidad.getChunksPorUnidad());
    }
}