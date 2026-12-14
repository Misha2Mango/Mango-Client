package com.mango.client;

import com.mango.client.module.Module;
import com.mango.client.module.Settings;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Saves keybinds and module styles to .minecraft/config/mangoclient.properties. */
public final class Config {
    private Config() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("mangoclient.properties");
    }

    private static int parseKey(String s, int def) {
        if (s == null) return def;
        try {
            int k = Integer.parseInt(s.trim());
            return (k == -1 || KeyNames.isValid(k)) ? k : def;
        } catch (Exception e) {
            return def;
        }
    }

    public static void load(ModuleManager mgr) {
        Path f = file();
        if (!Files.exists(f)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(f)) {
            p.load(r);
        } catch (Exception e) {
            return;
        }
        int menu = parseKey(p.getProperty("bind.menu"), mgr.menuKey);
        if (menu > 0) mgr.menuKey = menu;
        for (ModuleManager.Bound b : mgr.modules) {
            Module m = b.module();
            m.key = parseKey(p.getProperty("bind." + m.name), m.key);
            String st = p.getProperty("style." + m.name);
            if (st != null) {
                try { m.style = Math.max(0, Integer.parseInt(st.trim())); } catch (Exception ignored) {}
            }
        }
        for (int i = 0; i < Settings.V.length; i++) {
            String v = p.getProperty("setting." + i);
            if (v != null) {
                try { Settings.set(i, Float.parseFloat(v.trim())); } catch (Exception ignored) {}
            }
        }
    }

    public static void save(ModuleManager mgr) {
        Properties p = new Properties();
        p.setProperty("bind.menu", String.valueOf(mgr.menuKey));
        for (ModuleManager.Bound b : mgr.modules) {
            Module m = b.module();
            p.setProperty("bind." + m.name, String.valueOf(m.key));
            if (m.hasStyles()) p.setProperty("style." + m.name, String.valueOf(m.style));
        }
        for (int i = 0; i < Settings.V.length; i++) p.setProperty("setting." + i, String.valueOf(Settings.V[i]));
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            try (Writer w = Files.newBufferedWriter(f)) {
                p.store(w, "Mango Client settings (key codes are GLFW codes, -1 = none)");
            }
        } catch (Exception ignored) {
        }
    }
}
