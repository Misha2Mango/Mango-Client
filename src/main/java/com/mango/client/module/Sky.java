package com.mango.client.module;

import net.minecraft.client.gui.DrawContext;

import java.util.Random;

/**
 * A coloured sky glow + twinkling stars drawn above the horizon on the HUD layer
 * (only while you can see the sky). Pick a style in the menu.
 */
public class Sky extends Module {
    public static Sky INSTANCE;
    private static final String[] STYLES = {"Sunset", "Aurora", "Rose", "Ice", "Mango"};
    private static final double[][] STARS = new double[150][3];

    static {
        Random r = new Random(7);
        for (double[] s : STARS) {
            double y = 0.05 + r.nextDouble() * 0.95;
            double phi = r.nextDouble() * Math.PI * 2;
            double rad = Math.sqrt(1 - y * y);
            s[0] = rad * Math.cos(phi); s[1] = y; s[2] = rad * Math.sin(phi);
        }
    }

    public Sky() {
        super("Sky");
        INSTANCE = this;
    }

    @Override public String[] styles() { return STYLES; }

    public static void render(DrawContext ctx) {
        if (INSTANCE == null || !INSTANCE.isEnabled() || mc.world == null || mc.player == null) return;
        if (!mc.world.isSkyVisible(mc.player.getBlockPos())) return;
        if (!Proj.begin()) return;

        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        int hy = (int) Math.max(0, Math.min(sh, Proj.horizonY()));
        if (hy <= 2) return;

        int st = INSTANCE.style % STYLES.length;
        double t = System.currentTimeMillis() / 1000.0;
        int top, bottom;
        double stars;
        if (st == 0)      { top = 0x2A1E2A6E; bottom = 0x70FF7A2E; stars = 0.5; }
        else if (st == 1) { top = 0x2A06204A; bottom = 0x4020FFB0; stars = 1.0; }
        else if (st == 2) { top = 0x26FF9DC4; bottom = 0x66FF5C9A; stars = 0.6; }
        else if (st == 3) { top = 0x2640A0FF; bottom = 0x5090E8FF; stars = 1.0; }
        else              { top = 0x26FF9800; bottom = 0x70FFD54F; stars = 0.3; }

        ctx.fillGradient(0, 0, sw, hy, top, bottom);
        // soft haze just below the horizon
        ctx.fillGradient(0, hy, sw, Math.min(sh, hy + 26), (bottom & 0x00FFFFFF) | 0x38000000, bottom & 0x00FFFFFF);

        if (st == 1) { // aurora curtains
            for (int x = 0; x < sw; x += 6) {
                double w1 = Math.sin(x * 0.012 + t * 0.6), w2 = Math.sin(x * 0.031 - t * 0.9);
                int hh = (int) (30 + (w1 + w2 + 2) * 22);
                double mix = (Math.sin(x * 0.008 + t * 0.4) + 1) / 2;
                int rgb = ((int) (60 + mix * 100) << 16) | ((int) (255 - mix * 120) << 8) | (int) (150 + mix * 105);
                int a = (int) (40 + (w2 + 1) * 25);
                int y2 = Math.max(0, hy - 10);
                int y1 = Math.max(0, y2 - hh);
                if (y2 > y1) ctx.fillGradient(x, y1, x + 6, y2, rgb, (a << 24) | rgb);
            }
        }

        double[] out = new double[3];
        for (int i = 0; i < STARS.length; i++) {
            double[] d = STARS[i];
            if (!Proj.projectDir(d[0], d[1], d[2], out)) continue;
            if (out[1] < 0 || out[1] > hy - 2 || out[0] < 0 || out[0] > sw) continue;
            int a = (int) ((90 + 70 * Math.sin(t * 2 + i)) * stars);
            if (a <= 4) continue;
            int s = (i % 11 == 0) ? 2 : 1;
            ctx.fill((int) out[0], (int) out[1], (int) out[0] + s, (int) out[1] + s, (a << 24) | 0xFFFFFF);
        }
    }
}
