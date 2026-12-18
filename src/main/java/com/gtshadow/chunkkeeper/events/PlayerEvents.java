package com.gtshadow.chunkkeeper.events;

import com.gtshadow.chunkkeeper.managers.ChunkManager;
import com.gtshadow.chunkkeeper.managers.ChunkQueueManager;
import com.gtshadow.chunkkeeper.models.Player;
import com.gtshadow.chunkkeeper.storage.PlayerStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public class PlayerEvents {

    @SubscribeEvent
    public void alIniciarServidor(ServerStartedEvent event) {
        ChunkManager.comprobar(event.getServer());
    }

    @SubscribeEvent
    public void alDetenerServidor(ServerStoppedEvent event) {
        ChunkQueueManager.limpiar();
    }

    @SubscribeEvent
    public void alEntrar(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ChunkManager.comprobar(player.getServer());
    }

    @SubscribeEvent
    public void alSalir(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        BlockPos posicion = player.blockPosition();

        Player jugador = new Player(
                player.getUUID(),
                player.getName().getString(),
                player.level().dimension().location().toString(),
                posicion.getX(),
                posicion.getY(),
                posicion.getZ(),
                System.currentTimeMillis()
        );

        PlayerStorage.guardar(player.getServer(), jugador);
        ChunkManager.comprobar(player.getServer());
    }
}