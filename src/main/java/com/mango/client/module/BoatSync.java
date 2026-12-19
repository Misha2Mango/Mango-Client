package com.mango.client.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.EmptyChunk;

import java.util.UUID;

/**
 * Keeps the hidden single-player server in step with the boat you fly (BoatFly and BoatNoClip).
 * Every tick the server copy of the boat is put where your boat is, the server copy of YOU is kept
 * riding it, and the server is told to load chunks around that spot (so the world keeps loading and
 * your position is saved properly). It also stops you from flying faster than chunks can load.
 */
public final class BoatSync {
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    /** debug counters / text shown on the HUD while riding */
    public static volatile int recvHits, sendHits, corrections;
    public static volatile String debug = "";
    public static volatile boolean waiting;

    private BoatSync() {}

    /** BoatFly or BoatNoClip is on and you are in a boat. */
    public static boolean active() {
        boolean on = (BoatFly.INSTANCE != null && BoatFly.INSTANCE.isEnabled())
                || (BoatNoClip.INSTANCE != null && BoatNoClip.INSTANCE.isEnabled());
        return on && BoatFly.boatOf(mc.player) != null;
    }

    /**
     * True if the ground a few chunks ahead has not loaded yet. The boat then holds still until it has,
     * instead of flying out into empty void and leaving the server behind.
     */
    public static boolean chunksNotReady(Entity boat, double vx, double vz) {
        if (mc.world == null || Math.round(Settings.get(Settings.CHUNK_SAFE)) < 1) return false;
        double len = Math.sqrt(vx * vx + vz * vz);
        if (len < 1e-6) return false;
        int ahead = Math.max(1, Math.min(4, mc.options.getClampedViewDistance() - 1));
        double dist = ahead * 16.0;
        int cx = ((int) Math.floor(boat.getX() + vx / len * dist)) >> 4;
        int cz = ((int) Math.floor(boat.getZ() + vz / len * dist)) >> 4;
        return mc.world.getChunk(cx, cz) instanceof EmptyChunk;
    }

    /**
     * Move the server copy of the boat to (tx, ty, tz) AND move the server copy of you to where your boat
     * is right now. The server player is set directly (not left to "ride along"), so the server always
     * knows where you really are: chunks load around you, thrown pearls start from the right place, and
     * the position that gets saved when you leave the world is correct.
     */
    public static void push(Entity boat, double tx, double ty, double tz, boolean noClip) {
        var server = mc.getServer();
        var cp = mc.player;
        if (server == null || cp == null) return;
        UUID boatId = boat.getUuid();
        UUID me = cp.getUuid();
        float yaw = boat.getYaw(), pitch = boat.getPitch();
        // where you sit relative to the boat, and where the client boat is right now
        double bx = boat.getX(), by = boat.getY(), bz = boat.getZ();
        double ox = cp.getX() - bx, oy = cp.getY() - by, oz = cp.getZ() - bz;

        server.execute(() -> {
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(me);
            boolean found = false;
            for (ServerWorld w : server.getWorlds()) {
                Entity e = w.getEntity(boatId);
                if (e == null) continue;
                found = true;
                e.noClip = noClip;
                e.setNoGravity(true);
                e.updatePositionAndAngles(tx, ty, tz, yaw, pitch);
                e.setVelocity(Vec3d.ZERO);
                if (sp != null) {
                    if (sp.getVehicle() != e) sp.startRiding(e, true, true);   // keep the server copy of you in the boat
                    sp.setPosition(bx + ox, by + oy, bz + oz);                  // ...and exactly where you are
                    w.getChunkManager().updatePosition(sp);                      // load chunks / save position here
                }
            }
            if (!found && sp != null) {
                // the server doesn't know this boat: at least keep YOU where you are
                sp.setPosition(bx + ox, by + oy, bz + oz);
                for (ServerWorld w : server.getWorlds()) {
                    if (w.getPlayerByUuid(me) != null) w.getChunkManager().updatePosition(sp);
                }
            }
            if (sp != null) sp.setInvulnerable(noClip);

            if (sp == null) {
                debug = "server: no player found";
            } else {
                debug = String.format("server: you %.0f %.0f %.0f | boat %s | riding %s",
                        sp.getX(), sp.getY(), sp.getZ(), found ? "found" : "NOT FOUND",
                        sp.getVehicle() != null ? "yes" : "NO");
            }
        });
    }
}
