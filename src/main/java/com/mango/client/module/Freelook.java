package com.mango.client.module;

import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;

/**
 * Look around your character without turning it: the camera orbits you (through walls) while your
 * body, aim and movement direction stay put. Mode TOGGLE = press the key on/off, HOLD = only while held.
 */
public class Freelook extends Module {
    public static Freelook INSTANCE;
    private static final String[] STYLES = {"Toggle", "Hold"};

    public float camYaw, camPitch;
    /** Set by the camera mixin; used to switch the module off if the hook isn't available. */
    public volatile boolean applied;
    private volatile boolean lookHooked;
    private float bodyYaw, bodyPitch;
    private Perspective previous;
    private int ticks;
    private long lastTickNs = System.nanoTime();

    public Freelook() {
        super("Freelook");
        INSTANCE = this;
    }

    @Override public String[] styles() { return STYLES; }
    @Override public String styleLabel() { return "MODE"; }
    @Override public boolean isHold() { return style % STYLES.length == 1; }

    @Override
    public void onEnable() {
        var p = mc.player;
        if (p == null) return;
        camYaw = bodyYaw = p.getYaw();
        camPitch = bodyPitch = p.getPitch();
        applied = false;
        lookHooked = false;
        ticks = 0;
        previous = mc.options.getPerspective();
        mc.options.setPerspective(Perspective.THIRD_PERSON_BACK); // so you can see your character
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

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null) return;
        lastTickNs = System.nanoTime();

        if (lookHooked) {
            bodyYaw = p.getYaw();      // follow changes the game makes (e.g. riding a boat)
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

        if (++ticks == 30 && !applied) {
            toggle();
            p.sendMessage(Text.literal("Freelook isn't supported on this version."), true);
        }
    }

    /** Camera position: behind your head along the freelook direction, smoothed between ticks. */
    public double[] cameraPos() {
        var p = mc.player;
        Entity e = p;
        double a = Math.min(1.0, (System.nanoTime() - lastTickNs) / 50_000_000.0);
        double px = e.lastRenderX + (p.getX() - e.lastRenderX) * a;
        double py = e.lastRenderY + (p.getY() - e.lastRenderY) * a + (p.getEyeY() - p.getY());
        double pz = e.lastRenderZ + (p.getZ() - e.lastRenderZ) * a;

        double yr = Math.toRadians(camYaw), pr = Math.toRadians(camPitch);
        double lx = -Math.sin(yr) * Math.cos(pr), ly = -Math.sin(pr), lz = Math.cos(yr) * Math.cos(pr);
        double d = Settings.get(Settings.FREELOOK_DIST);
        return new double[]{px - lx * d, py - ly * d, pz - lz * d};
    }
}
