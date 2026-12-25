
package com.gtshadow.chunkaku.events;

import com.gtshadow.chunkaku.managers.ChunkManager;
import com.gtshadow.chunkaku.managers.ChunkQueueManager;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public class ChunkakuEvents {

    private final ChunkManager chunkManager;
    private final ChunkQueueManager queueManager;

    public ChunkakuEvents(ChunkManager chunkManager, ChunkQueueManager queueManager) {
        this.chunkManager = chunkManager;
        this.queueManager = queueManager;
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {

        MinecraftServer server = event.getServer();

        // Comprobar si se permite generar
        chunkManager.comprobar(server);

        // Procesar la cola de chunks
        queueManager.tick(server);
    }
}
