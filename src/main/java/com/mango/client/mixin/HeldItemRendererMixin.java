package com.mango.client.mixin;

import com.mango.client.module.ViewModel;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom view model: transforms each hand before it is drawn. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void mango$vmPush(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
                              float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                              OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        if (!ViewModel.active()) return;
        Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        matrices.push();
        ViewModel.pushed = true;
        ViewModel.apply(matrices, arm == Arm.RIGHT);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void mango$vmPop(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
                             float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                             OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        if (!ViewModel.pushed) return;
        ViewModel.pushed = false;
        matrices.pop();
    }
}
