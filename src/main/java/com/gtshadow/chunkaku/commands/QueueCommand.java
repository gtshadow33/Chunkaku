
package com.gtshadow.chunkaku.commands;

import com.gtshadow.chunkaku.managers.ChunkQueueManager;
import com.mojang.brigadier.Command;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public class QueueCommand {

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {

        event.getDispatcher().register(
            Commands.literal("chunkaku")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("queue")
                    .executes(context -> {

                        int pendientes =
                                ChunkQueueManager.trabajosPendientes();

                        int procesando =
                                ChunkQueueManager.trabajosEnProceso();

                        int registrados =
                                ChunkQueueManager.trabajosRegistrados();

                        int total =
                                ChunkQueueManager.trabajosTotales();

                        int completados =
                                ChunkQueueManager.trabajosCompletados();

                        int cargados =
                                ChunkQueueManager.trabajosOmitidosCargados();

                        int disco =
                                ChunkQueueManager.trabajosOmitidosDisco();

                        int errores =
                                ChunkQueueManager.trabajosFallidos();

                        int omitidos = cargados + disco;

                        context.getSource().sendSuccess(
                            () -> Component.literal(

                                "§6§lChunkaku - Generation queue\n\n" +

                                "§6§lQueue\n" +
                                "§7Pending: §e" + pendientes + "\n" +
                                "§7In progress: §b" + procesando + "\n" +
                                "§7Registered: §f" + registrados + "\n" +
                                "§7Total queued: §f" + total + "\n\n" +

                                "§6§lCompleted work\n" +
                                "§7Completed: §a" + completados + "\n" +
                                "§7Skipped (loaded): §e" + cargados + "\n" +
                                "§7Skipped (disk): §e" + disco + "\n" +
                                "§7Skipped (total): §e" + omitidos + "\n" +
                                "§7Errors: §c" + errores

                            ),
                            false
                        );

                        return Command.SINGLE_SUCCESS;
                    })
                )
        );
    }
}
