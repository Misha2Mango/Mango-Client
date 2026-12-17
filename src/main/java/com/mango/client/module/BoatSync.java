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

    /** Move the server copy of the boat to (tx, ty, tz) and keep you riding it. */
    public static void push(Entity boat, double tx, double ty, double tz, boolean noClip) {
        var server = mc.getServer();
        if (server == null || mc.player == null) return;
        UUID boatId = boat.getUuid();
        UUID me = mc.player.getUuid();
        float yaw = boat.getYaw(), pitch = boat.getPitch();
        server.execute(() -> {
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(me);
            for (ServerWorld w : server.getWorlds()) {
                Entity e = w.getEntity(boatId);
                if (e == null) continue;
                e.noClip = noClip;
                e.setNoGravity(true);
                e.updatePositionAndAngles(tx, ty, tz, yaw, pitch);
                e.setVelocity(Vec3d.ZERO);
                if (sp != null) {
                    if (sp.getVehicle() != e) sp.startRiding(e, true, true);   // never let the server copy of you fall off
                    // Riding state alone is not enough for reliable player-data saves. Keep the
                    // integrated server's player coordinates alongside the authoritative boat.
                    // The normal passenger update will apply the boat's seat offset on its tick.
                    sp.setPosition(e.getX(), e.getY(), e.getZ());
                    sp.fallDistance = 0;
                    w.getChunkManager().updatePosition(sp);               // keep chunks loading / saving position
                    debug = String.format("server: boat %.0f %.0f %.0f | you %.0f %.0f %.0f | riding %s",
                            e.getX(), e.getY(), e.getZ(), sp.getX(), sp.getY(), sp.getZ(),
                            sp.getVehicle() == e ? "yes" : "NO");
                }
            }
            if (sp != null) sp.setInvulnerable(noClip);
        });
    }
}
