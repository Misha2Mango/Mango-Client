package com.mango.client;

import com.mango.client.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The Mango Client menu (Right Shift). Tabs, cards with animated switches, style chips. */
public class MangoScreen extends Screen {
    private static final String[] TABS = {"Movement", "Render", "Packs"};
    private static final Set<String> MOVEMENT =
            Set.of("Fly", "Speed", "Sprint", "NoFall", "BoatFly", "BoatNoClip", "Freecam");
    private static int lastTab = 0;

    private final ModuleManager mgr;
    private int tab = lastTab;
    private boolean wasDown = true;
    private int px, py, pw, ph;

    public MangoScreen(ModuleManager mgr) {
        super(Text.literal("Mango Client"));
        this.mgr = mgr;
    }

    private static String desc(String name) {
        return switch (name) {
            case "Fly" -> "Fly freely, Space / Shift";
            case "Speed" -> "Move faster on the ground";
            case "Sprint" -> "Always sprint when moving";
            case "NoFall" -> "No fall damage";
            case "BoatFly" -> "Fly boats. Shift up, Ctrl down";
            case "BoatNoClip" -> "Boats pass through blocks";
            case "Freecam" -> "Detach the camera from you";
            case "Fullbright" -> "See clearly in the dark";
            case "StorageESP" -> "Boxes around storage blocks";
            case "BaseFinder" -> "Scan chunks for bases";
            case "Particles" -> "Particles floating around you";
            case "Sky" -> "Coloured sky glow and stars";
            default -> "";
        };
    }

    @Override
    protected void init() {
        pw = Math.min(404, width - 16);
        ph = Math.min(252, height - 16);
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        addDrawable((ctx, mx, my, d) -> drawPanel(ctx));

        int tx = px + 12;
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            int tw = textRenderer.getWidth(TABS[i]) + 22;
            addDrawableChild(new TabButton(tx, py + 40, tw, 18, TABS[i], i == tab, b -> {
                tab = idx;
                lastTab = idx;
                clearAndInit();
            }));
            tx += tw + 6;
        }

        if (tab >= 2) return;

        List<Module> mods = new ArrayList<>();
        for (ModuleManager.Bound b : mgr.modules) {
            boolean move = MOVEMENT.contains(b.module().name);
            if ((tab == 0) == move) mods.add(b.module());
        }

