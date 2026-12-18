
package com.gtshadow.chunkkeeper.events;

import com.gtshadow.chunkkeeper.managers.ChunkManager;
import com.gtshadow.chunkkeeper.managers.ChunkQueueManager;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public class ChunkKeeperEvents {

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {

        MinecraftServer server = event.getServer();

        // Comprobar si se permite generar
        ChunkManager.comprobar(server);

        // Procesar la cola de chunks
        ChunkQueueManager.tick(server);
    }
}
