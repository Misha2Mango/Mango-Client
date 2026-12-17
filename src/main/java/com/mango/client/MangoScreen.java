package com.mango.client;

import com.mango.client.module.Module;
import com.mango.client.module.Settings;
import com.mango.client.module.Sfx;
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
 * The Mango Client menu.
 *  - Tabs: Movement, Combat, Render, Binds.
 *  - Left-click a module card = switch it on/off (with a little sound).
 *  - Right-click a module card = open its options page (style choices, number settings, keybind).
 * Everything is drawn and click-tested here, so it doesn't depend on Minecraft's button classes.
 */
public class MangoScreen extends Screen {
    private static final String[] TABS = {"Movement", "Combat", "Render", "Binds"};
    private static final int T_MOVE = 0, T_COMBAT = 1, T_RENDER = 2, T_BINDS = 3;
    private static final int[] ACCENT = {0xFFFF9800, 0xFFFF5252, 0xFF64B5F6, 0xFF81C784};
    private static final Set<String> MOVEMENT =
            Set.of("Fly", "Speed", "Sprint", "NoFall", "BoatFly", "BoatNoClip", "Freecam");
    private static final Set<String> COMBAT = Set.of("AutoTotem", "CrystalMacro", "FastPlace");

    private static final Map<String, Float> ANIM = new HashMap<>();
    private static final Map<String, Float> HOVER = new HashMap<>();
    private static final Map<String, Float> FLASH = new HashMap<>();
    private static int lastTab = 0;

    private static final int TAB = 0, CARD = 1, BIND = 2, BACK = 3, PILL = 4, ROW = 5, STEP = 6, SWITCH = 7;

