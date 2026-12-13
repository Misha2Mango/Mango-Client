package com.mango.client.module;

import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.UUID;

/**
 * Lets your boat pass through blocks. In single player the game also runs a hidden
 * "server" copy of the boat that normally pushes it back out of blocks; the matching
 * VehicleMoveMixin stops that while this module is on. While you are riding, you are
 * also made invulnerable so you don't suffocate inside blocks.
 * Without Boat Fly the boat hovers at its current height; with Boat Fly you steer up/down.
 */
public class BoatNoClip extends Module {
    public static BoatNoClip INSTANCE;
    private UUID lastBoat;

    public BoatNoClip() {
        super("BoatNoClip");
        INSTANCE = this;
    }

    private static boolean flyOn() {
        return BoatFly.INSTANCE != null && BoatFly.INSTANCE.isEnabled();
    }

    @Override
    public void onTick() {
        Entity boat = BoatFly.boatOf(mc.player);
        if (boat == null) {
            if (lastBoat != null) { release(lastBoat); lastBoat = null; }
            return;
        }
        lastBoat = boat.getUuid();
        boat.noClip = true;
        if (!flyOn()) {
            boat.setNoGravity(true);
            boat.setVelocity(boat.getVelocity().x, 0, boat.getVelocity().z);
        }

        var server = mc.getServer();
        if (server == null) return;
        UUID boatId = lastBoat;
        UUID me = mc.player.getUuid();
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
