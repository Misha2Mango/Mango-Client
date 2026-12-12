package com.mango.client;

import net.minecraft.client.gui.DrawContext;

/** Small drawing helpers for the sleek look: rounded boxes and colour blending. */
public final class Ui {
    private Ui() {}

    /** Rounded rectangle (non-overlapping fills, so translucent colours stay even). */
    public static void rr(DrawContext ctx, int x1, int y1, int x2, int y2, int c) {
        if (x2 - x1 < 6 || y2 - y1 < 6) { ctx.fill(x1, y1, x2, y2, c); return; }
        ctx.fill(x1 + 2, y1, x2 - 2, y2, c);
        ctx.fill(x1 + 1, y1 + 1, x1 + 2, y2 - 1, c);
        ctx.fill(x2 - 2, y1 + 1, x2 - 1, y2 - 1, c);
        ctx.fill(x1, y1 + 2, x1 + 1, y2 - 2, c);
        ctx.fill(x2 - 1, y1 + 2, x2, y2 - 2, c);
    }

    /** Rounded box with a 1px border. */
    public static void panel(DrawContext ctx, int x1, int y1, int x2, int y2, int fill, int border) {
        rr(ctx, x1, y1, x2, y2, border);
        rr(ctx, x1 + 1, y1 + 1, x2 - 1, y2 - 1, fill);
    }

    public static int lerp(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 255, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = (b >>> 24) & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }
}
