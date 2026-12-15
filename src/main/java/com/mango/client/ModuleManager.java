package com.mango.client;

import com.mango.client.module.Module;
import com.mango.client.module.*;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ModuleManager {
    public record Bound(Module module) {}
    public final List<Bound> modules = new ArrayList<>();
    /** Key that opens the menu (change it in the Binds tab). */
    public int menuKey = GLFW.GLFW_KEY_RIGHT_SHIFT;

    private boolean menuWasDown = true;
    private final Map<Module, Boolean> wasDown = new HashMap<>();

    public void init() {
        modules.add(new Bound(new Fly()));
        modules.add(new Bound(new Speed()));
        modules.add(new Bound(new Sprint()));
        modules.add(new Bound(new Fullbright()));
        modules.add(new Bound(new Nofall()));
        modules.add(new Bound(new BoatFly()));      // must stay before BoatNoClip
        modules.add(new Bound(new BoatNoClip()));
        modules.add(new Bound(new StorageEsp()));
        modules.add(new Bound(new BaseFinder()));
        modules.add(new Bound(new Particles()));
        modules.add(new Bound(new Sky()));
        modules.add(new Bound(new Freecam()));
        modules.add(new Bound(new Freelook()));
        modules.add(new Bound(new Tracers()));
        modules.add(new Bound(new ViewModel()));
        modules.add(new Bound(new AutoTotem()));
        modules.add(new Bound(new CrystalMacro()));
        modules.add(new Bound(new FastPlace()));
        Config.load(this);
    }

    public void preTick() {
        for (Bound b : modules) {
            if (b.module().isEnabled()) b.module().onPreTick();
        }
    }

    public void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        Sfx.update();

        // Keys.down() is always false while any screen (menu, chat, inventory) is open
        boolean menuDown = Keys.down(menuKey);
        if (menuDown && !menuWasDown && mc.currentScreen == null) mc.setScreen(new MangoScreen(this));
        menuWasDown = menuDown;

        BoatPhysics.sync();

        for (Bound b : modules) {
            Module m = b.module();
            if (m.key > 0) {
                boolean down = Keys.down(m.key);
                boolean was = wasDown.getOrDefault(m, false);
                if (m.isHold()) {
                    // hold mode: on while the key is held
                    if (down && !m.isEnabled()) m.toggle();
                    else if (!down && was && m.isEnabled()) m.toggle();
                } else if (down && !was) {
                    m.toggle();
                }
                wasDown.put(m, down);
            }
            if (m.isEnabled()) m.onTick();
        }
    }
}
