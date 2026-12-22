package com.gtshadow.chunkaku.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import com.gtshadow.chunkaku.config.ChunkakuConfig;
import com.gtshadow.chunkaku.models.Player;
import com.gtshadow.chunkaku.utils.Obfuscator;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.loading.FMLPaths;

import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class PlayerStorage {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .create();

    private PlayerStorage() {}

    /**
     * Obtiene la ruta del archivo de jugadores.
     */
    private static Path obtenerArchivo(MinecraftServer server) {

        // config/chunkaku/players.json
        return FMLPaths.CONFIGDIR.get()
                .resolve("chunkaku")
                .resolve("players.json");
    }

    /**
     * Inicializa el ofuscador utilizando la clave del TOML.
     */
    public static void initialize() {

        Obfuscator.initialize(
                ChunkakuConfig.ENCRYPTION_KEY.get()
        );
    }

    /**
     * Guarda o actualiza un jugador.
     */
    public static void guardar(MinecraftServer server, Player jugador) {

        Path archivo = obtenerArchivo(server);

        try {

            Files.createDirectories(archivo.getParent());

            JsonArray jugadores = new JsonArray();

            if (Files.exists(archivo)) {

                String texto = Files.readString(archivo).trim();

                if (!texto.isEmpty()) {

                    JsonElement contenido = JsonParser.parseString(
                            Obfuscator.decode(texto)
                    );

                    if (!contenido.isJsonArray()) {

                        LOGGER.error(
                                "[Chunkaku] JSON is not an array. Data will not be saved."
                        );

                        return;
                    }

                    jugadores = contenido.getAsJsonArray();
                }
            }

            JsonObject nuevoJugador = GSON.toJsonTree(jugador)
                    .getAsJsonObject();

            String uuid = nuevoJugador.get("uuid").getAsString();

            boolean encontrado = false;

            for (int i = 0; i < jugadores.size(); i++) {

                JsonElement elemento = jugadores.get(i);

                if (!elemento.isJsonObject()) {
                    continue;
                }

                JsonObject existente = elemento.getAsJsonObject();

                if (existente.has("uuid")
                        && !existente.get("uuid").isJsonNull()
                        && existente.get("uuid").getAsString().equals(uuid)) {

                    jugadores.set(i, nuevoJugador);
                    encontrado = true;
                    break;
                }
            }

            if (!encontrado) {
                jugadores.add(nuevoJugador);
            }

            String json = GSON.toJson(jugadores);

            // Escribir en un temporal y sustituir de forma atómica
            // para no corromper players.json si el servidor cae.
            Path temporal = archivo.resolveSibling("players.json.tmp");

            Files.writeString(
                    temporal,
                    Obfuscator.encode(json)
            );

            Files.move(
                    temporal,
                    archivo,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
            );

            LOGGER.info(
                    "[Chunkaku] Player {} {} in players.json",
                    uuid,
                    encontrado ? "updated" : "added"
            );

        } catch (IOException | RuntimeException e) {

            LOGGER.error("[Chunkaku] Error saving players", e);
        }
    }

    /**
     * Carga todos los jugadores.
     */
    public static List<Player> cargar(MinecraftServer server) {

        Path archivo = obtenerArchivo(server);

        List<Player> jugadores = new ArrayList<>();

        if (!Files.exists(archivo)) {
            return jugadores;
        }

        try {

            String texto = Files.readString(archivo).trim();

            if (texto.isEmpty()) {
                return jugadores;
            }

            String json = Obfuscator.decode(texto);

            JsonElement contenido = JsonParser.parseString(json);

            if (!contenido.isJsonArray()) {

                LOGGER.error(
                        "[Chunkaku] JSON is not an array."
                );

                return jugadores;
            }

            for (JsonElement elemento : contenido.getAsJsonArray()) {

                if (!elemento.isJsonObject()) {
                    continue;
                }

                try {

                    Player jugador = GSON.fromJson(
                            elemento,
                            Player.class
                    );

                    if (jugador != null) {
                        jugadores.add(jugador);
                    }

                } catch (RuntimeException e) {

                    LOGGER.warn(
                            "[Chunkaku] Could not load a player from JSON",
                            e
                    );
                }
            }

        } catch (IOException | RuntimeException e) {

            LOGGER.error("[Chunkaku] Error loading players", e);
        }

        return jugadores;
    }

    /**
     * Carga únicamente los jugadores vigentes.
     */
    public static List<Player> cargarVigentes(MinecraftServer server) {

        return cargar(server).stream()
                .filter(Player::estaVigente)
                .toList();
    }
}
