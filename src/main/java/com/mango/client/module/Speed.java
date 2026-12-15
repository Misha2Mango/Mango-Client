package com.mango.client.module;

import net.minecraft.util.math.Vec3d;

public class Speed extends Module {
    public Speed() { super("Speed"); }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null || !p.isOnGround()) return;
        var o = mc.options;
        double f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
        double l = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
        if (f == 0 && l == 0) return;
        double len = Math.sqrt(f * f + l * l);
        f /= len; l /= len;
        double yaw = Math.toRadians(p.getYaw());
        double s = Settings.get(Settings.GROUND_SPEED);
        double vx = (-Math.sin(yaw) * f + Math.cos(yaw) * l) * s;
        double vz = (Math.cos(yaw) * f + Math.sin(yaw) * l) * s;
        Vec3d v = p.getVelocity();
        p.setVelocity(vx, v.y, vz);
    }
}
