package com.mango.client.module;

public class Nofall extends Module {
    public Nofall() { super("NoFall"); }

    @Override
    public void onTick() {
        if (mc.player != null && mc.player.fallDistance > 2f) {
            mc.player.fallDistance = 0;
        }
    }
}
