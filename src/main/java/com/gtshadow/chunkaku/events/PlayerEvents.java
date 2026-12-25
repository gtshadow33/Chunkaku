package com.gtshadow.chunkaku.events;

import com.gtshadow.chunkaku.managers.ChunkManager;
import com.gtshadow.chunkaku.managers.ChunkQueueManager;
import com.gtshadow.chunkaku.models.Player;
import com.gtshadow.chunkaku.storage.PlayerStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public class PlayerEvents {

    private final ChunkManager chunkManager;
    private final ChunkQueueManager queueManager;

    public PlayerEvents(ChunkManager chunkManager, ChunkQueueManager queueManager) {
        this.chunkManager = chunkManager;
        this.queueManager = queueManager;
    }

    @SubscribeEvent
    public void alIniciarServidor(ServerStartedEvent event) {
        chunkManager.comprobar(event.getServer());
    }

    @SubscribeEvent
    public void alDetenerServidor(ServerStoppedEvent event) {
        queueManager.limpiar();
    }

    @SubscribeEvent
    public void alEntrar(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        chunkManager.comprobar(player.getServer());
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
        chunkManager.comprobar(player.getServer());
    }
}