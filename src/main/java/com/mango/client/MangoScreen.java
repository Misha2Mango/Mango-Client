package com.mango.client;

import com.mango.client.module.Module;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** The Mango Client menu (Right Shift). Click a module to toggle it. */
public class MangoScreen extends Screen {
    private final ModuleManager mgr;
    private int topY;

    public MangoScreen(ModuleManager mgr) {
        super(Text.literal("Mango Client"));
        this.mgr = mgr;
    }

    private static Text label(Module m) {
        return Text.literal(m.name + ": " + (m.isEnabled() ? "ON" : "OFF"))
                .formatted(m.isEnabled() ? Formatting.GOLD : Formatting.GRAY);
    }

    @Override
    protected void init() {
        int cols = 2, bw = 120, bh = 20, gap = 6;
        int rows = (mgr.modules.size() + cols - 1) / cols;
        int totalW = cols * bw + (cols - 1) * gap;
        int totalH = rows * (bh + gap);
        int startX = (width - totalW) / 2;
        int startY = (height - totalH) / 2 + 12;
        topY = startY;

        int i = 0;
        for (ModuleManager.Bound b : mgr.modules) {
            Module m = b.module();
            int col = i % cols, row = i / cols;
            ButtonWidget btn = ButtonWidget.builder(label(m), w -> {
                m.toggle();
                w.setMessage(label(m));
            }).dimensions(startX + col * (bw + gap), startY + row * (bh + gap), bw, bh).build();
            addDrawableChild(btn);
            i++;
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);

        int cx = width / 2;
        int y = topY - 34;
        ctx.fill(cx - 90, y - 5, cx + 90, y + 15, 0xCC1B1204);
        ctx.fill(cx - 90, y + 15, cx + 90, y + 17, 0xFFFF9800);
        int tw = Hud.textWidth(textRenderer, "Mango Client");
        Hud.drawMango(ctx, textRenderer, "Mango Client", cx - tw / 2, y + 1);

        String hint = "Right Shift opens this menu  -  ESC closes it";
        ctx.drawTextWithShadow(textRenderer, hint,
                cx - textRenderer.getWidth(hint) / 2, height - 20, 0xFFFFD54F);
    }
}
