package com.mango.client;

import com.mango.client.module.BaseFinder;
import com.mango.client.module.Freecam;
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

    private static void drawMangoIcon(DrawContext ctx, int x, int y, int scale) {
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

        // smooth freecam movement runs once per rendered frame
        if (Freecam.INSTANCE != null && Freecam.INSTANCE.isEnabled()) Freecam.INSTANCE.frame();

        if (mc.options.hudHidden) return;
        TextRenderer tr = mc.textRenderer;
        int w = mc.getWindow().getScaledWidth();
        int h = mc.getWindow().getScaledHeight();

        StorageEsp.render(ctx);
        BaseFinder.render(ctx);

        // Watermark with mango icon
        drawMangoIcon(ctx, 4, 3, 2);
        drawMango(ctx, tr, "Mango Client", 26, 7);

        if (BaseFinder.INSTANCE != null && BaseFinder.INSTANCE.isEnabled()) {
            ctx.drawTextWithShadow(tr, BaseFinder.INSTANCE.status(), 4, 24, 0xFFFF6B6B);
        }

        // Active modules, right aligned
        long t = System.currentTimeMillis();
        List<ModuleManager.Bound> on = mgr.modules.stream()
                .filter(b -> b.module().isEnabled())
                .sorted(Comparator.comparingInt((ModuleManager.Bound b) -> -tr.getWidth(b.module().name)))
                .toList();
        int y = 4, i = 0;
        for (ModuleManager.Bound b : on) {
            String n = b.module().name;
            int tw = tr.getWidth(n);
            int col = mango(t / 400.0 + i * 0.6);
            ctx.fill(w - tw - 8, y - 1, w - 2, y + 10, 0x90000000);
            ctx.fill(w - 2, y - 1, w, y + 10, col);
            ctx.drawTextWithShadow(tr, n, w - tw - 5, y, col);
            y += 11; i++;
        }

        var p = mc.player;
        String info = String.format("FPS %d   XYZ %.1f %.1f %.1f", mc.getCurrentFps(), p.getX(), p.getY(), p.getZ());
        ctx.drawTextWithShadow(tr, info, 4, h - 12, 0xFFFFE082);
    }
}
