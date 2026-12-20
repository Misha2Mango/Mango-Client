package com.mango.client;

import com.mango.client.module.BaseFinder;
import com.mango.client.module.BoatNoClip;
import com.mango.client.module.BoatSync;
import com.mango.client.module.Toasts;
import com.mango.client.module.Particles;
import com.mango.client.module.Sky;
import com.mango.client.module.Tracers;
import com.mango.client.module.StorageEsp;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.Comparator;
import java.util.List;

public class Hud {
    private static final String[] MANGO = {
            "......ggg",
            "....oogg.",
            "..ooyooo.",
            ".oyyoooro",
            ".oyooorro",
            ".ooooorro",
            ".ooooooo.",
            "..ooooo..",
            "...ooo..."
    };

    /** Smooth orange-to-yellow mango gradient. */
    public static int mango(double phase) {
        double t = (Math.sin(phase) + 1.0) / 2.0;
        int g = (int) (110 + t * 110);
        int b = (int) (20 + t * 50);
        return 0xFF000000 | (255 << 16) | (g << 8) | b;
    }

    public static int textWidth(TextRenderer tr, String s) { return tr.getWidth(s); }

    public static void drawMango(DrawContext ctx, TextRenderer tr, String text, int x, int y) {
        double t = System.currentTimeMillis() / 400.0;
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            ctx.drawTextWithShadow(tr, ch, x, y, mango(t + i * 0.45));
            x += tr.getWidth(ch);
        }
    }

    public static void drawMangoIcon(DrawContext ctx, int x, int y, int scale) {
        for (int row = 0; row < MANGO.length; row++) {
            for (int col = 0; col < MANGO[row].length(); col++) {
                int c;
                switch (MANGO[row].charAt(col)) {
                    case 'o' -> c = 0xFFFF9800;
                    case 'y' -> c = 0xFFFFD54F;
                    case 'r' -> c = 0xFFF4511E;
                    case 'g' -> c = 0xFF558B2F;
                    default -> { continue; }
                }
                ctx.fill(x + col * scale, y + row * scale, x + (col + 1) * scale, y + (row + 1) * scale, c);
            }
        }
    }

    public static void render(DrawContext ctx, ModuleManager mgr) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;

        if (mc.options.hudHidden) return;
        TextRenderer tr = mc.textRenderer;
        int w = mc.getWindow().getScaledWidth();
        int h = mc.getWindow().getScaledHeight();

        // world effects first, then ESP, then the interface on top
        Sky.render(ctx);
        Particles.render(ctx);
        Tracers.render(ctx);
        StorageEsp.render(ctx);
        BaseFinder.render(ctx);

        // ---- watermark pill
        String title = "Mango Client";
        int tw = tr.getWidth(title);
        int x1 = 4, y1 = 4, x2 = x1 + 34 + tw + 8, y2 = y1 + 22;
        Ui.rr(ctx, x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0x55FF9800);
        Ui.rr(ctx, x1, y1, x2, y2, 0xD00E0E12);
        drawMangoIcon(ctx, x1 + 6, y1 + 2, 2);
        drawMango(ctx, tr, title, x1 + 30, y1 + 7);

        if (BaseFinder.INSTANCE != null && BaseFinder.INSTANCE.isEnabled()) {
            String s = BaseFinder.INSTANCE.status();
            int sw2 = tr.getWidth(s);
            Ui.rr(ctx, 4, 30, 4 + sw2 + 10, 43, 0xB00E0E12);
            ctx.drawTextWithShadow(tr, s, 9, 33, 0xFFFF6B6B);
        }

        // ---- active modules, right aligned
        long t = System.currentTimeMillis();
        List<ModuleManager.Bound> on = mgr.modules.stream()
                .filter(b -> b.module().isEnabled())
                .sorted(Comparator.comparingInt((ModuleManager.Bound b) -> -tr.getWidth(b.module().displayName())))
                .toList();
        int y = 4, i = 0;
        for (ModuleManager.Bound b : on) {
            String n = b.module().displayName();
            int nw = tr.getWidth(n);
            int col = mango(t / 400.0 + i * 0.6);
            Ui.rr(ctx, w - nw - 14, y, w - 4, y + 13, 0xB00E0E12);
            ctx.fill(w - 6, y + 2, w - 4, y + 11, col);
            ctx.drawTextWithShadow(tr, n, w - nw - 10, y + 3, col);
            y += 15; i++;
        }

        // ---- info pill (bottom left)
        if (BoatSync.riding()) {
            if (BoatSync.integrated()) {
                ctx.drawTextWithShadow(tr, "boat sync: single-player server", 8, h - 56, 0xFF9A9AA4);
                ctx.drawTextWithShadow(tr, BoatSync.debug, 8, h - 44, 0xFF7C7C86);
                String hooks = "boat hooks: server " + BoatSync.recvHits + " | send " + BoatSync.sendHits
                        + " | fixes " + BoatSync.corrections;
                ctx.drawTextWithShadow(tr, hooks, 8, h - 32, 0xFF7C7C86);
            } else {
                ctx.drawTextWithShadow(tr, "boat sync: multiplayer server (normal packets, the server decides)",
                        8, h - 44, 0xFF9A9AA4);
                if (BoatNoClip.INSTANCE != null && BoatNoClip.INSTANCE.isEnabled()) {
                    ctx.drawTextWithShadow(tr, "BoatNoClip can't enter blocks here: the server refuses it (needs a single-player world)",
                            8, h - 32, 0xFFFFB74D);
                }
            }
        }

        // ---- toasts ("Fly enabled")
        long nowMs = System.currentTimeMillis();
        int ty = 8;
        for (Toasts.Toast toast : Toasts.active(nowMs)) {
            long age = nowMs - toast.born;
            int a = age < 1400 ? 255 : (int) (255 * (1.0 - (age - 1400) / 600.0));
            if (a <= 8) continue;
            String txt = toast.name + (toast.on ? " enabled" : " disabled");
            int tw2 = tr.getWidth(txt);
            int bx = (w - tw2) / 2;
            Ui.rr(ctx, bx - 8, ty - 3, bx + tw2 + 8, ty + 12, ((int) (a * 0.75) << 24) | 0x0E0E12);
            ctx.fill(bx - 6, ty, bx - 4, ty + 9, (a << 24) | (toast.on ? 0x81C784 : 0xE57373));
            ctx.drawTextWithShadow(tr, txt, bx, ty + 1, (a << 24) | 0xF5F5F5);
            ty += 17;
        }

        var p = mc.player;
        String info = String.format("FPS %d   XYZ %.0f %.0f %.0f", mc.getCurrentFps(), p.getX(), p.getY(), p.getZ());
        int iw = tr.getWidth(info);
        Ui.rr(ctx, 4, h - 19, 4 + iw + 12, h - 5, 0xB00E0E12);
        ctx.drawTextWithShadow(tr, info, 10, h - 15, 0xFFFFE082);
    }
}
