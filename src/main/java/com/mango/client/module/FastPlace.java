package com.mango.client.module;

import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * Hold right-click and the block you are aiming at gets used every tick instead of every 4 ticks
 * (obsidian, respawn anchors, glowstone, ...). ITEMS = only blocks, or any item.
 */
public class FastPlace extends Module {
    private static final String[] STYLES = {"Blocks", "Any item"};
    private int cool;

    public FastPlace() { super("FastPlace"); }

    @Override public String[] styles() { return STYLES; }
    @Override public String styleLabel() { return "ITEMS"; }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null || mc.interactionManager == null || mc.currentScreen != null) return;
        if (cool > 0) cool--;
        if (!mc.options.useKey.isPressed() || cool > 0) return;

        ItemStack stack = p.getMainHandStack();
        if (stack.isEmpty()) return;
        if (style % STYLES.length == 0 && !(stack.getItem() instanceof BlockItem)) return;

        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;

        mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, hit);
        p.swingHand(Hand.MAIN_HAND);
        cool = Math.round(Settings.get(Settings.PLACE_DELAY));
    }
}
