package com.mango.client.module;

/** Numeric options edited in the Settings tab of the menu. */
public final class Settings {
    public static final int VM_X = 0, VM_Y = 1, VM_Z = 2, VM_SCALE = 3, VM_ROT_X = 4, VM_ROT_Y = 5, VM_ROT_Z = 6,
            FREELOOK_DIST = 7, TRACER_WIDTH = 8;

    public static final String[] NAMES = {"View X", "View Y", "View Z", "View Scale",
            "View Rot X", "View Rot Y", "View Rot Z", "Freelook Dist", "Tracer Width"};
    public static final float[] MIN  = {-2, -2, -2, 0.1f, -180, -180, -180, 1f, 1f};
    public static final float[] MAX  = { 2,  2,  2, 3.0f,  180,  180,  180, 12f, 4f};
    public static final float[] STEP = {0.05f, 0.05f, 0.05f, 0.05f, 5, 5, 5, 0.5f, 1f};
    public static final float[] DEF  = {0, 0, 0, 1, 0, 0, 0, 4f, 1f};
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
