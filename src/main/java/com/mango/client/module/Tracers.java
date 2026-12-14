package com.mango.client.module;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lines from your crosshair to nearby mobs and players, through walls. Pick what to show with the SHOW chip. */
public class Tracers extends Module {
    public static Tracers INSTANCE;
    private static final String[] STYLES = {"All", "Hostile", "Players", "Passive"};
    private static final double RANGE = 160.0;
    private static final int MAX = 60;

    public Tracers() {
        super("Tracers");
        INSTANCE = this;
    }

    @Override public String[] styles() { return STYLES; }
    @Override public String styleLabel() { return "SHOW"; }

    /** 1 hostile, 2 player, 3 passive/other */
    private static int kind(Entity e) {
        if (e instanceof PlayerEntity) return 2;
        if (e instanceof Monster) return 1;
        return 3;
    }

    private static int color(int kind) {
        return switch (kind) {
            case 1 -> 0xFFFF4444;
            case 2 -> 0xFF40C4FF;
            default -> 0xFF66BB6A;
        };
    }

    public static void render(DrawContext ctx) {
        if (INSTANCE == null || !INSTANCE.isEnabled() || mc.world == null || mc.player == null) return;
        if (!Proj.begin()) return;

        int mode = INSTANCE.style % STYLES.length;
        List<Entity> list = new ArrayList<>();
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity) || e == mc.player || !e.isAlive() || e instanceof ArmorStandEntity) continue;
            if (mc.player.squaredDistanceTo(e) > RANGE * RANGE) continue;
            int k = kind(e);
            if (mode == 1 && k != 1) continue;
            if (mode == 2 && k != 2) continue;
            if (mode == 3 && k != 3) continue;
            list.add(e);
        }
        list.sort(Comparator.comparingDouble(e -> mc.player.squaredDistanceTo(e)));

        int thick = Math.max(1, Math.round(Settings.get(Settings.TRACER_WIDTH)));
        double[] out = new double[3];
        int n = 0;
        for (Entity e : list) {
            if (n++ >= MAX) break;
            double tx = e.getX(), ty = e.getY() + e.getHeight() * 0.5, tz = e.getZ();
            int col = color(kind(e));
            Proj.tracer(ctx, tx, ty, tz, col, thick, thick + 1);

            if (Proj.project(tx, ty, tz, out)) {
                int x = (int) out[0], y = (int) out[1];
                ctx.fill(x - 2, y - 2, x + 3, y + 3, col);
                String d = String.format("%.0fm", Math.sqrt(mc.player.squaredDistanceTo(e)));
                ctx.drawTextWithShadow(mc.textRenderer, d, x + 5, y - 4, col);
            }
        }
    }
}
