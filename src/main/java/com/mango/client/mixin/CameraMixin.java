package com.mango.client.mixin;

import com.mango.client.module.Freecam;
import com.mango.client.module.Freelook;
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
    private void mango$camera(CallbackInfo ci) {
        var player = MinecraftClient.getInstance().player;
        if (player == null) return;

        Freecam fc = Freecam.INSTANCE;
        if (fc != null && fc.isEnabled()) {
            fc.frame();
            fc.applied = true;
            setRotation(fc.camYaw, fc.camPitch);
            setPos(fc.x, fc.y, fc.z);
            return;
        }

        Freelook fl = Freelook.INSTANCE;
        if (fl != null && fl.isEnabled()) {
            fl.applied = true;
            double[] pos = fl.cameraPos();
            setRotation(fl.camYaw, fl.camPitch);
            setPos(pos[0], pos[1], pos[2]);
        }
    }
}
