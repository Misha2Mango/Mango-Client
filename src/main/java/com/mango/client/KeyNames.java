package com.mango.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Keys that can be bound (only real GLFW keys, so polling never errors) and their display names. */
public final class KeyNames {
    public static final int[] VALID;
    private static final Set<Integer> SET = new HashSet<>();

    static {
        List<Integer> l = new ArrayList<>();
        l.add(32); l.add(39);
        for (int k = 44; k <= 57; k++) l.add(k);
        l.add(59); l.add(61);
        for (int k = 65; k <= 93; k++) l.add(k);
        l.add(96);
        for (int k = 257; k <= 269; k++) l.add(k);
        for (int k = 280; k <= 284; k++) l.add(k);
        for (int k = 290; k <= 314; k++) l.add(k);
        for (int k = 320; k <= 336; k++) l.add(k);
        for (int k = 340; k <= 346; k++) l.add(k);
        l.add(348);
        VALID = new int[l.size()];
        for (int i = 0; i < VALID.length; i++) { VALID[i] = l.get(i); SET.add(l.get(i)); }
    }

    private KeyNames() {}

    public static boolean isValid(int key) { return SET.contains(key); }

    public static String name(int k) {
        if (k < 0) return "None";
        if (k >= 65 && k <= 90) return String.valueOf((char) k);
        if (k >= 48 && k <= 57) return String.valueOf((char) k);
        if (k >= 290 && k <= 314) return "F" + (k - 289);
        if (k >= 320 && k <= 329) return "Num " + (k - 320);
        return switch (k) {
            case 32 -> "Space";
            case 39 -> "'";
            case 44 -> ",";
            case 45 -> "-";
            case 46 -> ".";
            case 47 -> "/";
            case 59 -> ";";
            case 61 -> "=";
            case 91 -> "[";
            case 92 -> "\\";
            case 93 -> "]";
            case 96 -> "`";
            case 257 -> "Enter";
            case 258 -> "Tab";
            case 259 -> "Backspace";
            case 260 -> "Insert";
            case 261 -> "Delete";
            case 262 -> "Right";
            case 263 -> "Left";
            case 264 -> "Down";
            case 265 -> "Up";
            case 266 -> "Page Up";
            case 267 -> "Page Down";
            case 268 -> "Home";
            case 269 -> "End";
            case 280 -> "Caps Lock";
            case 281 -> "Scroll Lock";
            case 282 -> "Num Lock";
            case 283 -> "Print Screen";
            case 284 -> "Pause";
            case 330 -> "Num .";
            case 331 -> "Num /";
            case 332 -> "Num *";
            case 333 -> "Num -";
            case 334 -> "Num +";
            case 335 -> "Num Enter";
            case 336 -> "Num =";
            case 340 -> "L Shift";
            case 341 -> "L Ctrl";
            case 342 -> "L Alt";
            case 343 -> "L Super";
            case 344 -> "R Shift";
            case 345 -> "R Ctrl";
            case 346 -> "R Alt";
            case 348 -> "Menu";
            default -> "Key " + k;
        };
    }
}
