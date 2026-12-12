package com.mango.client.module;

import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Ambient particles floating around you, drawn on the HUD layer. Pick a style in the menu. */
public class Particles extends Module {
    public static Particles INSTANCE;
    private static final String[] STYLES = {"Mango", "Fireflies", "Sakura", "Snow", "Embers"};
    private static final int MAX = 170;

    private static final class P {
        double x, y, z, vx, vy, vz, age, life, size, seed;
        int rgb;
    }

    private final List<P> ps = new ArrayList<>();
    private final Random rnd = new Random();
    private long last = System.nanoTime();
    private double acc;

    public Particles() {
        super("Particles");
        INSTANCE = this;
    }

    @Override public String[] styles() { return STYLES; }
    @Override public void onDisable() { ps.clear(); }

    private void spawn(double px, double py, double pz) {
        P p = new P();
        double ang = rnd.nextDouble() * Math.PI * 2;
        double rad = 1.5 + rnd.nextDouble() * 7.5;
        p.x = px + Math.cos(ang) * rad;
        p.z = pz + Math.sin(ang) * rad;
        p.seed = rnd.nextDouble() * 100;
        switch (style % STYLES.length) {
            case 0 -> { // Mango: warm motes drifting up
                int[] c = {0xFF9800, 0xFFC107, 0xFFD54F, 0xFF7043};
                p.rgb = c[rnd.nextInt(c.length)];
                p.y = py - 1 + rnd.nextDouble() * 3.5;
                p.vy = 0.35 + rnd.nextDouble() * 0.5;
                p.life = 3.5 + rnd.nextDouble() * 2.5;
                p.size = 1.6 + rnd.nextDouble() * 1.4;
            }
            case 1 -> { // Fireflies: slow wandering glow
                int[] c = {0xE6FF5A, 0xB6FF4A, 0xFFF176};
                p.rgb = c[rnd.nextInt(c.length)];
                p.y = py - 0.5 + rnd.nextDouble() * 3.0;
                p.life = 5 + rnd.nextDouble() * 4;
                p.size = 1.8 + rnd.nextDouble() * 1.0;
            }
            case 2 -> { // Sakura: pink petals falling
                int[] c = {0xFFB7D5, 0xFF8FB8, 0xFFD3E4};
                p.rgb = c[rnd.nextInt(c.length)];
                p.y = py + 2 + rnd.nextDouble() * 5;
                p.vy = -(0.5 + rnd.nextDouble() * 0.4);
                p.life = 6 + rnd.nextDouble() * 3;
                p.size = 2.2 + rnd.nextDouble() * 1.2;
            }
            case 3 -> { // Snow
                int[] c = {0xFFFFFF, 0xE3F2FD, 0xBBDEFB};
                p.rgb = c[rnd.nextInt(c.length)];
                p.y = py + 2 + rnd.nextDouble() * 5;
                p.vy = -(0.7 + rnd.nextDouble() * 0.5);
                p.life = 6 + rnd.nextDouble() * 3;
                p.size = 1.4 + rnd.nextDouble() * 1.0;
            }
            default -> { // Embers: fast sparks rising
                int[] c = {0xFF5722, 0xFF9800, 0xFFC107};
                p.rgb = c[rnd.nextInt(c.length)];
                p.y = py - 1 + rnd.nextDouble() * 2.5;
                p.vy = 0.9 + rnd.nextDouble() * 1.0;
                p.life = 2 + rnd.nextDouble() * 1.6;
                p.size = 1.2 + rnd.nextDouble() * 1.0;
            }
        }
        ps.add(p);
    }

    public static void render(DrawContext ctx) {
        if (INSTANCE == null || !INSTANCE.isEnabled() || mc.player == null || mc.world == null) return;
        INSTANCE.draw(ctx);
    }

    private void draw(DrawContext ctx) {
        if (!Proj.begin()) return;
        long now = System.nanoTime();
        double dt = Math.min((now - last) / 1e9, 0.1);
        last = now;
        int st = style % STYLES.length;

        acc += dt * (st == 3 ? 55 : 38);
        while (acc >= 1 && ps.size() < MAX) {
            spawn(mc.player.getX(), mc.player.getY(), mc.player.getZ());
            acc -= 1;
        }
        if (acc > 3) acc = 0;

        double[] out = new double[3];
        Iterator<P> it = ps.iterator();
        while (it.hasNext()) {
            P p = it.next();
            p.age += dt;
            if (p.age >= p.life) { it.remove(); continue; }

            double sway = Math.sin(p.age * 1.4 + p.seed);
            switch (st) {
                case 1 -> {
                    p.vx = clamp(p.vx + (rnd.nextDouble() - 0.5) * dt * 3, 0.5);
                    p.vy = clamp(p.vy + (rnd.nextDouble() - 0.5) * dt * 2, 0.35);
                    p.vz = clamp(p.vz + (rnd.nextDouble() - 0.5) * dt * 3, 0.5);
                }
                case 2 -> {
                    p.vx = sway * 0.6;
                    p.vz = Math.cos(p.age * 1.1 + p.seed) * 0.4;
                }
                case 3 -> p.vx = sway * 0.15;
                default -> p.vx = sway * 0.18;
            }
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt;

            double a = Math.min(1.0, Math.min(p.age / 0.6, (p.life - p.age) / 0.9));
            if (st == 1 || st == 4) a *= 0.6 + 0.4 * Math.sin(p.age * 8 + p.seed);
            if (a <= 0.02) continue;

            if (!Proj.project(p.x, p.y, p.z, out)) continue;
            int s = (int) Math.max(1, Math.min(7, p.size * 9 / out[2]));
            int sx = (int) out[0] - s / 2, sy = (int) out[1] - s / 2;
            int core = ((int) (a * 235) << 24) | p.rgb;
            int glow = ((int) (a * 55) << 24) | p.rgb;
            ctx.fill(sx - 1, sy - 1, sx + s + 1, sy + s + 1, glow);
            ctx.fill(sx, sy, sx + s, sy + s, core);
        }
    }

    private static double clamp(double v, double lim) { return Math.max(-lim, Math.min(lim, v)); }
}
