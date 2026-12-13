package com.mango.client.module;

import net.minecraft.entity.Entity;
import net.minecraft.registry.tag.EntityTypeTags;

/** In a boat: W/A/S/D to move, SHIFT = up, CTRL = down. */
public class BoatFly extends Module {
    public static final double SPEED = 1.2;
    public static final double VERTICAL = 0.6;

    public static BoatFly INSTANCE;

    public BoatFly() { super("BoatFly"); INSTANCE = this; }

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
        // when BoatNoClip is on it moves the boat itself (using these same speeds)
        if (BoatNoClip.INSTANCE != null && BoatNoClip.INSTANCE.isEnabled()) return;
        var p = mc.player;
        Entity boat = boatOf(p);
        if (boat == null) return;

        var o = mc.options;
        double f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
        double l = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
        double vy = (Keys.shift() ? VERTICAL : 0) - (Keys.ctrl() ? VERTICAL : 0);

        double vx = 0, vz = 0;
        if (f != 0 || l != 0) {
            double len = Math.sqrt(f * f + l * l);
            f /= len; l /= len;
            double yaw = Math.toRadians(p.getYaw());
            vx = (-Math.sin(yaw) * f + Math.cos(yaw) * l) * SPEED;
            vz = (Math.cos(yaw) * f + Math.sin(yaw) * l) * SPEED;
        }

        boat.setYaw(p.getYaw());
        boat.setNoGravity(true);
        boat.setVelocity(vx, vy, vz);
        boat.fallDistance = 0;
    }

    @Override
    public void onDisable() {
        Entity boat = boatOf(mc.player);
        if (boat != null) boat.setNoGravity(false);
    }
}
