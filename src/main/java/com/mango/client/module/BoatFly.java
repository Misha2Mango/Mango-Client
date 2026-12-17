package com.mango.client.module;

import net.minecraft.entity.Entity;
import net.minecraft.registry.tag.EntityTypeTags;

/** In a boat: W/A/S/D move, Left Shift = up, Ctrl = down. Pick the speed with the SPEED chip. */
public class BoatFly extends Module {
    public static BoatFly INSTANCE;
    private static final String[] STYLES = {"Normal", "Fast", "Turbo"};
    private static final double[] SPEEDS = {1.2, 2.4, 4.0};
    private static final double[] VERT = {0.6, 1.1, 1.8};

    public BoatFly() {
        super("BoatFly");
        INSTANCE = this;
        style = 1; // Fast by default
    }

    @Override public String[] styles() { return STYLES; }
    @Override public String styleLabel() { return "SPEED"; }

    public static double speed() { return SPEEDS[(INSTANCE == null ? 1 : INSTANCE.style) % SPEEDS.length]; }
    public static double vertical() { return VERT[(INSTANCE == null ? 1 : INSTANCE.style) % VERT.length]; }

    public static Entity boatOf(net.minecraft.entity.player.PlayerEntity p) {
        Entity v = p == null ? null : p.getVehicle();
        return (v != null && v.getType().isIn(EntityTypeTags.BOAT)) ? v : null;
    }

    /** Stop the game from seeing Shift so it doesn't kick you out of the boat. */
    @Override
    public void onPreTick() {
        if (boatOf(mc.player) != null) mc.options.sneakKey.setPressed(false);
    }

    @Override
    public void onTick() {
        var p = mc.player;
        Entity boat = boatOf(p);
        if (boat == null) return;

        var o = mc.options;
        double f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
        double l = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
        double vert = vertical();
        double vy = (Keys.shift() ? vert : 0) - (Keys.ctrl() ? vert : 0);

        double vx = 0, vz = 0;
        if (f != 0 || l != 0) {
            double len = Math.sqrt(f * f + l * l);
            f /= len; l /= len;
            double yaw = Math.toRadians(p.getYaw());
            double sp = speed();
            vx = (-Math.sin(yaw) * f + Math.cos(yaw) * l) * sp;
            vz = (Math.cos(yaw) * f + Math.sin(yaw) * l) * sp;
        }

        // don't outrun the chunk loader
        boolean stall = (vx != 0 || vz != 0) && BoatSync.chunksNotReady(boat, vx, vz);
        BoatSync.waiting = stall;
        if (stall) { vx = 0; vz = 0; }

        boat.setYaw(p.getYaw());
        boat.setNoGravity(true);
        boat.setVelocity(vx, vy, vz);
        boat.fallDistance = 0;

        // BoatNoClip does its own (noclip-aware) syncing when it is on
        if (BoatNoClip.INSTANCE == null || !BoatNoClip.INSTANCE.isEnabled()) {
            BoatSync.push(boat, boat.getX(), boat.getY(), boat.getZ(), false);
        }
    }

    @Override
    public void onDisable() {
        Entity boat = boatOf(mc.player);
        if (boat != null && (BoatNoClip.INSTANCE == null || !BoatNoClip.INSTANCE.isEnabled())) boat.setNoGravity(false);
        BoatSync.waiting = false;
    }
}
