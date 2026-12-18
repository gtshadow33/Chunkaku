
package com.gtshadow.chunkaku;

import com.gtshadow.chunkaku.config.ChunkakuConfig;

import com.gtshadow.chunkaku.events.PlayerEvents;
import com.gtshadow.chunkaku.events.ChunkakuEvents;

import com.gtshadow.chunkaku.commands.InfoCommand;
import com.gtshadow.chunkaku.commands.StatusCommand;
import com.gtshadow.chunkaku.commands.QueueCommand;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

import org.slf4j.Logger;

@Mod(Chunkaku.MOD_ID)
public class Chunkaku {

    public static final String MOD_ID = "chunkaku";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Chunkaku(IEventBus modEventBus, ModContainer modContainer) {

        registrarConfiguracion(modContainer);
        registrarEventos();

//        LOGGER.info("Chunkaku iniciado correctamente.");
    }

    private void registrarConfiguracion(ModContainer modContainer) {

        modContainer.registerConfig(
            ModConfig.Type.COMMON,
            ChunkakuConfig.SPEC
        );

    }

    private void registrarEventos() {

        // Eventos del mod
        NeoForge.EVENT_BUS.register(new PlayerEvents());
        NeoForge.EVENT_BUS.register(new ChunkakuEvents());

        // Comandos
        NeoForge.EVENT_BUS.register(new InfoCommand());
        NeoForge.EVENT_BUS.register(new StatusCommand());
        NeoForge.EVENT_BUS.register(new QueueCommand());

    }
}
