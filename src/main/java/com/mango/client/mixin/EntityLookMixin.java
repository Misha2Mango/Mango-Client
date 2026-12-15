package com.mango.client.mixin;

import com.mango.client.module.Freecam;
import com.mango.client.module.Freelook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While Freecam or Freelook is on, mouse movement turns the camera instead of your player. */
@Mixin(Entity.class)
public abstract class EntityLookMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void mango$look(double dx, double dy, CallbackInfo ci) {
        if ((Object) this != MinecraftClient.getInstance().player) return;

        Freecam fc = Freecam.INSTANCE;
        if (fc != null && fc.isEnabled()) {
            fc.addLook(dx, dy);
            ci.cancel();
            return;
        }
        Freelook fl = Freelook.INSTANCE;
        if (fl != null && fl.isEnabled()) {
            fl.addLook(dx, dy);
            ci.cancel();
        }
    }
}
