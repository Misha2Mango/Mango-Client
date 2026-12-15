package com.mango.client.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Little UI sounds (they keep playing while the game is paused in a menu). */
public final class Sfx {
    private static final class Note {
        final long at; final String id; final float pitch, vol;
        Note(long at, String id, float pitch, float vol) { this.at = at; this.id = id; this.pitch = pitch; this.vol = vol; }
    }

    private static final List<Note> QUEUE = new ArrayList<>();
    public static boolean enabled = true;

    private Sfx() {}

    public static void play(String id, float pitch, float vol) {
        if (!enabled) return;
        try {
            MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.ui(SoundEvent.of(Identifier.of("minecraft", id)), pitch, vol));
        } catch (Exception ignored) {
        }
    }

    public static void later(long ms, String id, float pitch, float vol) {
        QUEUE.add(new Note(System.currentTimeMillis() + ms, id, pitch, vol));
    }

    /** Call often (every tick and every menu frame). */
    public static void update() {
        if (QUEUE.isEmpty()) return;
        long now = System.currentTimeMillis();
        Iterator<Note> it = QUEUE.iterator();
        while (it.hasNext()) {
            Note n = it.next();
            if (now >= n.at) { it.remove(); play(n.id, n.pitch, n.vol); }
        }
    }

    /** Module switched on = two rising notes, off = two falling notes. */
    public static void toggle(boolean on) {
        if (on) {
            play("block.note_block.pling", 1.2f, 0.55f);
            later(75, "block.note_block.pling", 1.7f, 0.55f);
        } else {
            play("block.note_block.pling", 1.0f, 0.5f);
            later(75, "block.note_block.pling", 0.65f, 0.5f);
        }
    }

    public static void click() { play("ui.button.click", 1.3f, 0.6f); }

    public static void open() {
        play("block.amethyst_block.chime", 1.5f, 0.5f);
        later(90, "block.amethyst_block.chime", 2.0f, 0.4f);
    }
}
