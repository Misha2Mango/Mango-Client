package com.mango.client.module;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/**
 * Moves / scales / rotates the hand and held item in first person. Pick a PRESET with the chip,
 * then fine-tune the numbers in the Settings tab.
 */
public class ViewModel extends Module {
    public static ViewModel INSTANCE;
    private static final String[] STYLES = {"Default", "Low", "Tiny", "Big", "Far", "Tilt"};
    //                                      x     y      z      scale rotX  rotY  rotZ
    private static final float[][] PRESETS = {
            {0f,    0f,     0f,    1.00f, 0f,   0f,   0f},
            {0f,   -0.12f,  0f,    0.85f, 0f,   0f,   0f},
            {0.05f,-0.05f,  0f,    0.55f, 0f,   0f,   0f},
            {0f,   -0.08f,  0.05f, 1.30f, 0f,   0f,   0f},
            {0f,    0f,    -0.35f, 0.90f, 0f,   0f,   0f},
            {0.05f, 0f,     0f,    0.90f, 15f, -25f,  10f},
    };

    /** true between the HEAD and RETURN hooks of one hand render, so push/pop always pair up */
    public static boolean pushed;

    public ViewModel() {
        super("ViewModel");
        INSTANCE = this;
    }

    @Override public String[] styles() { return STYLES; }
    @Override public String styleLabel() { return "PRESET"; }

    @Override
    public void cycleStyle() {
        super.cycleStyle();
        float[] p = PRESETS[style % PRESETS.length];
        for (int i = 0; i < p.length; i++) Settings.set(i, p[i]);
    }

    public static boolean active() { return INSTANCE != null && INSTANCE.isEnabled(); }

    /** Applies the offset / rotation / scale around the usual hand position. */
    public static void apply(MatrixStack m, boolean rightArm) {
        float sign = rightArm ? 1f : -1f;
        float s = Settings.get(Settings.VM_SCALE);
        float rx = Settings.get(Settings.VM_ROT_X);
        float ry = Settings.get(Settings.VM_ROT_Y) * sign;
        float rz = Settings.get(Settings.VM_ROT_Z) * sign;

        m.translate(Settings.get(Settings.VM_X) * sign, Settings.get(Settings.VM_Y), Settings.get(Settings.VM_Z));
        double hx = 0.56 * sign, hy = -0.52, hz = -0.72;   // where vanilla puts the hand
        m.translate(hx, hy, hz);
        if (rx != 0) m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rx));
        if (ry != 0) m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(ry));
        if (rz != 0) m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rz));
        m.scale(s, s, s);
        m.translate(-hx, -hy, -hz);
    }
}
