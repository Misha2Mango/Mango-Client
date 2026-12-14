package com.mango.client.module;

import net.minecraft.client.MinecraftClient;

public abstract class Module {
    protected static final MinecraftClient mc = MinecraftClient.getInstance();
    public final String name;
    private boolean enabled;
    /** Index of the selected style (only used by modules that return styles()). */
    public int style;
    /** GLFW key code that toggles this module, or -1 for none. */
    public int key = -1;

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

    /** Modules with selectable looks return their style names here. */
    public String[] styles() { return null; }
    public boolean hasStyles() { return styles() != null; }
    /** If true, the bound key must be HELD for the module to stay on. */
    public boolean isHold() { return false; }

    /** Small caption shown above the style name in the menu. */
    public String styleLabel() { return "STYLE"; }

    public String styleName() {
        String[] s = styles();
        return s == null ? "" : s[style % s.length];
    }

    public void cycleStyle() {
        String[] s = styles();
        if (s != null) style = (style + 1) % s.length;
    }

    public String displayName() {
        return hasStyles() ? name + " \u00b7 " + styleName() : name;
    }
}
