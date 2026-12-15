package com.mango.client.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;

/** Projects world coordinates onto the screen so we can draw ESP shapes on the HUD layer. */
public final class Proj {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static double cx, cy, cz, fx, fy, fz, rx, ry, rz, ux, uy, uz, tan, aspect;
    private static int sw, sh;
    private static double horizon;
    private static final double[] T = new double[3];
    private static final double NEAR = 0.05;

    private Proj() {}

    public static boolean begin() {
        if (mc.player == null || mc.world == null) return false;
        Camera cam = mc.gameRenderer.getCamera();
        if (Freecam.INSTANCE != null && Freecam.INSTANCE.isEnabled()) {
            cx = Freecam.INSTANCE.x; cy = Freecam.INSTANCE.y; cz = Freecam.INSTANCE.z;
        } else if (Freelook.INSTANCE != null && Freelook.INSTANCE.isEnabled() && Freelook.INSTANCE.applied) {
            double[] fp = Freelook.INSTANCE.cameraPos();
            cx = fp[0]; cy = fp[1]; cz = fp[2];
        } else {
            cx = mc.player.getX(); cy = mc.player.getEyeY(); cz = mc.player.getZ();
        }
        double yaw = Math.toRadians(cam.getYaw());
        double pitch = Math.toRadians(cam.getPitch());
        double cyaw = Math.cos(yaw), syaw = Math.sin(yaw);
        double cpit = Math.cos(pitch), spit = Math.sin(pitch);
        fx = -syaw * cpit; fy = -spit; fz = cyaw * cpit;
        rx = -cyaw; ry = 0; rz = -syaw;
        ux = ry * fz - rz * fy; uy = rz * fx - rx * fz; uz = rx * fy - ry * fx;
        sw = mc.getWindow().getScaledWidth();
        sh = mc.getWindow().getScaledHeight();
        tan = Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2.0);
        aspect = (double) sw / sh;
        double pc = Math.max(-1.45, Math.min(1.45, pitch));
        horizon = sh / 2.0 - Math.tan(pc) / tan * sh / 2.0;
        return true;
    }

    /** Screen Y of the horizon line for the current camera pitch. */
    public static double horizonY() { return horizon; }

    /** World point -> screen. out = {x, y, distanceAlongView}. False if behind the camera. */
    public static boolean project(double wx, double wy, double wz, double[] out) {
        toCam(wx, wy, wz, T);
        if (T[2] < NEAR) return false;
        out[0] = screenX(T); out[1] = screenY(T); out[2] = T[2];
        return true;
    }

    /** Direction (e.g. a star) -> screen. */
    public static boolean projectDir(double dx, double dy, double dz, double[] out) {
        T[0] = dx * rx + dy * ry + dz * rz;
        T[1] = dx * ux + dy * uy + dz * uz;
        T[2] = dx * fx + dy * fy + dz * fz;
        if (T[2] < NEAR) return false;
        out[0] = screenX(T); out[1] = screenY(T); out[2] = T[2];
        return true;
    }

    private static void toCam(double wx, double wy, double wz, double[] out) {
        double dx = wx - cx, dy = wy - cy, dz = wz - cz;
        out[0] = dx * rx + dy * ry + dz * rz;
        out[1] = dx * ux + dy * uy + dz * uz;
        out[2] = dx * fx + dy * fy + dz * fz;
    }

    private static double screenX(double[] c) { return (c[0] / (c[2] * tan * aspect) + 1.0) / 2.0 * sw; }
    private static double screenY(double[] c) { return (1.0 - c[1] / (c[2] * tan)) / 2.0 * sh; }

    /** Draws a line between two world points (clipped to the screen and the near plane). */
    public static void line(DrawContext ctx, double ax, double ay, double az,
                            double bx, double by, double bz, int color, int thick, int step) {
        double[] a = new double[3], b = new double[3];
        toCam(ax, ay, az, a);
        toCam(bx, by, bz, b);
        if (a[2] < NEAR && b[2] < NEAR) return;
        if (a[2] < NEAR) {
            double t = (NEAR - a[2]) / (b[2] - a[2]);
            for (int i = 0; i < 3; i++) a[i] = a[i] + t * (b[i] - a[i]);
        } else if (b[2] < NEAR) {
            double t = (NEAR - b[2]) / (a[2] - b[2]);
            for (int i = 0; i < 3; i++) b[i] = b[i] + t * (a[i] - b[i]);
        }
        double x1 = screenX(a), y1 = screenY(a), x2 = screenX(b), y2 = screenY(b);
        double dx = x2 - x1, dy = y2 - y1;

        // Liang-Barsky clip to the screen
        double xmin = -2, xmax = sw + 2, ymin = -2, ymax = sh + 2;
        double[] p = {-dx, dx, -dy, dy};
        double[] q = {x1 - xmin, xmax - x1, y1 - ymin, ymax - y1};
        double t0 = 0, t1 = 1;
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0) {
                if (q[i] < 0) return;
            } else {
                double r = q[i] / p[i];
                if (p[i] < 0) { if (r > t1) return; if (r > t0) t0 = r; }
                else          { if (r < t0) return; if (r < t1) t1 = r; }
            }
        }
        double sx = x1 + dx * t0, sy = y1 + dy * t0;
        double ex = x1 + dx * t1, ey = y1 + dy * t1;
        double len = Math.max(Math.abs(ex - sx), Math.abs(ey - sy));
        int steps = (int) Math.min(Math.max(len / step, 1), 500);
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            int px = (int) (sx + (ex - sx) * t);
            int py = (int) (sy + (ey - sy) * t);
            ctx.fill(px, py, px + thick, py + thick, color);
        }
    }

    /** Line from just in front of the camera (the crosshair) to a world point. */
    public static void tracer(DrawContext ctx, double tx, double ty, double tz, int color, int thick, int step) {
        line(ctx, cx + fx * 0.6, cy + fy * 0.6, cz + fz * 0.6, tx, ty, tz, color, thick, step);
    }

    /** 12-edge wireframe box between two world corners. */
    public static void wire(DrawContext ctx, double x0, double y0, double z0,
                            double x1, double y1, double z1, int color, int thick, int step) {
        line(ctx, x0, y0, z0, x1, y0, z0, color, thick, step);
        line(ctx, x1, y0, z0, x1, y0, z1, color, thick, step);
        line(ctx, x1, y0, z1, x0, y0, z1, color, thick, step);
        line(ctx, x0, y0, z1, x0, y0, z0, color, thick, step);
        line(ctx, x0, y1, z0, x1, y1, z0, color, thick, step);
        line(ctx, x1, y1, z0, x1, y1, z1, color, thick, step);
        line(ctx, x1, y1, z1, x0, y1, z1, color, thick, step);
        line(ctx, x0, y1, z1, x0, y1, z0, color, thick, step);
        line(ctx, x0, y0, z0, x0, y1, z0, color, thick, step);
        line(ctx, x1, y0, z0, x1, y1, z0, color, thick, step);
        line(ctx, x1, y0, z1, x1, y1, z1, color, thick, step);
        line(ctx, x0, y0, z1, x0, y1, z1, color, thick, step);
    }

    /** 2D outline around one block. */
    public static void box(DrawContext ctx, double x, double y, double z, int color) {
        double minX = 1e9, minY = 1e9, maxX = -1e9, maxY = -1e9;
        double[] c = new double[3];
        for (int i = 0; i < 8; i++) {
            toCam(x + (i & 1), y + ((i >> 1) & 1), z + ((i >> 2) & 1), c);
            if (c[2] < NEAR) return;
            double px = screenX(c), py = screenY(c);
            minX = Math.min(minX, px); maxX = Math.max(maxX, px);
            minY = Math.min(minY, py); maxY = Math.max(maxY, py);
        }
        if (maxX < 0 || minX > sw || maxY < 0 || minY > sh) return;
        if (maxX - minX > sw * 2 || maxY - minY > sh * 2) return;
        int x1 = (int) minX, y1 = (int) minY, x2 = (int) maxX, y2 = (int) maxY;
        if (x2 - x1 < 3) x2 = x1 + 3;
        if (y2 - y1 < 3) y2 = y1 + 3;
        ctx.fill(x1, y1, x2, y1 + 1, color);
        ctx.fill(x1, y2 - 1, x2, y2, color);
        ctx.fill(x1, y1, x1 + 1, y2, color);
        ctx.fill(x2 - 1, y1, x2, y2, color);
    }
}
