package com.gtshadow.chunkkeeper.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import com.gtshadow.chunkkeeper.models.Player;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;

import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class PlayerStorage {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .create();

    private PlayerStorage() {}

    private static Path obtenerArchivo(MinecraftServer server) {

        return server.getServerDirectory()
                .resolve("chunkkeeper")
                .resolve("players.json");
    }

    public static void guardar(MinecraftServer server, Player jugador) {

        Path archivo = obtenerArchivo(server);

        try {
            Files.createDirectories(archivo.getParent());

            JsonArray jugadores = new JsonArray();

            if (Files.exists(archivo)) {

                String texto = Files.readString(archivo).trim();

                if (!texto.isEmpty()) {

                    JsonElement contenido = JsonParser.parseString(texto);

                    if (!contenido.isJsonArray()) {
                        LOGGER.error(
                                "[ChunkKeeper] JSON is not an array. Data will not be saved."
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

            Files.writeString(
                    archivo,
                    GSON.toJson(jugadores)
            );

            LOGGER.info(
                    "[ChunkKeeper] Player {} {} in players.json",
                    uuid,
                    encontrado ? "updated" : "added"
            );

        } catch (IOException | RuntimeException e) {
            LOGGER.error("[ChunkKeeper] Error saving players", e);
        }
    }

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

            JsonElement contenido = JsonParser.parseString(texto);

            if (!contenido.isJsonArray()) {
                LOGGER.error(
                        "[ChunkKeeper] JSON is not an array."
                );
                return jugadores;
            }

            for (JsonElement elemento : contenido.getAsJsonArray()) {

                if (!elemento.isJsonObject()) {
                    continue;
                }

                try {

                    Player jugador = GSON.fromJson(elemento, Player.class);

                    if (jugador != null) {
                        jugadores.add(jugador);
                    }

                } catch (RuntimeException e) {
                    LOGGER.warn(
                            "[ChunkKeeper] Could not load a player from JSON",
                            e
                    );
                }
            }

        } catch (IOException | RuntimeException e) {
            LOGGER.error("[ChunkKeeper] Error loading players", e);
        }

        return jugadores;
    }

    public static List<Player> cargarVigentes(MinecraftServer server) {

        return cargar(server).stream()
                .filter(Player::estaVigente)
                .toList();
    }
}