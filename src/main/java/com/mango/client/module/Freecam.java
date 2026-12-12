package com.mango.client.module;

import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Detaches the camera from your body. Your body stays put while the camera flies:
 * W/A/S/D move, Space up, Left Shift down, Ctrl faster.
 */
public class Freecam extends Module {
    public static Freecam INSTANCE;

    public double x, y, z;
    /** Set by the camera mixin every frame it runs. */
    public volatile boolean applied;

    private Vec3d saved = Vec3d.ZERO;
    private int ticks;
    private long last;

    public Freecam() {
        super("Freecam");
        INSTANCE = this;
    }

    @Override
    public void onEnable() {
        var p = mc.player;
        if (p == null) return;
        Vec3d eye = p.getEyePos();
        x = eye.x; y = eye.y; z = eye.z;
        saved = new Vec3d(p.getX(), p.getY(), p.getZ());
        applied = false;
        ticks = 0;
        last = System.nanoTime();
    }

    /** Stop the body from walking around while the camera is detached. */
    @Override
    public void onPreTick() {
        var o = mc.options;
        o.forwardKey.setPressed(false);
        o.backKey.setPressed(false);
        o.leftKey.setPressed(false);
        o.rightKey.setPressed(false);
        o.jumpKey.setPressed(false);
        o.sneakKey.setPressed(false);
        o.sprintKey.setPressed(false);
    }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null) return;
        p.setPosition(saved);
        p.setVelocity(Vec3d.ZERO);
        p.fallDistance = 0;

        // Safety: if the camera hook didn't work on this Minecraft version, switch back off.
        if (++ticks == 20 && !applied) {
            toggle();
            p.sendMessage(Text.literal("Freecam isn't supported on this version."), true);
        }
    }

    /** Called every rendered frame (smooth movement). */
    public void frame() {
        var p = mc.player;
        if (p == null || !isEnabled()) return;
        long now = System.nanoTime();
        double dt = Math.min((now - last) / 1e9, 0.1);
        last = now;

        double f = (Keys.down(GLFW.GLFW_KEY_W) ? 1 : 0) - (Keys.down(GLFW.GLFW_KEY_S) ? 1 : 0);
        double r = (Keys.down(GLFW.GLFW_KEY_D) ? 1 : 0) - (Keys.down(GLFW.GLFW_KEY_A) ? 1 : 0);
        double u = (Keys.down(GLFW.GLFW_KEY_SPACE) ? 1 : 0) - (Keys.down(GLFW.GLFW_KEY_LEFT_SHIFT) ? 1 : 0);
        double speed = (Keys.ctrl() ? 30.0 : 12.0) * dt;

        double yaw = Math.toRadians(p.getYaw());
        double pitch = Math.toRadians(p.getPitch());
        double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);

        x += (fx * f + rx * r) * speed;
        y += (fy * f + u) * speed;
        z += (fz * f + rz * r) * speed;
    }
}
