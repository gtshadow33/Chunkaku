package com.gtshadow.chunkaku.commands;

import com.gtshadow.chunkaku.chunks.Area;
import com.gtshadow.chunkaku.chunks.Unidad;
import com.gtshadow.chunkaku.config.ChunkakuConfig;
import com.gtshadow.chunkaku.managers.ChunkManager;
import com.gtshadow.chunkaku.managers.ChunkQueueManager;
import com.mojang.brigadier.Command;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public class StatusCommand {

    private final ChunkManager chunkManager;
    private final ChunkQueueManager queueManager;

    public StatusCommand(ChunkManager chunkManager, ChunkQueueManager queueManager) {
        this.chunkManager = chunkManager;
        this.queueManager = queueManager;
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {

        event.getDispatcher().register(
            Commands.literal("chunkaku")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("status")
                    .executes(context -> {

                        var server = context.getSource().getServer();

                        int jugadores = server.getPlayerList()
                                .getPlayers().size();

                        boolean generando = chunkManager.estaGenerando();

                        int total = queueManager.trabajosTotales();
                        int pendientes = queueManager.trabajosPendientes();
                        int enProceso = queueManager.trabajosEnProceso();
                        int registrados = queueManager.trabajosRegistrados();

                        int completados = queueManager.trabajosCompletados();

                        int omitidosCargados =
                                queueManager.trabajosOmitidosCargados();

                        int omitidosDisco =
                                queueManager.trabajosOmitidosDisco();

                        int omitidos = omitidosCargados + omitidosDisco;

                        int errores = queueManager.trabajosFallidos();

                        int resueltos = completados + omitidos + errores;

                        double progreso = total == 0
                                ? 0
                                : (resueltos * 100.0) / total;

                        Area area = new Area(
                                ChunkakuConfig.RADIO_CHUNKS.get(),
                                Unidad.CHUNKS
                        );

                        context.getSource().sendSuccess(
                            () -> Component.literal(

                                "§6§lChunkaku - Status\n\n" +

                                "§7Generation: " +
                                (generando ? "§aActive" : "§cStopped") + "\n" +

                                "§7Players online: §f" + jugadores + "\n\n" +

                                "§6§lQueue\n" +

                                "§7Pending: §f" + pendientes + "\n" +
                                "§7In progress: §f" + enProceso + "\n" +
                                "§7Registered: §f" + registrados + "\n" +
                                "§7Total queued: §f" + total + "\n\n" +

                                "§6§lStatistics\n" +

                                "§7Completed: §a" + completados + "\n" +
                                "§7Skipped (loaded): §e" + omitidosCargados + "\n" +
                                "§7Skipped (disk): §e" + omitidosDisco + "\n" +
                                "§7Skipped (total): §e" + omitidos + "\n" +
                                "§7Errors: §c" + errores + "\n" +
                                "§7Resolved: §f" + resueltos + "\n\n" +

                                "§6§lArea\n" +

                                "§7Radius: §f" + area.getRadio() + " chunks\n" +
                                "§7Surface: §f" + area.getSuperficieChunks() + " chunks\n" +
                                "§7Area: §f" + area.getSuperficieBloques() + " blocks²\n\n" +

                                "§7Progress: §f" +
                                String.format(
                                        java.util.Locale.ROOT,
                                        "%.2f",
                                        progreso
                                ) + "%"

                            ),
                            false
                        );

                        return Command.SINGLE_SUCCESS;
                    })
                )
        );
    }
}