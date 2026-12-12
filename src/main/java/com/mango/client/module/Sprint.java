package com.mango.client.module;

public class Sprint extends Module {
    public Sprint() { super("Sprint"); }

    @Override
    public void onTick() {
        if (mc.player != null && mc.options.forwardKey.isPressed() && !mc.player.horizontalCollision) {
            mc.player.setSprinting(true);
        }
    }
}
