package com.gtshadow.chunkaku.commands;

import com.gtshadow.chunkaku.Chunkaku;
import com.mojang.brigadier.Command;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;

public class InfoCommand {

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {

        event.getDispatcher().register(
            Commands.literal("chunkaku")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("info")
                    .executes(context -> {

                        context.getSource().sendSuccess(
                            () -> Component.literal(
                                "§6§lChunkaku §7- §f" +
                                ModList.get()
                                        .getModFileById(Chunkaku.MOD_ID)
                                        .versionString() + "\n" +
                                "§7Progressive chunk generation around players' last known positions.\n" +
                                "§7Author: §fGTShadow33"
                            ),
                            false
                        );

                        return Command.SINGLE_SUCCESS;
                    })
                )
        );
    }
}