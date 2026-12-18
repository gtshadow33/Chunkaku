package com.gtshadow.chunkkeeper.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ChunkKeeperConfig {

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec SPEC;

    // Generación
    public static final ModConfigSpec.IntValue RADIO_CHUNKS;
    public static final ModConfigSpec.IntValue CHUNKS_POR_TICK;
    public static final ModConfigSpec.IntValue INTERVALO_TICKS;

    // Jugadores
    public static final ModConfigSpec.BooleanValue SOLO_CON_JUGADORES;
    public static final ModConfigSpec.IntValue LIMITE_JUGADORES;

    static {
        BUILDER.push("generacion");

        RADIO_CHUNKS = BUILDER
                .comment("Radio de chunks alrededor de cada jugador")
                .defineInRange("radioChunks", 16, 1, 128);

        CHUNKS_POR_TICK = BUILDER
                .comment("Cantidad máxima de chunks solicitados en cada intervalo")
                .defineInRange("chunksPorTick", 1, 1, 100);

        INTERVALO_TICKS = BUILDER
                .comment("Cada cuántos ticks se solicitan chunks (20 = 1 segundo)")
                .defineInRange("intervaloTicks", 20, 1, 1200);

        BUILDER.pop();
        BUILDER.push("jugadores");

        SOLO_CON_JUGADORES = BUILDER
                .comment("Solo generar chunks cuando haya jugadores conectados")
                .define("soloConJugadores", false);

        LIMITE_JUGADORES = BUILDER
                .comment("Cantidad máxima de jugadores para permitir la generación. 0 significa sin límite")
                .defineInRange("limiteJugadores", 10, 0, 100);

        BUILDER.pop();
        SPEC = BUILDER.build();
    }
}