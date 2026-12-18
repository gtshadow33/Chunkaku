
package com.gtshadow.chunkaku.events;

import com.gtshadow.chunkaku.managers.ChunkManager;
import com.gtshadow.chunkaku.managers.ChunkQueueManager;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public class ChunkakuEvents {

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {

        MinecraftServer server = event.getServer();

        // Comprobar si se permite generar
        ChunkManager.comprobar(server);

        // Procesar la cola de chunks
        ChunkQueueManager.tick(server);
    }
}