        int pad = 12, gap = 6, ch = 30;
        int cw = (pw - pad * 2 - gap) / 2;
        int y0 = py + 68;
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            int x = px + pad + (i % 2) * (cw + gap);
            int y = y0 + (i / 2) * (ch + gap);
            if (m.hasStyles()) {
                int chipW = 62;
                addDrawableChild(new StyleChip(x + cw - chipW, y, chipW, ch, m));
                addDrawableChild(new ModuleCard(x, y, cw - chipW - 3, ch, m, desc(m.name)));
            } else {
                addDrawableChild(new ModuleCard(x, y, cw, ch, m, desc(m.name)));
            }
        }
    }

    private void drawPanel(DrawContext ctx) {
        TextRenderer tr = textRenderer;
        // glow, border, body
        Ui.rr(ctx, px - 3, py - 3, px + pw + 3, py + ph + 3, 0x30FF9800);
        Ui.rr(ctx, px - 1, py - 1, px + pw + 1, py + ph + 1, 0xFF4A3410);
        Ui.rr(ctx, px, py, px + pw, py + ph, 0xF2101014);
        // header band + orange accent
        ctx.fillGradient(px + 2, py + 2, px + pw - 2, py + 34, 0xFF2A1D0A, 0xFF14110C);
        ctx.fill(px + 2, py + 1, px + pw - 2, py + 3, 0xFFFF9800);

        Hud.drawMangoIcon(ctx, px + 12, py + 8, 2);
        Hud.drawMango(ctx, tr, "Mango Client", px + 36, py + 9);
        ctx.drawTextWithShadow(tr, "single player utility client", px + 36, py + 21, 0xFF8A7A5A);
        String close = "Right Shift to close";
        ctx.drawTextWithShadow(tr, close, px + pw - 12 - tr.getWidth(close), py + 14, 0xFF7A7A84);

        ctx.fill(px + 10, py + 62, px + pw - 10, py + 63, 0xFF2A2A30);

        if (tab >= 2) drawPacksTab(ctx, tr);

        int on = 0;
        for (ModuleManager.Bound b : mgr.modules) if (b.module().isEnabled()) on++;
        ctx.drawTextWithShadow(tr, on + " of " + mgr.modules.size() + " modules enabled",
                px + 12, py + ph - 14, 0xFFFFD54F);
        String ver = "v1.0 - Minecraft 1.21.11";
        ctx.drawTextWithShadow(tr, ver, px + pw - 12 - tr.getWidth(ver), py + ph - 14, 0xFF5A5A64);
    }

    private void drawPacksTab(DrawContext ctx, TextRenderer tr) {
        int x = px + 14, y = py + 70;
        ctx.drawTextWithShadow(tr, "Choose packs in:  Esc > Options > Resource Packs", x, y, 0xFFFFB74D);
        ctx.drawTextWithShadow(tr, "Packs stack - mix a glint, the UI, sounds and the sun.", x, y + 12, 0xFF9A9AA4);
        y += 30;
        List<String> names = PackInstaller.INSTALLED;
        if (names.isEmpty()) {
            ctx.drawTextWithShadow(tr, "No packs found. Copy them into .minecraft/resourcepacks.", x, y, 0xFFFF6B6B);
            return;
        }
        int colW = (pw - 28) / 2;
        for (int i = 0; i < names.size(); i++) {
            String n = names.get(i);
            int cx = x + (i % 2) * colW;
            int cy = y + (i / 2) * 15;
            int c = n.contains("Sounds") ? 0xFF81D4FA : n.contains("Glint") ? 0xFFFFD54F
                    : n.contains("UI") ? 0xFFFF9800 : 0xFFA5D6A7;
            Ui.rr(ctx, cx, cy, cx + colW - 6, cy + 13, 0xFF1B1B20);
            ctx.fill(cx + 1, cy + 2, cx + 3, cy + 11, c);
            ctx.drawTextWithShadow(tr, tr.trimToWidth(n, colW - 20), cx + 8, cy + 3, 0xFFE0E0E0);
        }
    }

    @Override
    public void tick() {
        // close with Right Shift again (needs a fresh press after the menu opened)
        long handle = MinecraftClient.getInstance().getWindow().getHandle();
        boolean down = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        if (down && !wasDown) { close(); return; }
        wasDown = down;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
    }

    // ------------------------------------------------------------------ widgets

    private static final class TabButton extends ButtonWidget {
        private final String label;
        private final boolean active;

        TabButton(int x, int y, int w, int h, String label, boolean active, PressAction onPress) {
            super(x, y, w, h, Text.literal(label), onPress, DEFAULT_NARRATION_SUPPLIER);
            this.label = label;
            this.active = active;
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int bg = active ? 0xFFFF9800 : (isHovered() ? 0xFF2E2E36 : 0xFF1E1E24);
            Ui.rr(ctx, x, y, x + w, y + h, bg);
            int tc = active ? 0xFF1A1206 : (isHovered() ? 0xFFFFFFFF : 0xFF9A9AA4);
            ctx.drawTextWithShadow(tr, label, x + (w - tr.getWidth(label)) / 2, y + (h - 8) / 2, tc);
        }
    }

    private static final class ModuleCard extends ButtonWidget {
        private final Module m;
        private final String desc;
        private float anim;
        private long last = System.nanoTime();

        ModuleCard(int x, int y, int w, int h, Module m, String desc) {
            super(x, y, w, h, Text.literal(m.name), b -> m.toggle(), DEFAULT_NARRATION_SUPPLIER);
            this.m = m;
            this.desc = desc;
            this.anim = m.isEnabled() ? 1f : 0f;
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            long now = System.nanoTime();
            float dt = Math.min((now - last) / 1e9f, 0.1f);
            last = now;
            anim += ((m.isEnabled() ? 1f : 0f) - anim) * Math.min(1f, dt * 14f);

            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean hov = isHovered();
            int border = Ui.lerp(0xFF2A2A30, 0xFFFF9800, anim * 0.9f);
            int fill = hov ? Ui.lerp(0xFF23232B, 0xFF35260F, anim) : Ui.lerp(0xFF1B1B20, 0xFF2B1E0C, anim);
            Ui.rr(ctx, x, y, x + w, y + h, border);
            Ui.rr(ctx, x + 1, y + 1, x + w - 1, y + h - 1, fill);

            ctx.drawTextWithShadow(tr, m.name, x + 9, y + 6, Ui.lerp(0xFFE0E0E0, 0xFFFFD54F, anim));
            ctx.drawTextWithShadow(tr, tr.trimToWidth(desc, w - 50), x + 9, y + 17, 0xFF8A8A94);

            int sx = x + w - 30, sy = y + (h - 12) / 2;
            Ui.rr(ctx, sx, sy, sx + 24, sy + 12, Ui.lerp(0xFF3A3A42, 0xFFFF9800, anim));
            int kx = sx + 2 + (int) (anim * 12);
            Ui.rr(ctx, kx, sy + 2, kx + 8, sy + 10, 0xFFFFFFFF);
        }
    }

    private static final class StyleChip extends ButtonWidget {
        private final Module m;

        StyleChip(int x, int y, int w, int h, Module m) {
            super(x, y, w, h, Text.literal("Style"), b -> m.cycleStyle(), DEFAULT_NARRATION_SUPPLIER);
            this.m = m;
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean hov = isHovered();
            Ui.rr(ctx, x, y, x + w, y + h, hov ? 0xFFFF9800 : 0xFF3A2A12);
            Ui.rr(ctx, x + 1, y + 1, x + w - 1, y + h - 1, hov ? 0xFF3A2A12 : 0xFF1B1B20);
            String cap = "STYLE";
            ctx.drawTextWithShadow(tr, cap, x + (w - tr.getWidth(cap)) / 2, y + 5, 0xFF7A7A84);
            String s = m.styleName();
            ctx.drawTextWithShadow(tr, s, x + (w - tr.getWidth(s)) / 2, y + 17, 0xFFFFB74D);
        }
    }
}
