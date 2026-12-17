package com.mango.client.mixin;

import com.mango.client.module.BoatSync;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.VehicleMoveC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While BoatFly / BoatNoClip is on, the "my boat is here" packet is not sent (BoatSync handles the server). */
@Mixin(ClientCommonNetworkHandler.class)
public abstract class SendPacketMixin {
    @Inject(method = "sendPacket", at = @At("HEAD"), cancellable = true)
    private void mango$dropBoatPacket(Packet<?> packet, CallbackInfo ci) {
        if (!(packet instanceof VehicleMoveC2SPacket)) return;
        if (!BoatSync.active()) return;
        BoatSync.sendHits++;
        ci.cancel();
    }
}
