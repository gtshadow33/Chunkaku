
package com.gtshadow.chunkaku.utils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class Obfuscator {

    private static String key;

    private Obfuscator() {}

    /**
     * Inicializa el ofuscador con una clave.
     */
    public static void initialize(String key) {

        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException(
                    "La clave no puede estar vacía"
            );
        }

        Obfuscator.key = key;
    }

    /**
     * Ofusca una cadena utilizando XOR y Base64.
     */
    public static String encode(String input) {

        byte[] data = input.getBytes(StandardCharsets.UTF_8);
        byte[] keyBytes = getKeyBytes();

        for (int i = 0; i < data.length; i++) {
            data[i] ^= keyBytes[i % keyBytes.length];
        }

        return Base64.getEncoder().encodeToString(data);
    }

    /**
     * Recupera una cadena previamente ofuscada.
     */
    public static String decode(String input) {

        byte[] data = Base64.getDecoder().decode(input);
        byte[] keyBytes = getKeyBytes();

        for (int i = 0; i < data.length; i++) {
            data[i] ^= keyBytes[i % keyBytes.length];
        }

        return new String(data, StandardCharsets.UTF_8);
    }

    /**
     * Obtiene la clave actual en bytes.
     */
    private static byte[] getKeyBytes() {

        if (key == null) {
            throw new IllegalStateException(
                    "Obfuscator no ha sido inicializado"
            );
        }

        return key.getBytes(StandardCharsets.UTF_8);
    }
}
