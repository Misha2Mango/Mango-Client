package com.mango.client.mixin;

import com.mango.client.module.BoatSync;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While BoatFly / BoatNoClip is on, the server doesn't judge the boat's position packets: BoatSync
 * moves the server copy of the boat itself every tick.
 */
@Mixin(ServerPlayNetworkHandler.class)
public abstract class VehicleMoveMixin {
    @Inject(method = "onVehicleMove", at = @At("HEAD"), cancellable = true)
    private void mango$boatSync(CallbackInfo ci) {
        if (!BoatSync.active()) return;
        BoatSync.recvHits++;
        ci.cancel();
    }
}
