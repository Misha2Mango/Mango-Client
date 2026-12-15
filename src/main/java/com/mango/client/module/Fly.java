package com.mango.client.module;

public class Fly extends Module {
    public Fly() { super("Fly"); }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null) return;
        var o = mc.options;
        double f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
        double l = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
        double fs = Settings.get(Settings.FLY_SPEED);
        double vy = ((o.jumpKey.isPressed() ? 1 : 0) - (o.sneakKey.isPressed() ? 1 : 0)) * fs * 0.66;
        double vx = 0, vz = 0;
        if (f != 0 || l != 0) {
            double len = Math.sqrt(f * f + l * l);
            f /= len; l /= len;
            double yaw = Math.toRadians(p.getYaw());
            double s = fs;
            vx = (-Math.sin(yaw) * f + Math.cos(yaw) * l) * s;
            vz = (Math.cos(yaw) * f + Math.sin(yaw) * l) * s;
        }
        p.setVelocity(vx, vy, vz);
        p.fallDistance = 0;
    }
}
