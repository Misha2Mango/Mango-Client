package com.mango.client.module;

import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Spectator-style camera. The mouse turns the CAMERA (your character does not turn), W/A/S/D fly the
 * camera, Space up, Left Shift down, Ctrl faster. Your body stays exactly where it was, all movement
 * keys are blocked for it. Camera speed is in the module's options (right-click it in the menu).
 */
public class Freecam extends Module {
    public static Freecam INSTANCE;

    public double x, y, z;
    public float camYaw, camPitch;
    /** Set by the camera mixin; used to switch the module off if the hook isn't available. */
    public volatile boolean applied;
    private volatile boolean lookHooked;
    private Vec3d saved = Vec3d.ZERO;
    private float bodyYaw, bodyPitch;
    private Perspective previous;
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
        camYaw = bodyYaw = p.getYaw();
        camPitch = bodyPitch = p.getPitch();
        saved = new Vec3d(p.getX(), p.getY(), p.getZ());
        applied = false;
        lookHooked = false;
        ticks = 0;
        last = System.nanoTime();
        previous = mc.options.getPerspective();
        mc.options.setPerspective(Perspective.THIRD_PERSON_BACK); // so you can see your own body
    }

    @Override
    public void onDisable() {
        if (previous != null) mc.options.setPerspective(previous);
        previous = null;
    }

    /** Called by EntityLookMixin instead of turning the player. */
    public void addLook(double dx, double dy) {
        lookHooked = true;
        camYaw += (float) dx * 0.15f;
        camPitch = Math.max(-90f, Math.min(90f, camPitch + (float) dy * 0.15f));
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
        var p = mc.player;
        if (p != null) {
            p.setVelocity(Vec3d.ZERO);
            p.setSprinting(false);
        }
    }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null) return;

        // pin the body in place
        p.setPosition(saved);
        p.setVelocity(Vec3d.ZERO);
        p.fallDistance = 0;

        if (lookHooked) {
            bodyYaw = p.getYaw();     // follow changes the game itself makes
            bodyPitch = p.getPitch();
        } else {
            // fallback if the mouse hook isn't available: take the turn away from the body
            float dy = p.getYaw() - bodyYaw, dp = p.getPitch() - bodyPitch;
            if (dy != 0 || dp != 0) {
                camYaw += dy;
                camPitch = Math.max(-90f, Math.min(90f, camPitch + dp));
                p.setYaw(bodyYaw);
                p.setPitch(bodyPitch);
                ((Entity) p).lastYaw = bodyYaw;
                ((Entity) p).lastPitch = bodyPitch;
            }
        }

        // safety: if the camera hook didn't work on this version, switch back off
        if (++ticks == 30 && !applied) {
            toggle();
            p.sendMessage(Text.literal("Freecam isn't supported on this version."), true);
        }
    }

    /** Called once per rendered frame by the camera mixin (smooth movement, works with the HUD hidden). */
    public void frame() {
        if (!isEnabled()) return;
        long now = System.nanoTime();
        double dt = Math.min((now - last) / 1e9, 0.1);
        last = now;

        double f = (Keys.down(GLFW.GLFW_KEY_W) ? 1 : 0) - (Keys.down(GLFW.GLFW_KEY_S) ? 1 : 0);
        double r = (Keys.down(GLFW.GLFW_KEY_D) ? 1 : 0) - (Keys.down(GLFW.GLFW_KEY_A) ? 1 : 0);
        double u = (Keys.down(GLFW.GLFW_KEY_SPACE) ? 1 : 0) - (Keys.down(GLFW.GLFW_KEY_LEFT_SHIFT) ? 1 : 0);
        double speed = Settings.get(Settings.FREECAM_SPEED) * (Keys.ctrl() ? 2.5 : 1.0) * dt;

        double yaw = Math.toRadians(camYaw);
        double pitch = Math.toRadians(camPitch);
        double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);

        x += (fx * f + rx * r) * speed;
        y += (fy * f + u) * speed;
        z += (fz * f + rz * r) * speed;
    }
}
