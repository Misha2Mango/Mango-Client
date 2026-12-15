package com.mango.client.module;

import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

/**
 * Fast end crystals. PLACE: hold right-click with a crystal while aiming at obsidian or bedrock and
 * one is placed every tick. BREAK: hold left-click while aiming at a crystal and it is hit every
 * tick (MODE "Auto break" hits any crystal you aim at without clicking).
 */
public class CrystalMacro extends Module {
    private static final String[] STYLES = {"Hold", "Auto break"};
    private int cool;

    public CrystalMacro() { super("CrystalMacro"); }

    @Override public String[] styles() { return STYLES; }
    @Override public String styleLabel() { return "MODE"; }

    @Override
    public void onTick() {
        var p = mc.player;
        var im = mc.interactionManager;
        if (p == null || im == null || mc.world == null || mc.currentScreen != null) return;
        if (cool > 0) { cool--; return; }

        HitResult hr = mc.crosshairTarget;
        if (hr == null) return;
        int delay = Math.round(Settings.get(Settings.CRYSTAL_DELAY));

        // break
        if (hr instanceof EntityHitResult eh && eh.getEntity() instanceof EndCrystalEntity crystal) {
            boolean auto = style % STYLES.length == 1;
            if (auto || mc.options.attackKey.isPressed()) {
                im.attackEntity(p, crystal);
                p.swingHand(Hand.MAIN_HAND);
                cool = delay;
            }
            return;
        }

        // place
        if (mc.options.useKey.isPressed() && hr instanceof BlockHitResult bh && hr.getType() == HitResult.Type.BLOCK) {
            Hand hand = p.getMainHandStack().isOf(Items.END_CRYSTAL) ? Hand.MAIN_HAND
                    : (p.getOffHandStack().isOf(Items.END_CRYSTAL) ? Hand.OFF_HAND : null);
            if (hand == null) return;

            BlockPos pos = bh.getBlockPos();
            var state = mc.world.getBlockState(pos);
            if (!(state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK))) return;
            if (!mc.world.getBlockState(pos.up()).isAir() || !mc.world.getBlockState(pos.up(2)).isAir()) return;

            im.interactBlock(p, hand, bh);
            p.swingHand(hand);
            cool = delay;
        }
    }
}
