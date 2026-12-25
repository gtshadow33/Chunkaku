
package com.gtshadow.chunkaku;

import com.gtshadow.chunkaku.config.ChunkakuConfig;

import com.gtshadow.chunkaku.events.PlayerEvents;
import com.gtshadow.chunkaku.events.ChunkakuEvents;

import com.gtshadow.chunkaku.commands.InfoCommand;
import com.gtshadow.chunkaku.commands.StatusCommand;
import com.gtshadow.chunkaku.commands.QueueCommand;
import com.gtshadow.chunkaku.commands.PauseCommand;
import com.gtshadow.chunkaku.commands.StartCommand;

import com.gtshadow.chunkaku.managers.ChunkManager;
import com.gtshadow.chunkaku.managers.ChunkQueueManager;

import com.gtshadow.chunkaku.storage.PlayerStorage;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;

import org.slf4j.Logger;

@Mod(Chunkaku.MOD_ID)
public class Chunkaku {

    public static final String MOD_ID = "chunkaku";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Chunkaku(IEventBus modEventBus, ModContainer modContainer) {

        registrarConfiguracion(modContainer);
        registrarEventos();

        // Inicialización del ofuscador cuando se carga la configuración.
        modEventBus.addListener(this::onConfigLoading);
        modEventBus.addListener(this::onConfigReloading);

    }

    /**
     * Registra la configuración del mod.
     */
    private void registrarConfiguracion(ModContainer modContainer) {

        modContainer.registerConfig(
                ModConfig.Type.COMMON,
                ChunkakuConfig.SPEC
        );

    }

    /**
     * Inicializa el ofuscador al cargar la configuración.
     */
    private void onConfigLoading(ModConfigEvent.Loading event) {

        if (event.getConfig().getSpec() == ChunkakuConfig.SPEC) {

            PlayerStorage.initialize();

            LOGGER.info("[Chunkaku] Obfuscator initialized.");
        }

    }

    /**
     * Actualiza el ofuscador al recargar la configuración.
     */
    private void onConfigReloading(ModConfigEvent.Reloading event) {

        if (event.getConfig().getSpec() == ChunkakuConfig.SPEC) {

            PlayerStorage.initialize();

            LOGGER.info("[Chunkaku] Obfuscator reinitialized.");
        }

    }

    /**
     * Registra los eventos del mod.
     */
    private void registrarEventos() {

        ChunkManager chunkManager = new ChunkManager();
        ChunkQueueManager queueManager = new ChunkQueueManager(chunkManager);

        // Eventos del mod
        NeoForge.EVENT_BUS.register(new PlayerEvents(chunkManager, queueManager));
        NeoForge.EVENT_BUS.register(new ChunkakuEvents(chunkManager, queueManager));

        // Comandos
        NeoForge.EVENT_BUS.register(new InfoCommand());
        NeoForge.EVENT_BUS.register(new StatusCommand(chunkManager, queueManager));
        NeoForge.EVENT_BUS.register(new QueueCommand(queueManager));
        NeoForge.EVENT_BUS.register(new PauseCommand(chunkManager));
        NeoForge.EVENT_BUS.register(new StartCommand(chunkManager));

    }

}
