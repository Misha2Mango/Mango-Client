package com.mango.client;

import com.mango.client.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Mango Client menu (Right Shift). Tabs, cards with animated switches, style chips.
 * Everything is drawn and click-tested here, so it doesn't depend on Minecraft's button classes.
 */
public class MangoScreen extends Screen {
    private static final String[] TABS = {"Movement", "Render", "Packs"};
    private static final Set<String> MOVEMENT =
            Set.of("Fly", "Speed", "Sprint", "NoFall", "BoatFly", "BoatNoClip", "Freecam");
    private static final Map<String, Float> ANIM = new HashMap<>();
    private static int lastTab = 0;

    private static final int TAB = 0, CARD = 1, CHIP = 2;

    private static final class Slot {
        int kind, x, y, w, h, index;
        Module m;
        String text = "";
        boolean contains(int mx, int my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final ModuleManager mgr;
    private final List<Slot> slots = new ArrayList<>();
    private int tab = lastTab;
    private boolean wasShift = true;
    private boolean wasLeft = true;
    private long lastNs = System.nanoTime();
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
        slots.clear();
        pw = Math.min(404, width - 16);
        ph = Math.min(252, height - 16);
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        int tx = px + 12;
        for (int i = 0; i < TABS.length; i++) {
            Slot s = new Slot();
            s.kind = TAB; s.index = i; s.text = TABS[i];
            s.w = textRenderer.getWidth(TABS[i]) + 22; s.h = 18;
            s.x = tx; s.y = py + 40;
            slots.add(s);
            tx += s.w + 6;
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
            int chipW = m.hasStyles() ? 62 : 0;

            Slot card = new Slot();
            card.kind = CARD; card.m = m; card.text = desc(m.name);
            card.x = x; card.y = y; card.h = ch;
            card.w = m.hasStyles() ? cw - chipW - 3 : cw;
            slots.add(card);

            if (m.hasStyles()) {
                Slot chip = new Slot();
                chip.kind = CHIP; chip.m = m;
                chip.x = x + cw - chipW; chip.y = y; chip.w = chipW; chip.h = ch;
                slots.add(chip);
            }
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);

        long now = System.nanoTime();
        float dt = Math.min((now - lastNs) / 1e9f, 0.1f);
        lastNs = now;

        drawPanel(ctx);
        for (Slot s : slots) {
            switch (s.kind) {
                case TAB -> drawTab(ctx, s, mouseX, mouseY);
                case CARD -> drawCard(ctx, s, mouseX, mouseY, dt);
                default -> drawChip(ctx, s, mouseX, mouseY);
            }
        }

        // click handling (left mouse button, edge-triggered)
        long handle = MinecraftClient.getInstance().getWindow().getHandle();
        boolean left = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (left && !wasLeft) click(mouseX, mouseY);
        wasLeft = left;
    }

    private void click(int mx, int my) {
        for (Slot s : slots) {
            if (!s.contains(mx, my)) continue;
            switch (s.kind) {
                case TAB -> {
                    tab = s.index;
                    lastTab = s.index;
                    clearAndInit();
                }
                case CARD -> s.m.toggle();
                default -> s.m.cycleStyle();
            }
            return;
        }
    }

    // ------------------------------------------------------------------ drawing

    private void drawPanel(DrawContext ctx) {
        TextRenderer tr = textRenderer;
        Ui.rr(ctx, px - 3, py - 3, px + pw + 3, py + ph + 3, 0x30FF9800);
        Ui.rr(ctx, px - 1, py - 1, px + pw + 1, py + ph + 1, 0xFF4A3410);
        Ui.rr(ctx, px, py, px + pw, py + ph, 0xF2101014);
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

    private void drawTab(DrawContext ctx, Slot s, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean active = s.index == tab;
        boolean hov = s.contains(mx, my);
        int bg = active ? 0xFFFF9800 : (hov ? 0xFF2E2E36 : 0xFF1E1E24);
        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, bg);
        int tc = active ? 0xFF1A1206 : (hov ? 0xFFFFFFFF : 0xFF9A9AA4);
        ctx.drawTextWithShadow(tr, s.text, s.x + (s.w - tr.getWidth(s.text)) / 2, s.y + (s.h - 8) / 2, tc);
    }

    private void drawCard(DrawContext ctx, Slot s, int mx, int my, float dt) {
        TextRenderer tr = textRenderer;
        Module m = s.m;
        float target = m.isEnabled() ? 1f : 0f;
        float anim = ANIM.getOrDefault(m.name, target);
        anim += (target - anim) * Math.min(1f, dt * 14f);
        ANIM.put(m.name, anim);

        boolean hov = s.contains(mx, my);
        int border = Ui.lerp(0xFF2A2A30, 0xFFFF9800, anim * 0.9f);
        int fill = hov ? Ui.lerp(0xFF23232B, 0xFF35260F, anim) : Ui.lerp(0xFF1B1B20, 0xFF2B1E0C, anim);
        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, border);
        Ui.rr(ctx, s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, fill);

        ctx.drawTextWithShadow(tr, m.name, s.x + 9, s.y + 6, Ui.lerp(0xFFE0E0E0, 0xFFFFD54F, anim));
        ctx.drawTextWithShadow(tr, tr.trimToWidth(s.text, s.w - 50), s.x + 9, s.y + 17, 0xFF8A8A94);

        int sx = s.x + s.w - 30, sy = s.y + (s.h - 12) / 2;
        Ui.rr(ctx, sx, sy, sx + 24, sy + 12, Ui.lerp(0xFF3A3A42, 0xFFFF9800, anim));
        int kx = sx + 2 + (int) (anim * 12);
        Ui.rr(ctx, kx, sy + 2, kx + 8, sy + 10, 0xFFFFFFFF);
    }

    private void drawChip(DrawContext ctx, Slot s, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean hov = s.contains(mx, my);
        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, hov ? 0xFFFF9800 : 0xFF3A2A12);
        Ui.rr(ctx, s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, hov ? 0xFF3A2A12 : 0xFF1B1B20);
        String cap = "STYLE";
        ctx.drawTextWithShadow(tr, cap, s.x + (s.w - tr.getWidth(cap)) / 2, s.y + 5, 0xFF7A7A84);
        String name = s.m.styleName();
        ctx.drawTextWithShadow(tr, name, s.x + (s.w - tr.getWidth(name)) / 2, s.y + 17, 0xFFFFB74D);
    }

    @Override
    public void tick() {
        // close with Right Shift again (needs a fresh press after the menu opened)
        long handle = MinecraftClient.getInstance().getWindow().getHandle();
        boolean down = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        if (down && !wasShift) { close(); return; }
        wasShift = down;
    }
}
