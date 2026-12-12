package com.mango.client.module;

import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;

import java.util.UUID;

/**
 * Lets your boat pass through blocks. In single player the game runs a separate
 * "server" copy of the boat that pushes it back out of blocks, so we also switch
 * noClip on for that server copy.
 */
public class BoatNoClip extends Module {
    private UUID lastBoat;

    public BoatNoClip() { super("BoatNoClip"); }

    private static void setServerNoClip(UUID id, boolean value) {
        var server = mc.getServer();
        if (server == null || id == null) return;
        server.execute(() -> {
            for (ServerWorld w : server.getWorlds()) {
                Entity e = w.getEntity(id);
                if (e != null) e.noClip = value;
            }
        });
    }

    @Override
    public void onTick() {
        Entity boat = BoatFly.boatOf(mc.player);
        if (boat == null) {
            if (lastBoat != null) { setServerNoClip(lastBoat, false); lastBoat = null; }
            return;
        }
        lastBoat = boat.getUuid();
        boat.noClip = true;
        setServerNoClip(lastBoat, true);
    }

    @Override
    public void onDisable() {
        Entity boat = BoatFly.boatOf(mc.player);
        if (boat != null) boat.noClip = false;
        setServerNoClip(lastBoat, false);
        lastBoat = null;
    }
}
