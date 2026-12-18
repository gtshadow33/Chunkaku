
package com.gtshadow.chunkkeeper;

import com.gtshadow.chunkkeeper.config.ChunkKeeperConfig;

import com.gtshadow.chunkkeeper.events.PlayerEvents;
import com.gtshadow.chunkkeeper.events.ChunkKeeperEvents;

import com.gtshadow.chunkkeeper.commands.InfoCommand;
import com.gtshadow.chunkkeeper.commands.StatusCommand;
import com.gtshadow.chunkkeeper.commands.QueueCommand;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

import org.slf4j.Logger;

@Mod(ChunkKeeper.MOD_ID)
public class ChunkKeeper {

    public static final String MOD_ID = "chunkkeeper";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ChunkKeeper(IEventBus modEventBus, ModContainer modContainer) {

        registrarConfiguracion(modContainer);
        registrarEventos();

//        LOGGER.info("ChunkKeeper iniciado correctamente.");
    }

    private void registrarConfiguracion(ModContainer modContainer) {

        modContainer.registerConfig(
            ModConfig.Type.COMMON,
            ChunkKeeperConfig.SPEC
        );

    }

    private void registrarEventos() {

        // Eventos del mod
        NeoForge.EVENT_BUS.register(new PlayerEvents());
        NeoForge.EVENT_BUS.register(new ChunkKeeperEvents());

        // Comandos
        NeoForge.EVENT_BUS.register(new InfoCommand());
        NeoForge.EVENT_BUS.register(new StatusCommand());
        NeoForge.EVENT_BUS.register(new QueueCommand());

    }
}
