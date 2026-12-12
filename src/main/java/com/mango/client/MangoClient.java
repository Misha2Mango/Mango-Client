package com.mango.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.util.Identifier;

public class MangoClient implements ClientModInitializer {
    public static final ModuleManager MODULES = new ModuleManager();

    @Override
    public void onInitializeClient() {
        PackInstaller.install();
        MODULES.init();
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (client.player != null) MODULES.preTick();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null) MODULES.tick();
        });
        HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT,
                Identifier.of("mangoclient", "hud"),
                (ctx, tick) -> Hud.render(ctx, MODULES));
    }
}
