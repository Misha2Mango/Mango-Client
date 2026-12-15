package com.mango.client.module;

import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

/**
 * Keeps a Totem of Undying in your offhand. It checks twice per tick, so after a totem pops the
 * next one is swapped in about one tick later. WHEN = Always, or only at low health.
 */
public class AutoTotem extends Module {
    private static final String[] STYLES = {"Always", "Low HP"};
    private int cooldown;

    public AutoTotem() { super("AutoTotem"); }

    @Override public String[] styles() { return STYLES; }
    @Override public String styleLabel() { return "WHEN"; }

    @Override public void onPreTick() { run(); }
    @Override public void onTick() { run(); }

    private void run() {
        var p = mc.player;
        var im = mc.interactionManager;
        if (p == null || im == null || mc.world == null) return;
        if (p.currentScreenHandler != p.playerScreenHandler) return; // a chest etc. is open
        if (cooldown > 0) { cooldown--; return; }
        if (p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;
        if (style % STYLES.length == 1 && p.getHealth() > 10f) return;

        int slot = -1;
        for (int i = 0; i < 36; i++) {
            if (p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) {
                slot = i < 9 ? 36 + i : i;   // hotbar = screen slots 36-44, main inventory = 9-35
                break;
            }
        }
        if (slot < 0) return;

        im.clickSlot(p.playerScreenHandler.syncId, slot, 40, SlotActionType.SWAP, p); // 40 = offhand
        cooldown = 2;
    }
}
