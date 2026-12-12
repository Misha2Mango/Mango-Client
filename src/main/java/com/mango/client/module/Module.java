package com.mango.client.module;

import net.minecraft.client.MinecraftClient;

public abstract class Module {
    protected static final MinecraftClient mc = MinecraftClient.getInstance();
    public final String name;
    private boolean enabled;

    protected Module(String name) { this.name = name; }

    public boolean isEnabled() { return enabled; }

    public void toggle() {
        enabled = !enabled;
        if (enabled) onEnable(); else onDisable();
    }

    public void onEnable() {}
    public void onDisable() {}
    /** Runs at the START of every client tick, before the game reads input. */
    public void onPreTick() {}
    /** Runs at the END of every client tick. */
    public void onTick() {}
}
