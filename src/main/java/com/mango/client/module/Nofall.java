package com.mango.client.module;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/**
 * Fall damage is calculated by the (hidden) single-player server, so resetting the
 * client's fall distance isn't enough: we reset the server copy of the player too.
 */
public class Nofall extends Module {
    public Nofall() { super("NoFall"); }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null) return;
        p.fallDistance = 0;

        // cap fall speed so a single tick can never add up to damage
        Vec3d v = p.getVelocity();
        if (v.y < -2.8) p.setVelocity(v.x, -2.8, v.z);

        var server = mc.getServer();
        if (server == null) return;
        UUID id = p.getUuid();
        server.execute(() -> {
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(id);
            if (sp != null) sp.fallDistance = 0;
        });
    }
}
