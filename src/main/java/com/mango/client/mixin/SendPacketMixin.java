package com.mango.client.mixin;

import com.mango.client.module.BoatFly;
import com.mango.client.module.BoatNoClip;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.VehicleMoveC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While BoatNoClip is on, the "my boat is here" packet is never sent, so the single-player server
 * can't snap the boat back. BoatNoClip moves the server copy of the boat itself.
 */
@Mixin(ClientCommonNetworkHandler.class)
public abstract class SendPacketMixin {
    @Inject(method = "sendPacket", at = @At("HEAD"), cancellable = true)
    private void mango$dropBoatPacket(Packet<?> packet, CallbackInfo ci) {
        if (!(packet instanceof VehicleMoveC2SPacket)) return;
        BoatNoClip m = BoatNoClip.INSTANCE;
        if (m == null || !m.isEnabled()) return;
        if (BoatFly.boatOf(MinecraftClient.getInstance().player) == null) return;
        BoatNoClip.sendHits++;
        ci.cancel();
    }
}
