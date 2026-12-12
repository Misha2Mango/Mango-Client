package com.mango.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** Copies the bundled Mango resource packs into .minecraft/resourcepacks so you can pick them. */
public final class PackInstaller {
    public static final List<String> INSTALLED = new ArrayList<>();

    private PackInstaller() {}

    public static void install() {
        try {
            Path dir = FabricLoader.getInstance().getGameDir().resolve("resourcepacks");
            Files.createDirectories(dir);
            try (InputStream idx = PackInstaller.class.getResourceAsStream("/mango_packs/index.txt")) {
                if (idx == null) return;
                String text = new String(idx.readAllBytes(), StandardCharsets.UTF_8);
                for (String line : text.split("\\R")) {
                    String name = line.trim();
                    if (name.isEmpty()) continue;
                    INSTALLED.add(name.replace(".zip", "").replace('_', ' '));
                    try (InputStream in = PackInstaller.class.getResourceAsStream("/mango_packs/" + name)) {
                        if (in != null) Files.copy(in, dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception ignored) {
                        // file may be locked by the game; the existing copy is fine
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }
}