    private static final class Slot {
        int kind, x, y, w, h, index, dir;
        Module m;          // null for the "Open Menu" row in the Binds tab
        boolean menuRow;
        String text = "";
        boolean contains(int mx, int my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final ModuleManager mgr;
    private final List<Slot> slots = new ArrayList<>();
    private int tab = lastTab;
    private Module openModule = null;     // non-null = showing that module's options page
    private boolean wasShift = true;
    private boolean wasLeft = true;
    private boolean wasRight = true;
    private long lastNs = System.nanoTime();
    private final long openedNs = System.nanoTime();
    private int px, py, pw, ph;
    private int styleLabelX, styleLabelY;

    private Slot listening = null;
    private final boolean[] prevKeys = new boolean[KeyNames.VALID.length];

    private Slot held = null;             // +/- button being held for repeat
    private long repeatAt = 0;
    private boolean dirty = false;

    public MangoScreen(ModuleManager mgr) {
        super(Text.literal("Mango Client"));
        this.mgr = mgr;
        Sfx.open();
    }

    // ------------------------------------------------------------------ data

    private static int catOf(Module m) {
        if (MOVEMENT.contains(m.name)) return T_MOVE;
        if (COMBAT.contains(m.name)) return T_COMBAT;
        return T_RENDER;
    }

    private static String desc(String name) {
        return switch (name) {
            case "Fly" -> "Fly freely, Space / Shift";
            case "Speed" -> "Move faster on the ground";
            case "Sprint" -> "Always sprint when moving";
            case "NoFall" -> "No fall damage";
            case "BoatFly" -> "Fly boats. Shift up, Ctrl down";
            case "BoatNoClip" -> "Ghost boat through blocks";
            case "Freecam" -> "Spectator-style free camera";
            case "Freelook" -> "Look around without turning";
            case "Tracers" -> "Lines to mobs and players";
            case "ViewModel" -> "Move and scale hand / item";
            case "AutoTotem" -> "Totem into your offhand, fast";
            case "CrystalMacro" -> "Place and break crystals fast";
            case "FastPlace" -> "Place blocks every tick";
            case "Fullbright" -> "See clearly in the dark";
            case "StorageESP" -> "Boxes around storage blocks";
            case "BaseFinder" -> "Find bases, ignore structures";
            case "Particles" -> "Particles floating around you";
            case "Sky" -> "Coloured sky glow and stars";
            default -> "";
        };
    }

    private static int[] settingsFor(String name) {
        return switch (name) {
            case "Freecam" -> new int[]{Settings.FREECAM_SPEED};
            case "Freelook" -> new int[]{Settings.FREELOOK_DIST};
            case "Tracers" -> new int[]{Settings.TRACER_WIDTH};
            case "ViewModel" -> new int[]{Settings.VM_X, Settings.VM_Y, Settings.VM_Z, Settings.VM_SCALE,
                    Settings.VM_ROT_X, Settings.VM_ROT_Y, Settings.VM_ROT_Z};
            case "BoatFly", "BoatNoClip" -> new int[]{Settings.CHUNK_SAFE};
            case "Fly" -> new int[]{Settings.FLY_SPEED};
            case "Speed" -> new int[]{Settings.GROUND_SPEED};
            case "FastPlace" -> new int[]{Settings.PLACE_DELAY};
            case "CrystalMacro" -> new int[]{Settings.CRYSTAL_DELAY};
            default -> new int[0];
        };
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        slots.clear();
        pw = Math.min(404, width - 16);
        ph = Math.min(252, height - 16);
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        if (openModule != null) { layoutOptions(openModule); return; }

        int tx = px + 12;
        for (int i = 0; i < TABS.length; i++) {
            Slot s = new Slot();
            s.kind = TAB; s.index = i; s.text = TABS[i];
            s.w = textRenderer.getWidth(TABS[i]) + 22; s.h = 18;
            s.x = tx; s.y = py + 40;
            slots.add(s);
            tx += s.w + 5;
        }

        if (tab == T_BINDS) layoutBinds();
        else layoutCards();
    }

    private void layoutCards() {
        List<Module> mods = new ArrayList<>();
        for (ModuleManager.Bound b : mgr.modules) {
            if (catOf(b.module()) == tab) mods.add(b.module());
        }
        int pad = 12, gap = 6, ch = 30;
        int cw = (pw - pad * 2 - gap) / 2;
        int y0 = py + 68;
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            Slot card = new Slot();
            card.kind = CARD; card.m = m; card.text = desc(m.name);
            card.x = px + pad + (i % 2) * (cw + gap);
            card.y = y0 + (i / 2) * (ch + gap);
            card.w = cw; card.h = ch;
            slots.add(card);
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

    /** The per-module options page. */
    private void layoutOptions(Module m) {
        int pad = 12, gap = 6;
        int inner = pw - pad * 2;

        Slot back = new Slot();
        back.kind = BACK; back.text = "< Back";
        back.x = px + pad; back.y = py + 38; back.w = 56; back.h = 18;
        slots.add(back);

        Slot sw = new Slot();
        sw.kind = SWITCH; sw.m = m;
        sw.x = px + pw - pad - 44; sw.y = py + 38; sw.w = 44; sw.h = 18;
        slots.add(sw);

        int y = py + 68;

        // style choices (pills)
        if (m.hasStyles()) {
            styleLabelX = px + pad;
            styleLabelY = y + 5;
            int x = px + pad + textRenderer.getWidth(m.styleLabel()) + 12;
            String[] names = m.styles();
            for (int i = 0; i < names.length; i++) {
                int w = textRenderer.getWidth(names[i]) + 16;
                if (x + w > px + pw - pad) { x = px + pad; y += 22; }
                Slot pill = new Slot();
                pill.kind = PILL; pill.m = m; pill.index = i; pill.text = names[i];
                pill.x = x; pill.y = y; pill.w = w; pill.h = 18;
                slots.add(pill);
                x += w + 5;
            }
            y += 26;
        } else {
            styleLabelX = -1;
        }

        // number settings: two columns of rows
        int[] ids = settingsFor(m.name);
        int cw = (inner - gap) / 2;
        for (int i = 0; i < ids.length; i++) {
            int x = px + pad + (i % 2) * (cw + gap);
            int ry = y + (i / 2) * 25;

            Slot row = new Slot();
            row.kind = ROW; row.index = ids[i]; row.text = Settings.NAMES[ids[i]];
            row.x = x; row.y = ry; row.w = cw; row.h = 22;
            slots.add(row);

            Slot minus = new Slot();
            minus.kind = STEP; minus.index = ids[i]; minus.dir = -1; minus.text = "-";
            minus.x = x + cw - 44; minus.y = ry + 3; minus.w = 18; minus.h = 16;
            slots.add(minus);

            Slot plus = new Slot();
            plus.kind = STEP; plus.index = ids[i]; plus.dir = 1; plus.text = "+";
            plus.x = x + cw - 24; plus.y = ry + 3; plus.w = 18; plus.h = 16;
            slots.add(plus);
        }
        y += ((ids.length + 1) / 2) * 25 + (ids.length > 0 ? 4 : 0);

        // keybind for this module
        Slot bind = new Slot();
        bind.kind = BIND; bind.m = m; bind.text = "Keybind";
        bind.x = px + pad; bind.y = y; bind.w = inner; bind.h = 20;
        slots.add(bind);
    }

    // ------------------------------------------------------------------ frame

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        Sfx.update();

        long now = System.nanoTime();
        float dt = Math.min((now - lastNs) / 1e9f, 0.1f);
        lastNs = now;

        drawPanel(ctx);
        for (Slot s : slots) {
            switch (s.kind) {
                case TAB -> drawTab(ctx, s, mouseX, mouseY);
                case CARD -> drawCard(ctx, s, mouseX, mouseY, dt);
                case BIND -> drawBind(ctx, s, mouseX, mouseY);
                case BACK -> drawBack(ctx, s, mouseX, mouseY);
                case PILL -> drawPill(ctx, s, mouseX, mouseY);
                case ROW -> drawRow(ctx, s, mouseX, mouseY);
                case STEP -> drawStep(ctx, s, mouseX, mouseY);
                default -> drawSwitchSlot(ctx, s, mouseX, mouseY, dt);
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
            if (dirty) { Config.save(mgr); dirty = false; }
        }

        // fade-in: a dark veil over the panel that clears in the first moments
        float t = Math.min(1f, (System.nanoTime() - openedNs) / 200e6f);
        int a = (int) ((1f - t) * (1f - t) * 170);
        if (a > 0) ctx.fill(px - 4, py - 4, px + pw + 4, py + ph + 4, a << 24);
    }

    private static boolean shiftDown(long handle) {
        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS;
    }

    private void stepSetting(Slot s, boolean big) {
        float d = s.dir * Settings.STEP[s.index] * (big ? 5 : 1);
        Settings.set(s.index, Settings.get(s.index) + d);
        dirty = true;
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
        Sfx.click();
        Config.save(mgr);
    }

    private void clearBind(Slot s) {
        if (s.menuRow) mgr.menuKey = GLFW.GLFW_KEY_RIGHT_SHIFT;
        else s.m.key = -1;
        listening = null;
        Config.save(mgr);
    }

    private void closeOptions() {
        openModule = null;
        listening = null;
        Sfx.click();
        clearAndInit();
    }

    private void click(int mx, int my, boolean rightClick, long handle) {
        // topmost slot = the one added last (so +/- buttons win over the row behind them)
        Slot hit = null;
        for (int i = slots.size() - 1; i >= 0; i--) {
            if (slots.get(i).contains(mx, my)) { hit = slots.get(i); break; }
        }

        if (rightClick) {
            if (hit != null && hit.kind == CARD) {
                openModule = hit.m;
                listening = null;
                Sfx.click();
                clearAndInit();
            } else if (hit != null && hit.kind == BIND) {
                clearBind(hit);
            } else if (hit != null && (hit.kind == ROW || hit.kind == STEP)) {
                Settings.reset(hit.index);
                Config.save(mgr);
            } else if (openModule != null) {
                closeOptions();      // right-click empty space = go back
            } else {
                listening = null;
            }
            return;
        }
        if (hit == null) { listening = null; return; }

        switch (hit.kind) {
            case TAB -> {
                listening = null;
                tab = hit.index;
                lastTab = hit.index;
                Sfx.click();
                clearAndInit();
            }
            case CARD -> {
                listening = null;
                hit.m.toggle();                       // plays the on/off sound
                FLASH.put(hit.m.name, 1f);
            }
            case SWITCH -> {
                listening = null;
                hit.m.toggle();
                FLASH.put(hit.m.name, 1f);
            }
            case BACK -> closeOptions();
            case PILL -> {
                listening = null;
                hit.m.setStyle(hit.index);
                Sfx.click();
                Config.save(mgr);
            }
            case STEP -> {
                listening = null;
                stepSetting(hit, shiftDown(handle));
                Sfx.click();
                held = hit;
                repeatAt = System.nanoTime() + 400_000_000L;
            }
            case ROW -> listening = null;
            default -> {
                if (listening == hit) listening = null;
                else startListening(hit);
                Sfx.click();
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    private int accent() {
        return openModule != null ? ACCENT[catOf(openModule)] : ACCENT[tab];
    }

    private void drawPanel(DrawContext ctx) {
        TextRenderer tr = textRenderer;
        int acc = accent();
        Ui.rr(ctx, px - 3, py - 3, px + pw + 3, py + ph + 3, (acc & 0x00FFFFFF) | 0x30000000);
        Ui.rr(ctx, px - 1, py - 1, px + pw + 1, py + ph + 1, Ui.lerp(0xFF1A1A20, acc, 0.45f));
        Ui.rr(ctx, px, py, px + pw, py + ph, 0xF2101014);
        ctx.fillGradient(px + 2, py + 2, px + pw - 2, py + 34, Ui.lerp(0xFF101014, acc, 0.22f), 0xFF121216);
        ctx.fill(px + 2, py + 1, px + pw - 2, py + 3, acc);

        Hud.drawMangoIcon(ctx, px + 12, py + 8, 2);
        Hud.drawMango(ctx, tr, "Mango Client", px + 36, py + 9);
        ctx.drawTextWithShadow(tr, "single player utility client", px + 36, py + 21, 0xFF8A7A5A);
        String close = KeyNames.name(mgr.menuKey) + " to close";
        ctx.drawTextWithShadow(tr, close, px + pw - 12 - tr.getWidth(close), py + 14, 0xFF7A7A84);

        ctx.fill(px + 10, py + 62, px + pw - 10, py + 63, 0xFF2A2A30);

        if (openModule != null) {
            drawOptionsText(ctx, tr);
        } else if (tab == T_BINDS) {
            String hint = listening != null
                    ? "Press the key you want...  (Backspace = clear, click again = cancel)"
                    : "Click a row, then press a key.  Right-click or Backspace clears it.";
            ctx.drawTextWithShadow(tr, tr.trimToWidth(hint, pw - 24), px + 12, py + ph - 26,
                    listening != null ? 0xFFFFB74D : 0xFF8A8A94);
        } else {
            ctx.drawTextWithShadow(tr, "Click = switch on/off     Right-click = options (styles, numbers, keybind)",
                    px + 12, py + ph - 26, 0xFF8A8A94);
        }

        int on = 0;
        for (ModuleManager.Bound b : mgr.modules) if (b.module().isEnabled()) on++;
        ctx.drawTextWithShadow(tr, on + " of " + mgr.modules.size() + " modules enabled",
                px + 12, py + ph - 14, 0xFFFFD54F);
        String ver = "v1.0 - Minecraft 1.21.11";
        ctx.drawTextWithShadow(tr, ver, px + pw - 12 - tr.getWidth(ver), py + ph - 14, 0xFF5A5A64);
    }

    private void drawOptionsText(DrawContext ctx, TextRenderer tr) {
        Module m = openModule;
        Hud.drawMango(ctx, tr, m.name, px + 78, py + 43);
        ctx.drawTextWithShadow(tr, desc(m.name), px + 78 + tr.getWidth(m.name) + 10, py + 43, 0xFF8A8A94);
        if (m.hasStyles() && styleLabelX >= 0) {
            ctx.drawTextWithShadow(tr, m.styleLabel(), styleLabelX, styleLabelY, 0xFF7A7A84);
        }
        if (!m.hasStyles() && settingsFor(m.name).length == 0) {
            ctx.drawTextWithShadow(tr, "This module has no extra options - you can still set a keybind below.",
                    px + 12, py + 70, 0xFF8A8A94);
        }
    }

    private void drawTab(DrawContext ctx, Slot s, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean active = s.index == tab;
        boolean hov = s.contains(mx, my);
        int bg = active ? ACCENT[s.index] : (hov ? 0xFF2E2E36 : 0xFF1E1E24);
        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, bg);
        int tc = active ? 0xFF14100A : (hov ? 0xFFFFFFFF : 0xFF9A9AA4);
        ctx.drawTextWithShadow(tr, s.text, s.x + (s.w - tr.getWidth(s.text)) / 2, s.y + (s.h - 8) / 2, tc);
    }

    private static float approach(Map<String, Float> map, String key, float target, float speed, float dt) {
        float v = map.getOrDefault(key, target);
        v += (target - v) * Math.min(1f, dt * speed);
        map.put(key, v);
        return v;
    }

    private void drawCard(DrawContext ctx, Slot s, int mx, int my, float dt) {
        TextRenderer tr = textRenderer;
        Module m = s.m;
        int acc = ACCENT[catOf(m)];
        boolean hov = s.contains(mx, my);

        float on = approach(ANIM, m.name, m.isEnabled() ? 1f : 0f, 14f, dt);
        float hv = approach(HOVER, m.name, hov ? 1f : 0f, 16f, dt);
        float fl = Math.max(0f, FLASH.getOrDefault(m.name, 0f) - dt * 3.5f);
        FLASH.put(m.name, fl);

        int border = Ui.lerp(Ui.lerp(0xFF2A2A30, 0xFF4A4A56, hv), acc, on * 0.9f);
        int fill = Ui.lerp(Ui.lerp(0xFF1B1B20, 0xFF24242C, hv), Ui.lerp(0xFF1B1B20, acc, 0.16f), on);
        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, border);
        Ui.rr(ctx, s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, fill);
        if (on > 0.02f) ctx.fill(s.x + 3, s.y + 5, s.x + 5, s.y + s.h - 5, (acc & 0x00FFFFFF) | ((int) (on * 255) << 24));

        ctx.drawTextWithShadow(tr, m.name, s.x + 10, s.y + 6, Ui.lerp(0xFFE0E0E0, 0xFFFFFFFF, on));
        if (m.key > 0) {
            String tag = "[" + KeyNames.name(m.key) + "]";
            ctx.drawTextWithShadow(tr, tag, s.x + 10 + tr.getWidth(m.name) + 5, s.y + 6, 0xFF6F6F7A);
        }
        ctx.drawTextWithShadow(tr, tr.trimToWidth(s.text, s.w - 60), s.x + 10, s.y + 17, 0xFF8A8A94);

        drawSwitch(ctx, s.x + s.w - 30, s.y + (s.h - 12) / 2, on, acc);

        // "options" dots in the corner
        int dx = s.x + s.w - 12, dy = s.y + s.h - 6;
        int dc = hov ? 0xFFBDBDC6 : 0xFF55555F;
        ctx.fill(dx, dy, dx + 2, dy + 2, dc);
        ctx.fill(dx + 3, dy, dx + 5, dy + 2, dc);
        ctx.fill(dx + 6, dy, dx + 8, dy + 2, dc);

        if (fl > 0.01f) Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, ((int) (fl * 70) << 24) | 0xFFFFFF);
    }

    private static void drawSwitch(DrawContext ctx, int x, int y, float on, int acc) {
        Ui.rr(ctx, x, y, x + 24, y + 12, Ui.lerp(0xFF3A3A42, acc, on));
        int kx = x + 2 + (int) (on * 12);
        Ui.rr(ctx, kx, y + 2, kx + 8, y + 10, 0xFFFFFFFF);
    }

    private void drawSwitchSlot(DrawContext ctx, Slot s, int mx, int my, float dt) {
        TextRenderer tr = textRenderer;
        Module m = s.m;
        int acc = ACCENT[catOf(m)];
        float on = approach(ANIM, m.name, m.isEnabled() ? 1f : 0f, 14f, dt);
        float fl = Math.max(0f, FLASH.getOrDefault(m.name, 0f) - dt * 3.5f);
        FLASH.put(m.name, fl);
        boolean hov = s.contains(mx, my);

        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, hov ? 0xFF3A3A44 : 0xFF2A2A30);
        Ui.rr(ctx, s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, 0xFF1B1B20);
        drawSwitch(ctx, s.x + 10, s.y + 3, on, acc);
        if (fl > 0.01f) Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, ((int) (fl * 70) << 24) | 0xFFFFFF);
    }

