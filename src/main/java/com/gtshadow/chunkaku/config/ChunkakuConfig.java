
package com.gtshadow.chunkaku.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.security.SecureRandom;
import java.util.HexFormat;

public class ChunkakuConfig {

    private static final ModConfigSpec.Builder BUILDER =
            new ModConfigSpec.Builder();

    public static final ModConfigSpec SPEC;

    // Generación
    public static final ModConfigSpec.IntValue RADIO_CHUNKS;
    public static final ModConfigSpec.IntValue CHUNKS_POR_TICK;
    public static final ModConfigSpec.IntValue MAX_EN_VUELO;
    public static final ModConfigSpec.IntValue INTERVALO_TICKS;
    public static final ModConfigSpec.IntValue INTERVALO_ACTUALIZACION_TICKS;
    public static final ModConfigSpec.DoubleValue MAX_MSPT;
    public static final ModConfigSpec.IntValue TIMEOUT_TICKS;

    // Jugadores
    public static final ModConfigSpec.BooleanValue SOLO_CON_JUGADORES;
    public static final ModConfigSpec.IntValue LIMITE_JUGADORES;
    public static final ModConfigSpec.IntValue TIEMPO_DESCONEXION;

    // Seguridad
    public static final ModConfigSpec.ConfigValue<String> ENCRYPTION_KEY;

    static {

        BUILDER.push("generacion");

        RADIO_CHUNKS = BUILDER
                .comment("Radio de chunks alrededor de cada jugador")
                .defineInRange("radioChunks", 16, 1, 512);

        CHUNKS_POR_TICK = BUILDER
                .comment("Cantidad máxima de chunks solicitados en cada intervalo")
                .defineInRange("chunksPorTick", 1, 1, 100);

        MAX_EN_VUELO = BUILDER
                .comment("Máximo de trabajos simultáneos entre consultas, chunks listos y generaciones en proceso")
                .defineInRange("maxEnVuelo", 16, 1, 256);

        INTERVALO_TICKS = BUILDER
                .comment("Cada cuántos ticks se solicitan chunks")
                .defineInRange("intervaloTicks", 20, 1, 1200);

        INTERVALO_ACTUALIZACION_TICKS = BUILDER
                .comment("Cada cuántos ticks se actualizan las posiciones de los jugadores")
                .defineInRange("intervaloActualizacionTicks", 1200, 20, 72000);

        MAX_MSPT = BUILDER
                .comment("MSPT máximo permitido para generar chunks. Si se supera, la generación se pausa")
                .defineInRange("maxMspt", 45.0, 1.0, 100.0);

        TIMEOUT_TICKS = BUILDER
                .comment("Tiempo máximo de espera de una generación en ticks")
                .defineInRange("timeoutTicks", 1200, 20, 72000);

        BUILDER.pop();

        BUILDER.push("jugadores");

        SOLO_CON_JUGADORES = BUILDER
                .comment("Solo generar chunks cuando haya jugadores conectados")
                .define("soloConJugadores", false);

        LIMITE_JUGADORES = BUILDER
                .comment("Cantidad máxima de jugadores para permitir la generación. 0 significa sin límite")
                .defineInRange("limiteJugadores", 10, 0, 100);

        TIEMPO_DESCONEXION = BUILDER
                .comment("Tiempo máximo de un jugador desconectado en segundos")
                .defineInRange("limiteTiempoSegundos", 86400, 900, 31536000);

        BUILDER.pop();

        BUILDER.push("seguridad");

        ENCRYPTION_KEY = BUILDER
                .comment(
                        "Clave aleatoria generada automáticamente por Chunkaku.",
                        "IMPORTANTE: NO MODIFICAR ESTA VARIABLE BAJO NINGUNA CIRCUNSTANCIA.",
                        "Cambiar esta clave impedirá recuperar los datos almacenados en players.json.",
                        "La clave debe permanecer siempre igual durante toda la vida de los datos."
                )
                .define("encryptionKey", generateKey());

        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    /**
     * Genera una clave aleatoria de 256 bits.
     */
    private static String generateKey() {

        byte[] key = new byte[32];

        new SecureRandom().nextBytes(key);

        return HexFormat.of().formatHex(key);
    }
}
