package com.mango.client.module;

import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/**
 * Ghost boat. While riding a boat, this module moves the boat itself (W/A/S/D follow where you look,
 * Shift = up, Ctrl = down) and lets it pass through blocks. Vanilla boat physics (water, buoyancy,
 * friction) are bypassed, which is what made noclip glitchy in caves. The hidden single-player
 * server copy of the boat is kept in sync, and you are made invulnerable while riding so you don't
 * suffocate inside blocks. With Boat Fly on as well, it moves faster.
 */
public class BoatNoClip extends Module {
    public static BoatNoClip INSTANCE;
    private UUID lastBoatId;
    private Entity lastBoat;

    public BoatNoClip() {
        super("BoatNoClip");
        INSTANCE = this;
    }

    @Override
    public void onPreTick() {
        Entity boat = BoatFly.boatOf(mc.player);
        if (boat == null) return;
        mc.options.sneakKey.setPressed(false);   // Shift must not dismount you
        boat.noClip = true;
        boat.setVelocity(Vec3d.ZERO);            // cancel leftover vanilla physics
    }

    @Override
    public void onTick() {
        var p = mc.player;
        Entity boat = BoatFly.boatOf(p);
        if (boat == null || mc.world == null) {
            if (lastBoatId != null) { release(); }
            return;
        }
        lastBoat = boat;
        lastBoatId = boat.getUuid();

        boolean fast = BoatFly.INSTANCE != null && BoatFly.INSTANCE.isEnabled();
        double speed = fast ? BoatFly.SPEED : 0.55;
        double vert = fast ? BoatFly.VERTICAL : 0.4;

        var o = mc.options;
        double f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
        double l = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
        double dy = (Keys.shift() ? vert : 0) - (Keys.ctrl() ? vert : 0);
        double dx = 0, dz = 0;
        if (f != 0 || l != 0) {
            double len = Math.sqrt(f * f + l * l);
            f /= len; l /= len;
            double yaw = Math.toRadians(p.getYaw());
            dx = (-Math.sin(yaw) * f + Math.cos(yaw) * l) * speed;
            dz = (Math.cos(yaw) * f + Math.sin(yaw) * l) * speed;
        }

        // stay inside the world's height range (the void kills boats)
        double minY = mc.world.getBottomY() + 1.0;
        double maxY = mc.world.getBottomY() + mc.world.getHeight() + 64.0;
        double nx = boat.getX() + dx;
        double ny = Math.max(minY, Math.min(maxY, boat.getY() + dy));
        double nz = boat.getZ() + dz;

        boat.noClip = true;
        boat.setNoGravity(true);
        boat.setYaw(p.getYaw());
        boat.setPosition(nx, ny, nz);
        boat.setVelocity(Vec3d.ZERO);
        boat.fallDistance = 0;

        // keep the hidden single-player server copy in step with the client boat
        var server = mc.getServer();
        if (server == null) return;
        UUID boatId = lastBoatId;
        UUID me = p.getUuid();
        float yawOut = boat.getYaw(), pitchOut = boat.getPitch();
        server.execute(() -> {
            for (ServerWorld w : server.getWorlds()) {
                Entity e = w.getEntity(boatId);
                if (e != null) {
                    e.noClip = true;
                    e.setNoGravity(true);
                    e.updatePositionAndAngles(nx, ny, nz, yawOut, pitchOut);
                    e.setVelocity(Vec3d.ZERO);
                }
            }
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(me);
            if (sp != null) sp.setInvulnerable(true);
        });
    }

    /** Undo everything when you leave the boat or switch the module off. */
    private void release() {
        if (lastBoat != null) {
            lastBoat.noClip = false;
            if (BoatFly.INSTANCE == null || !BoatFly.INSTANCE.isEnabled()) lastBoat.setNoGravity(false);
        }
        var server = mc.getServer();
        UUID boatId = lastBoatId;
        UUID me = mc.player == null ? null : mc.player.getUuid();
        if (server != null) {
            server.execute(() -> {
                if (boatId != null) {
                    for (ServerWorld w : server.getWorlds()) {
                        Entity e = w.getEntity(boatId);
                        if (e != null) { e.noClip = false; e.setNoGravity(false); }
                    }
                }
                if (me != null) {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(me);
                    if (sp != null) sp.setInvulnerable(false);
                }
            });
        }
        lastBoat = null;
        lastBoatId = null;
    }

    @Override
    public void onDisable() {
        // also covers the case where the boat reference is already gone
        Entity boat = BoatFly.boatOf(mc.player);
        if (boat != null) { lastBoat = boat; lastBoatId = boat.getUuid(); }
        release();
    }
}
