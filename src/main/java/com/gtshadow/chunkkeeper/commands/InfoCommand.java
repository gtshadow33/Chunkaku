package com.gtshadow.chunkkeeper.commands;

import com.mojang.brigadier.Command;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;

public class InfoCommand {

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {

        event.getDispatcher().register(
            Commands.literal("chunkkeeper")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("info")
                    .executes(context -> {

                        context.getSource().sendSuccess(
                            () -> Component.literal(
                                "§6§lChunkKeeper §7- §f0.1.0\n" +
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