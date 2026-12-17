package com.mango.client.module;

/** Numeric options edited from each module's options page (right-click a module in the menu). */
public final class Settings {
    public static final int VM_X = 0, VM_Y = 1, VM_Z = 2, VM_SCALE = 3, VM_ROT_X = 4, VM_ROT_Y = 5, VM_ROT_Z = 6,
            FREELOOK_DIST = 7, TRACER_WIDTH = 8, FREECAM_SPEED = 9, FLY_SPEED = 10, GROUND_SPEED = 11,
            PLACE_DELAY = 12, CRYSTAL_DELAY = 13, CHUNK_SAFE = 14;

    public static final String[] NAMES = {"View X", "View Y", "View Z", "View Scale",
            "View Rot X", "View Rot Y", "View Rot Z", "Distance", "Line Width",
            "Camera Speed", "Fly Speed", "Ground Speed", "Delay (ticks)", "Delay (ticks)", "Wait for chunks"};
    public static final float[] MIN  = {-2, -2, -2, 0.1f, -180, -180, -180, 1f, 1f, 1f, 0.2f, 0.1f, 0f, 0f, 0f};
    public static final float[] MAX  = { 2,  2,  2, 3.0f,  180,  180,  180, 12f, 4f, 80f, 5.0f, 1.5f, 5f, 5f, 1f};
    public static final float[] STEP = {0.05f, 0.05f, 0.05f, 0.05f, 5, 5, 5, 0.5f, 1f, 1f, 0.1f, 0.02f, 1f, 1f, 1f};
    public static final float[] DEF  = {0, 0, 0, 1, 0, 0, 0, 4f, 1f, 12f, 0.9f, 0.42f, 0f, 0f, 1f};
    public static final float[] V = DEF.clone();

    private Settings() {}

    public static float get(int i) { return V[i]; }

    public static void set(int i, float value) {
        V[i] = Math.max(MIN[i], Math.min(MAX[i], Math.round(value * 100f) / 100f));
    }

    public static void reset(int i) { V[i] = DEF[i]; }

    public static String format(int i) {
        return STEP[i] >= 1f ? String.format("%.0f", V[i]) : String.format("%.2f", V[i]);
    }
}
