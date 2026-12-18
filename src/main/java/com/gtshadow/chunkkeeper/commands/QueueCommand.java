package com.gtshadow.chunkkeeper.commands;

import com.gtshadow.chunkkeeper.managers.ChunkQueueManager;
import com.mojang.brigadier.Command;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public class QueueCommand {

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {

        event.getDispatcher().register(
            Commands.literal("chunkkeeper")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("queue")
                    .executes(context -> {

                        int pendientes = ChunkQueueManager.trabajosPendientes();
                        int procesando = ChunkQueueManager.trabajosEnProceso();
                        int registrados = ChunkQueueManager.trabajosRegistrados();

                        context.getSource().sendSuccess(
                            () -> Component.literal(
                                "§6§lChunkKeeper - Generation queue\n\n" +
                                "§7Pending: §e" + pendientes + "\n" +
                                "§7In progress: §b" + procesando + "\n" +
                                "§7Registered: §f" + registrados + "\n\n" +
                                "§7Total queued: §f" +
                                ChunkQueueManager.trabajosTotales() + "\n" +
                                "§7Completed: §a" +
                                ChunkQueueManager.trabajosCompletados()
                            ),
                            false
                        );

                        return Command.SINGLE_SUCCESS;
                    })
                )
        );
    }
}