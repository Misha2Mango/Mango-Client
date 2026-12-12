package com.mango.client;

import com.mango.client.module.Module;
import com.mango.client.module.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class ModuleManager {
    private static final KeyBinding.Category CATEGORY =
            KeyBinding.Category.create(Identifier.of("mangoclient", "main"));

    public record Bound(Module module) {}
    public final List<Bound> modules = new ArrayList<>();
    private KeyBinding menuKey;

    public void init() {
        // The ONLY keybind: Right Shift opens the menu.
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mango.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, CATEGORY));

        modules.add(new Bound(new Fly()));
        modules.add(new Bound(new Speed()));
        modules.add(new Bound(new Sprint()));
        modules.add(new Bound(new Fullbright()));
        modules.add(new Bound(new Nofall()));
        modules.add(new Bound(new BoatFly()));
        modules.add(new Bound(new BoatNoClip()));
        modules.add(new Bound(new StorageEsp()));
        modules.add(new Bound(new BaseFinder()));
        modules.add(new Bound(new Particles()));
        modules.add(new Bound(new Sky()));
        modules.add(new Bound(new Freecam()));
    }

    public void preTick() {
        for (Bound b : modules) {
            if (b.module().isEnabled()) b.module().onPreTick();
        }
    }

    public void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        while (menuKey.wasPressed()) {
            if (mc.currentScreen == null) mc.setScreen(new MangoScreen(this));
        }
        for (Bound b : modules) {
            if (b.module().isEnabled()) b.module().onTick();
        }
    }
}
