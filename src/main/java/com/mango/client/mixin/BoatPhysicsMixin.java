package com.mango.client.mixin;

import com.mango.client.module.BoatPhysics;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Switches off water / gravity / steering physics for boats that BoatFly or BoatNoClip control. */
@Mixin(AbstractBoatEntity.class)
public abstract class BoatPhysicsMixin {

    /** The boat's own float/gravity/friction code (this is what snapped it to water and glitched it). */
    @Inject(method = {"updateVelocity", "updatePaddles"}, at = @At("HEAD"), cancellable = true)
    private void mango$noPhysics(CallbackInfo ci) {
        if (BoatPhysics.is((Entity) (Object) this)) ci.cancel();
    }

    /** Always report "in the air" so the boat never counts as under water (which ejects the rider). */
    @Inject(method = "checkLocation", at = @At("HEAD"), cancellable = true)
    private void mango$airLocation(CallbackInfoReturnable<AbstractBoatEntity.Location> cir) {
        if (BoatPhysics.is((Entity) (Object) this)) cir.setReturnValue(AbstractBoatEntity.Location.IN_AIR);
    }
}
