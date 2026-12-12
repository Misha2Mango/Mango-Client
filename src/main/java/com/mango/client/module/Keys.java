package com.mango.client.module;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/** Reads the physical keyboard directly (ignores what the game thinks is pressed). */
public final class Keys {
    private Keys() {}

    public static boolean down(int glfwKey) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.currentScreen != null) return false;
        return GLFW.glfwGetKey(mc.getWindow().getHandle(), glfwKey) == GLFW.GLFW_PRESS;
    }

    public static boolean shift() { return down(GLFW.GLFW_KEY_LEFT_SHIFT); } // left only: right shift opens the menu
    public static boolean ctrl()  { return down(GLFW.GLFW_KEY_LEFT_CONTROL) || down(GLFW.GLFW_KEY_RIGHT_CONTROL); }
}
