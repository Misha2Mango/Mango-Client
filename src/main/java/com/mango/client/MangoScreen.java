package com.mango.client;

import com.mango.client.module.Module;
import com.mango.client.module.Settings;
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
 * The Mango Client menu. Tabs, cards with animated switches, style chips, a keybind editor and
 * number settings. Everything is drawn and click-tested here, so it doesn't depend on Minecraft's
 * button classes.
 */
public class MangoScreen extends Screen {
    private static final String[] TABS = {"Movement", "Render", "Binds", "Settings", "Packs"};
    private static final int T_MOVE = 0, T_RENDER = 1, T_BINDS = 2, T_SETTINGS = 3, T_PACKS = 4;
    private static final Set<String> MOVEMENT =
            Set.of("Fly", "Speed", "Sprint", "NoFall", "BoatFly", "BoatNoClip", "Freecam");
    private static final Map<String, Float> ANIM = new HashMap<>();
    private static int lastTab = 0;

    private static final int TAB = 0, CARD = 1, CHIP = 2, BIND = 3, ROW = 4, STEP = 5;

    private static final class Slot {
        int kind, x, y, w, h, index, dir;
        Module m;          // null for the "Menu" row in the Binds tab
        boolean menuRow;
        String text = "";
        boolean contains(int mx, int my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final ModuleManager mgr;
    private final List<Slot> slots = new ArrayList<>();
    private int tab = lastTab;
    private boolean wasShift = true;
    private boolean wasLeft = true;
    private boolean wasRight = true;
    private long lastNs = System.nanoTime();
    private int px, py, pw, ph;

    private Slot listening = null;
    private final boolean[] prevKeys = new boolean[KeyNames.VALID.length];

    private Slot held = null;       // +/- button being held for repeat
    private long repeatAt = 0;
    private boolean settingsDirty = false;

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
            case "BoatNoClip" -> "Ghost boat through blocks";
            case "Freecam" -> "Detach the camera from you";
            case "Freelook" -> "Look around without turning";
            case "Tracers" -> "Lines to mobs and players";
            case "ViewModel" -> "Move and scale hand / item";
            case "Fullbright" -> "See clearly in the dark";
            case "StorageESP" -> "Boxes around storage blocks";
            case "BaseFinder" -> "Find bases, ignore structures";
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
            s.w = textRenderer.getWidth(TABS[i]) + 20; s.h = 18;
            s.x = tx; s.y = py + 40;
            slots.add(s);
            tx += s.w + 5;
        }

        if (tab == T_BINDS) layoutBinds();
        else if (tab == T_SETTINGS) layoutSettings();
        else if (tab <= T_RENDER) layoutCards();
    }

    private void layoutCards() {
        List<Module> mods = new ArrayList<>();
        for (ModuleManager.Bound b : mgr.modules) {
            boolean move = MOVEMENT.contains(b.module().name);
            if ((tab == T_MOVE) == move) mods.add(b.module());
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

    private void layoutBinds() {
        int pad = 12, gap = 6, rh = 17, rg = 2;
        int cw = (pw - pad * 2 - gap) / 2;
        int y0 = py + 68;
        int total = mgr.modules.size() + 1;
        for (int i = 0; i < total; i++) {
            Slot s = new Slot();
            s.kind = BIND;
            s.menuRow = i == 0;
            s.m = i == 0 ? null : mgr.modules.get(i - 1).module();
            s.text = s.menuRow ? "Open Menu" : s.m.name;
            s.x = px + pad + (i % 2) * (cw + gap);
            s.y = y0 + (i / 2) * (rh + rg);
            s.w = cw; s.h = rh;
            slots.add(s);
        }
    }

    private void layoutSettings() {
        int pad = 12, gap = 6, rh = 22, rg = 4;
        int cw = (pw - pad * 2 - gap) / 2;
        int y0 = py + 68;
        for (int i = 0; i < Settings.NAMES.length; i++) {
            int x = px + pad + (i % 2) * (cw + gap);
            int y = y0 + (i / 2) * (rh + rg);

            Slot row = new Slot();
            row.kind = ROW; row.index = i; row.text = Settings.NAMES[i];
            row.x = x; row.y = y; row.w = cw; row.h = rh;
            slots.add(row);

            Slot minus = new Slot();
            minus.kind = STEP; minus.index = i; minus.dir = -1; minus.text = "-";
            minus.x = x + cw - 44; minus.y = y + 3; minus.w = 18; minus.h = rh - 6;
            slots.add(minus);

            Slot plus = new Slot();
            plus.kind = STEP; plus.index = i; plus.dir = 1; plus.text = "+";
            plus.x = x + cw - 24; plus.y = y + 3; plus.w = 18; plus.h = rh - 6;
            slots.add(plus);
        }
    }

    // ------------------------------------------------------------------ frame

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
                case CHIP -> drawChip(ctx, s, mouseX, mouseY);
                case BIND -> drawBind(ctx, s, mouseX, mouseY);
                case ROW -> drawRow(ctx, s, mouseX, mouseY);
                default -> drawStep(ctx, s, mouseX, mouseY);
            }
        }

