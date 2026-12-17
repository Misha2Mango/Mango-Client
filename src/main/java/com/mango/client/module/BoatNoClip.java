package com.mango.client.module;

import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/**
 * Ghost boat: pass through blocks while riding (also below bedrock, down to 2 blocks above the void
 * kill line). The hidden server copy of the boat is moved by BoatSync; if the next position is inside
 * blocks it is already there before the server's "would this end up inside blocks?" check can run.
 * If something still pushes the boat away from where it should be, it is put back ("fixes").
 *
 * On its own it steers the boat (W/A/S/D toward where you look, A/D strafe, Left Shift up, Ctrl down).
 * With Boat Fly on, Boat Fly steers and this module only adds the noclip. You are invulnerable while
 * riding so you don't suffocate inside blocks.
 */
public class BoatNoClip extends Module {
    public static BoatNoClip INSTANCE;

    private UUID lastBoat;
    private Vec3d expected;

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

    private static boolean solidAt(Entity boat, Vec3d to) {
        Box box = boat.getBoundingBox()
                .offset(to.x - boat.getX(), to.y - boat.getY(), to.z - boat.getZ())
                .contract(0.0625);
        return mc.world.getBlockCollisions(boat, box).iterator().hasNext();
    }

    @Override
    public void onTick() {
        var p = mc.player;
        Entity boat = BoatFly.boatOf(p);
        if (boat == null || mc.world == null) {
            if (lastBoat != null) release();
            expected = null;
            return;
        }
        lastBoat = boat.getUuid();
        boat.noClip = true;
        boat.setNoGravity(true);

        // 1) if something pushed the boat away from where we sent it, put it back
        Vec3d now = new Vec3d(boat.getX(), boat.getY(), boat.getZ());
        if (expected != null && now.squaredDistanceTo(expected) > 0.0025) {
            boat.setPosition(expected);
            now = expected;
            BoatSync.corrections++;
        }

        // 2) steering (only when Boat Fly isn't doing it)
        if (!flyOn()) {
            var o = mc.options;
            double f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
            double l = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
            double vert = BoatFly.vertical();
            double vy = (Keys.shift() ? vert : 0) - (Keys.ctrl() ? vert : 0);
            double vx = 0, vz = 0;
            if (f != 0 || l != 0) {
                double len = Math.sqrt(f * f + l * l);
                f /= len; l /= len;
                double yaw = Math.toRadians(p.getYaw());
                double sp = BoatFly.speed();
                vx = (-Math.sin(yaw) * f + Math.cos(yaw) * l) * sp;
                vz = (Math.cos(yaw) * f + Math.sin(yaw) * l) * sp;
            }
            boolean stall = (vx != 0 || vz != 0) && BoatSync.chunksNotReady(boat, vx, vz);
            BoatSync.waiting = stall;
            if (stall) { vx = 0; vz = 0; }

            boat.setYaw(p.getYaw());
            boat.setVelocity(vx, vy, vz);
            boat.fallDistance = 0;
        }

        // 3) depth limit. You can go BELOW bedrock (the world bottom is Y -64 in the overworld); the game
        //    only kills things once they are 64 blocks under the world bottom (Y -128), so stop 2 short.
        Vec3d vel = boat.getVelocity();
        double minY = mc.world.getBottomY() - 62.0;
        double maxY = mc.world.getBottomY() + mc.world.getHeight() + 64.0;
        double vy2 = vel.y;
        if (now.y + vy2 < minY) vy2 = Math.max(vy2, minY - now.y);
        if (now.y + vy2 > maxY) vy2 = Math.min(vy2, maxY - now.y);
        if (vy2 != vel.y) {
            boat.setVelocity(vel.x, vy2, vel.z);
            vel = boat.getVelocity();
        }

        Vec3d next = now.add(vel);
        expected = next;

        // 4) keep the hidden server copy in step. If the next spot is inside blocks the server copy is
        //    moved there first, so its "would this end up inside blocks?" check can never trip.
        Vec3d target = solidAt(boat, next) ? next : now;
        BoatSync.push(boat, target.x, target.y, target.z, true);
    }

    /** Undo everything when you leave the boat or switch the module off. */
    private void release() {
        var server = mc.getServer();
        UUID boatId = lastBoat;
        UUID me = mc.player == null ? null : mc.player.getUuid();
        if (server != null) {
            server.execute(() -> {
                if (boatId != null) {
                    for (ServerWorld w : server.getWorlds()) {
                        Entity e = w.getEntity(boatId);
                        if (e != null) e.noClip = false;
                    }
                }
                if (me != null) {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(me);
                    if (sp != null) sp.setInvulnerable(false);
                }
            });
        }
        Entity boat = BoatFly.boatOf(mc.player);
        if (boat != null) boat.noClip = false;
        lastBoat = null;
        expected = null;
        BoatSync.waiting = false;
    }

    @Override
    public void onDisable() {
        Entity boat = BoatFly.boatOf(mc.player);
        if (boat != null && lastBoat == null) lastBoat = boat.getUuid();
        release();
    }
}
