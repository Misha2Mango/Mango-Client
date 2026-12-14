package com.mango.client.module;

import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Boats normally fight us: they snap to the water surface, float, slow down and even throw you
 * out after a few seconds under water. While BoatFly / BoatNoClip is on, the boat you ride is
 * put in this set and BoatPhysicsMixin switches that vanilla physics off (client and server copy).
 */
public final class BoatPhysics {
    public static final Set<UUID> GHOSTS = ConcurrentHashMap.newKeySet();

    private BoatPhysics() {}

    public static boolean is(Entity e) {
        return e != null && !GHOSTS.isEmpty() && GHOSTS.contains(e.getUuid());
    }

    /** Called once per client tick. */
    public static void sync() {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        boolean wanted = (BoatFly.INSTANCE != null && BoatFly.INSTANCE.isEnabled())
                || (BoatNoClip.INSTANCE != null && BoatNoClip.INSTANCE.isEnabled());
        Entity boat = BoatFly.boatOf(mc.player);
        if (wanted && boat != null) {
            GHOSTS.add(boat.getUuid());
            return;
        }
        if (GHOSTS.isEmpty()) return;

        // not riding / modules off: give every marked boat its normal behaviour back
        Set<UUID> ids = new HashSet<>(GHOSTS);
        GHOSTS.clear();
        if (mc.world != null) {
            for (Entity e : mc.world.getEntities()) {
                if (ids.contains(e.getUuid())) { e.setNoGravity(false); e.noClip = false; }
            }
        }
        var server = mc.getServer();
        if (server != null) {
            server.execute(() -> {
                for (ServerWorld w : server.getWorlds()) {
                    for (UUID id : ids) {
                        Entity e = w.getEntity(id);
                        if (e != null) { e.setNoGravity(false); e.noClip = false; }
                    }
                }
            });
        }
    }
}
