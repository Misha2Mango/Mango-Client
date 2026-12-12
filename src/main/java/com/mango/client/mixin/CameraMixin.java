package com.mango.client.mixin;

import com.mango.client.module.Freecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setPos(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("RETURN"))
    private void mango$freecam(CallbackInfo ci) {
        Freecam fc = Freecam.INSTANCE;
        var player = MinecraftClient.getInstance().player;
        if (fc != null && fc.isEnabled() && player != null) {
            fc.applied = true;
            setRotation(player.getYaw(), player.getPitch());
            setPos(fc.x, fc.y, fc.z);
        }
    }
}
