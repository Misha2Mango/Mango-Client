package com.mango.client.mixin;

import com.mango.client.module.BoatFly;
import com.mango.client.module.BoatNoClip;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(ServerPlayNetworkHandler.class)
public abstract class VehicleMoveMixin {
    /**
     * Vanilla rejects boat moves that end inside blocks. In single player with BoatNoClip on,
     * we skip that check and just copy the client boat's position onto the server boat.
     */
    @Inject(method = "onVehicleMove", at = @At("HEAD"), cancellable = true)
    private void mango$boatNoClip(CallbackInfo ci) {
        BoatNoClip m = BoatNoClip.INSTANCE;
        if (m == null || !m.isEnabled()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        var server = mc.getServer();
        if (server == null || mc.player == null) return;
        Entity clientBoat = BoatFly.boatOf(mc.player);
        if (clientBoat == null) return;

        UUID boatId = clientBoat.getUuid();
        double x = clientBoat.getX(), y = clientBoat.getY(), z = clientBoat.getZ();
        float yaw = clientBoat.getYaw(), pitch = clientBoat.getPitch();
        server.execute(() -> {
            for (ServerWorld w : server.getWorlds()) {
                Entity e = w.getEntity(boatId);
                if (e != null) {
                    e.noClip = true;
                    e.updatePositionAndAngles(x, y, z, yaw, pitch);
                }
            }
        });
        BoatNoClip.recvHits++;
        ci.cancel();
    }
}
