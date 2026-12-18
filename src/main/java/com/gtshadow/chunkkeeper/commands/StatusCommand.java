package com.gtshadow.chunkkeeper.commands;

import com.gtshadow.chunkkeeper.managers.ChunkManager;
import com.gtshadow.chunkkeeper.managers.ChunkQueueManager;
import com.mojang.brigadier.Command;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public class StatusCommand {

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {

        event.getDispatcher().register(
            Commands.literal("chunkkeeper")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("status")
                    .executes(context -> {

                        var server = context.getSource().getServer();

                        int jugadores = server.getPlayerList()
                                .getPlayers().size();

                        boolean generando = ChunkManager.estaGenerando();

                        int total = ChunkQueueManager.trabajosTotales();
                        int completados = ChunkQueueManager.trabajosCompletados();
                        int omitidos = ChunkQueueManager.trabajosOmitidos();
                        int errores = ChunkQueueManager.trabajosFallidos();

                        int resueltos = completados + omitidos;

                        double progreso = total == 0
                                ? 0
                                : (resueltos * 100.0) / total;

                        context.getSource().sendSuccess(
                            () -> Component.literal(
                                "§6§lChunkKeeper - Status\n\n" +
                                "§7Generation: " +
                                (generando ? "§aActive" : "§cStopped") + "\n" +
                                "§7Players online: §f" + jugadores + "\n\n" +
                                "§6§lStatistics\n" +
                                "§7Chunks queued: §f" + total + "\n" +
                                "§7Completed: §a" + completados + "\n" +
                                "§7Skipped: §e" + omitidos + "\n" +
                                "§7Errors: §c" + errores + "\n\n" +
                                "§7Progress: §f" +
                                String.format("%.2f", progreso) + "%"
                            ),
                            false
                        );

                        return Command.SINGLE_SUCCESS;
                    })
                )
        );
    }
}