        long handle = MinecraftClient.getInstance().getWindow().getHandle();

        if (listening != null) pollBindKey(handle);

        boolean left = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (left && !wasLeft) click(mouseX, mouseY, false, handle);
        wasLeft = left;
        boolean right = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        if (right && !wasRight) click(mouseX, mouseY, true, handle);
        wasRight = right;

        // hold +/- to repeat
        if (left && held != null && held.contains(mouseX, mouseY) && System.nanoTime() >= repeatAt) {
            stepSetting(held, shiftDown(handle));
            repeatAt = System.nanoTime() + 90_000_000L;
        }
        if (!left) {
            held = null;
            if (settingsDirty) { Config.save(mgr); settingsDirty = false; }
        }
    }

    private static boolean shiftDown(long handle) {
        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS;
    }

    private void stepSetting(Slot s, boolean big) {
        float d = s.dir * Settings.STEP[s.index] * (big ? 5 : 1);
        Settings.set(s.index, Settings.get(s.index) + d);
        settingsDirty = true;
    }

    private void startListening(Slot s) {
        listening = s;
        long handle = MinecraftClient.getInstance().getWindow().getHandle();
        for (int i = 0; i < prevKeys.length; i++) {
            prevKeys[i] = GLFW.glfwGetKey(handle, KeyNames.VALID[i]) == GLFW.GLFW_PRESS;
        }
    }

    private void pollBindKey(long handle) {
        for (int i = 0; i < KeyNames.VALID.length; i++) {
            int k = KeyNames.VALID[i];
            boolean down = GLFW.glfwGetKey(handle, k) == GLFW.GLFW_PRESS;
            if (down && !prevKeys[i]) { applyKey(listening, k); return; }
            prevKeys[i] = down;
        }
    }

    private void applyKey(Slot s, int k) {
        boolean clear = k == GLFW.GLFW_KEY_BACKSPACE || k == GLFW.GLFW_KEY_DELETE;
        if (s.menuRow) mgr.menuKey = clear ? GLFW.GLFW_KEY_RIGHT_SHIFT : k;
        else s.m.key = clear ? -1 : k;
        listening = null;
        Config.save(mgr);
    }

    private void clearBind(Slot s) {
        if (s.menuRow) mgr.menuKey = GLFW.GLFW_KEY_RIGHT_SHIFT;
        else s.m.key = -1;
        listening = null;
        Config.save(mgr);
    }

    private void click(int mx, int my, boolean rightClick, long handle) {
        Slot hit = null;
        for (Slot s : slots) if (s.contains(mx, my)) { hit = s; break; }

        if (rightClick) {
            if (hit != null && hit.kind == BIND) clearBind(hit);
            else if (hit != null && (hit.kind == ROW || hit.kind == STEP)) {
                Settings.reset(hit.index);
                Config.save(mgr);
            } else listening = null;
            return;
        }
        if (hit == null) { listening = null; return; }

        switch (hit.kind) {
            case TAB -> {
                listening = null;
                tab = hit.index;
                lastTab = hit.index;
                clearAndInit();
            }
            case CARD -> { listening = null; hit.m.toggle(); }
            case CHIP -> { listening = null; hit.m.cycleStyle(); Config.save(mgr); }
            case STEP -> {
                listening = null;
                stepSetting(hit, shiftDown(handle));
                held = hit;
                repeatAt = System.nanoTime() + 400_000_000L;
            }
            case ROW -> listening = null;
            default -> {
                if (listening == hit) listening = null;
                else startListening(hit);
            }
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
        String close = KeyNames.name(mgr.menuKey) + " to close";
        ctx.drawTextWithShadow(tr, close, px + pw - 12 - tr.getWidth(close), py + 14, 0xFF7A7A84);

        ctx.fill(px + 10, py + 62, px + pw - 10, py + 63, 0xFF2A2A30);

        if (tab == T_PACKS) drawPacksTab(ctx, tr);
        if (tab == T_BINDS) {
            String hint = listening != null
                    ? "Press the key you want...  (Backspace = clear, click again = cancel)"
                    : "Click a row, then press a key.  Right-click or Backspace clears it.";
            ctx.drawTextWithShadow(tr, tr.trimToWidth(hint, pw - 24), px + 12, py + ph - 26,
                    listening != null ? 0xFFFFB74D : 0xFF8A8A94);
        }
        if (tab == T_SETTINGS) {
            String hint = "Click - / + (hold to repeat, Shift = x5).  Right-click a row resets it.";
            ctx.drawTextWithShadow(tr, tr.trimToWidth(hint, pw - 24), px + 12, py + ph - 26, 0xFF8A8A94);
        }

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
        if (m.key > 0) {
            String tag = "[" + KeyNames.name(m.key) + "]";
            ctx.drawTextWithShadow(tr, tag, s.x + 9 + tr.getWidth(m.name) + 5, s.y + 6, 0xFF6F6F7A);
        }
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
        String cap = s.m.styleLabel();
        ctx.drawTextWithShadow(tr, cap, s.x + (s.w - tr.getWidth(cap)) / 2, s.y + 5, 0xFF7A7A84);
        String name = s.m.styleName();
        ctx.drawTextWithShadow(tr, name, s.x + (s.w - tr.getWidth(name)) / 2, s.y + 17, 0xFFFFB74D);
    }

    private void drawBind(DrawContext ctx, Slot s, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean hov = s.contains(mx, my);
        boolean lis = listening == s;
        int key = s.menuRow ? mgr.menuKey : s.m.key;

        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, lis ? 0xFFFF9800 : (hov ? 0xFF3A3A44 : 0xFF2A2A30));
        Ui.rr(ctx, s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, hov || lis ? 0xFF24242C : 0xFF1B1B20);
        ctx.drawTextWithShadow(tr, s.text, s.x + 8, s.y + (s.h - 8) / 2, s.menuRow ? 0xFFFFD54F : 0xFFE0E0E0);

        String label;
        int color;
        if (lis) {
            boolean blink = (System.currentTimeMillis() / 400) % 2 == 0;
            label = blink ? "Press a key..." : "Press a key";
            color = 0xFFFFB74D;
        } else if (key < 0) {
            label = "None";
            color = 0xFF6A6A74;
        } else {
            label = KeyNames.name(key);
            color = 0xFFFF9800;
        }
        int cw = Math.max(48, tr.getWidth(label) + 14);
        int cx = s.x + s.w - cw - 3;
        Ui.rr(ctx, cx, s.y + 2, cx + cw, s.y + s.h - 2, lis ? 0xFF3A2A12 : 0xFF121216);
        ctx.drawTextWithShadow(tr, label, cx + (cw - tr.getWidth(label)) / 2, s.y + (s.h - 8) / 2, color);
    }

    private void drawRow(DrawContext ctx, Slot s, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean hov = s.contains(mx, my);
        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, hov ? 0xFF3A3A44 : 0xFF2A2A30);
        Ui.rr(ctx, s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, 0xFF1B1B20);
        ctx.drawTextWithShadow(tr, s.text, s.x + 8, s.y + (s.h - 8) / 2, 0xFFE0E0E0);

        String v = Settings.format(s.index);
        boolean changed = Math.abs(Settings.get(s.index) - Settings.DEF[s.index]) > 0.0001f;
        ctx.drawTextWithShadow(tr, v, s.x + s.w - 50 - tr.getWidth(v), s.y + (s.h - 8) / 2,
                changed ? 0xFFFF9800 : 0xFF8A8A94);
    }

    private void drawStep(DrawContext ctx, Slot s, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean hov = s.contains(mx, my);
        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, hov ? 0xFFFF9800 : 0xFF3A2A12);
        Ui.rr(ctx, s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, hov ? 0xFF3A2A12 : 0xFF121216);
        ctx.drawTextWithShadow(tr, s.text, s.x + (s.w - tr.getWidth(s.text)) / 2, s.y + (s.h - 8) / 2,
                hov ? 0xFFFFD54F : 0xFFFF9800);
    }

    @Override
    public void tick() {
        // close with the menu key again (needs a fresh press; ignored while rebinding)
        long handle = MinecraftClient.getInstance().getWindow().getHandle();
        boolean down = GLFW.glfwGetKey(handle, mgr.menuKey) == GLFW.GLFW_PRESS;
        if (down && !wasShift && listening == null) { close(); return; }
        wasShift = down;
    }

    @Override
    public void removed() {
        Config.save(mgr);
    }
}
