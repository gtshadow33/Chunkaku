package com.gtshadow.chunkaku.commands;


import com.mojang.brigadier.Command;
import net.minecraft.commands.Commands;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import com.gtshadow.chunkaku.managers.ChunkManager;

public class PauseCommand {

    private final ChunkManager chunkManager;

    public PauseCommand(ChunkManager chunkManager) {
        this.chunkManager = chunkManager;
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {

        event.getDispatcher().register(
            Commands.literal("chunkaku")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("pause")
                    .executes(context -> {

                        chunkManager.pause();

                        return Command.SINGLE_SUCCESS;
                    })
                )
        );
    }
}