    private void drawBack(DrawContext ctx, Slot s, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean hov = s.contains(mx, my);
        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, hov ? 0xFF3A3A44 : 0xFF24242C);
        ctx.drawTextWithShadow(tr, s.text, s.x + (s.w - tr.getWidth(s.text)) / 2, s.y + (s.h - 8) / 2,
                hov ? 0xFFFFFFFF : 0xFFBDBDC6);
    }

    private void drawPill(DrawContext ctx, Slot s, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean selected = s.m.style % s.m.styles().length == s.index;
        boolean hov = s.contains(mx, my);
        int acc = ACCENT[catOf(s.m)];
        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, selected ? acc : (hov ? 0xFF4A4A56 : 0xFF2E2E36));
        if (!selected) Ui.rr(ctx, s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, hov ? 0xFF26262E : 0xFF1B1B20);
        ctx.drawTextWithShadow(tr, s.text, s.x + (s.w - tr.getWidth(s.text)) / 2, s.y + (s.h - 8) / 2,
                selected ? 0xFF14100A : (hov ? 0xFFFFFFFF : 0xFFBDBDC6));
    }

    private void drawBind(DrawContext ctx, Slot s, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean hov = s.contains(mx, my);
        boolean lis = listening == s;
        int key = s.menuRow ? mgr.menuKey : s.m.key;
        int acc = accent();

        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, lis ? acc : (hov ? 0xFF3A3A44 : 0xFF2A2A30));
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
            color = acc;
        }
        int cw = Math.max(48, tr.getWidth(label) + 14);
        int cx = s.x + s.w - cw - 3;
        Ui.rr(ctx, cx, s.y + 2, cx + cw, s.y + s.h - 2, 0xFF121216);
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
                changed ? accent() : 0xFF8A8A94);
    }

    private void drawStep(DrawContext ctx, Slot s, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean hov = s.contains(mx, my);
        int acc = accent();
        Ui.rr(ctx, s.x, s.y, s.x + s.w, s.y + s.h, hov ? acc : Ui.lerp(0xFF1B1B20, acc, 0.4f));
        Ui.rr(ctx, s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, hov ? Ui.lerp(0xFF121216, acc, 0.25f) : 0xFF121216);
        ctx.drawTextWithShadow(tr, s.text, s.x + (s.w - tr.getWidth(s.text)) / 2, s.y + (s.h - 8) / 2,
                hov ? 0xFFFFFFFF : acc);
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
