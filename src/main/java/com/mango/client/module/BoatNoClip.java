package com.mango.client.module;

import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.UUID;

/**
 * Lets your boat pass through blocks. In single player the game also runs a hidden "server" copy of
 * the boat that normally pushes it back out of blocks; the matching VehicleMoveMixin stops that while
 * this module is on. While riding you are made invulnerable so you don't suffocate inside blocks.
 *
 * On its own it steers the boat for you: W/A/S/D move toward where you look (A/D strafe instead of
 * turning the boat), Left Shift = up, Ctrl = down. With Boat Fly also on, Boat Fly does the steering
 * (faster) and this module only adds the noclip.
 */
public class BoatNoClip extends Module {
    public static BoatNoClip INSTANCE;
    private static final double SPEED = 0.6;
    private static final double VERTICAL = 0.5;
    private UUID lastBoat;

    public BoatNoClip() {
        super("BoatNoClip");
        INSTANCE = this;
    }

    private static boolean flyOn() {
        return BoatFly.INSTANCE != null && BoatFly.INSTANCE.isEnabled();
    }

    /** Shift is used for "up", so it must not dismount you. */
    @Override
    public void onPreTick() {
        if (BoatFly.boatOf(mc.player) != null) mc.options.sneakKey.setPressed(false);
    }

    @Override
    public void onTick() {
        var p = mc.player;
        Entity boat = BoatFly.boatOf(p);
        if (boat == null || mc.world == null) {
            if (lastBoat != null) { release(lastBoat); lastBoat = null; }
            return;
        }
        lastBoat = boat.getUuid();
        boat.noClip = true;

        if (!flyOn()) {
            var o = mc.options;
            double f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
            double l = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
            double vy = (Keys.shift() ? VERTICAL : 0) - (Keys.ctrl() ? VERTICAL : 0);

            double minY = mc.world.getBottomY() + 1.0;
            double maxY = mc.world.getBottomY() + mc.world.getHeight() + 64.0;
            if (boat.getY() <= minY && vy < 0) vy = 0;
            if (boat.getY() >= maxY && vy > 0) vy = 0;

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

        var server = mc.getServer();
        if (server == null) return;
        UUID boatId = lastBoat;
        UUID me = p.getUuid();
        server.execute(() -> {
            for (ServerWorld w : server.getWorlds()) {
                Entity e = w.getEntity(boatId);
                if (e != null) e.noClip = true;
            }
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(me);
            if (sp != null) sp.setInvulnerable(true);
        });
    }

    private static void release(UUID boatId) {
        var server = mc.getServer();
        if (server == null || mc.player == null) return;
        UUID me = mc.player.getUuid();
        server.execute(() -> {
            if (boatId != null) {
                for (ServerWorld w : server.getWorlds()) {
                    Entity e = w.getEntity(boatId);
                    if (e != null) e.noClip = false;
                }
            }
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(me);
            if (sp != null) sp.setInvulnerable(false);
        });
    }

    @Override
    public void onDisable() {
        Entity boat = BoatFly.boatOf(mc.player);
        if (boat != null) {
            boat.noClip = false;
            if (!flyOn()) boat.setNoGravity(false);
        }
        release(lastBoat);
        lastBoat = null;
    }
}
