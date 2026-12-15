package com.mango.client.module;

import java.util.ArrayList;
import java.util.List;

/** Short "Fly enabled" messages shown at the top of the screen. */
public final class Toasts {
    public static final class Toast {
        public final String name;
        public final boolean on;
        public final long born;
        Toast(String name, boolean on, long born) { this.name = name; this.on = on; this.born = born; }
    }

    private static final List<Toast> ITEMS = new ArrayList<>();

    private Toasts() {}

    public static void add(String name, boolean on) {
        ITEMS.add(new Toast(name, on, System.currentTimeMillis()));
        while (ITEMS.size() > 4) ITEMS.remove(0);
    }

    public static List<Toast> active(long now) {
        ITEMS.removeIf(t -> now - t.born > 2000);
        return ITEMS;
    }
}
