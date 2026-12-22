
package com.gtshadow.chunkaku.chunks;

public class Area {

    private final int radio;
    private final Unidad unidad;

    public Area(int radio, Unidad unidad) {
        if (radio < 0) {
            throw new IllegalArgumentException("El radio no puede ser negativo");
        }

        if (unidad == null) {
            throw new IllegalArgumentException("La unidad no puede ser null");
        }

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
        return (int) Math.ceil(getRadioBloques() / 16.0);
    }

    public long getSuperficieChunks() {
        long radioChunks = getRadioChunks();

        return (radioChunks * 2 + 1) * (radioChunks * 2 + 1);
    }

    public long getSuperficieBloques() {
        return getSuperficieChunks() * 256L;
    }
}
