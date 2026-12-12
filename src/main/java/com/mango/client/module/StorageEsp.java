package com.mango.client.module;

import net.minecraft.block.entity.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a box around storage blocks through walls. Boxes are drawn on the 2D HUD layer
 * using our own camera projection. Colors: chest orange, trapped chest red, ender chest
 * purple, barrel brown, shulker pink, hopper gray, furnace/dispenser/dropper light gray.
 */
public class StorageEsp extends Module {
    public static StorageEsp INSTANCE;

    private record Entry(BlockPos pos, int color) {}
    private volatile List<Entry> entries = new ArrayList<>();
    private int timer = 0;

    public StorageEsp() {
        super("StorageESP");
        INSTANCE = this;
    }

    @Override
    public void onTick() {
        if (mc.world == null || mc.player == null) return;
        if (timer-- > 0) return;
        timer = 10; // rescan twice a second

        List<Entry> found = new ArrayList<>();
        int radius = Math.min(mc.options.getClampedViewDistance(), 8);
        ChunkPos c = mc.player.getChunkPos();
        for (int cx = c.x - radius; cx <= c.x + radius; cx++) {
            for (int cz = c.z - radius; cz <= c.z + radius; cz++) {
                WorldChunk chunk = mc.world.getChunk(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    int col = color(be);
                    if (col != 0) found.add(new Entry(be.getPos(), col));
                }
            }
        }
        entries = found;
    }

    private static int color(BlockEntity be) {
        if (be instanceof TrappedChestBlockEntity) return 0xFFFF2D2D;
        if (be instanceof ChestBlockEntity)        return 0xFFFF9800;
        if (be instanceof EnderChestBlockEntity)   return 0xFFA64DFF;
        if (be instanceof BarrelBlockEntity)       return 0xFF9C6B3A;
        if (be instanceof ShulkerBoxBlockEntity)   return 0xFFFF66CC;
        if (be instanceof HopperBlockEntity)       return 0xFF8A8A8A;
        if (be instanceof AbstractFurnaceBlockEntity || be instanceof DispenserBlockEntity) return 0xFFD0D0D0;
        return 0;
    }

    public static void render(DrawContext ctx) {
        if (INSTANCE == null || !INSTANCE.isEnabled() || mc.world == null || mc.player == null) return;

        Camera cam = mc.gameRenderer.getCamera();
        Vec3d cp = (Freecam.INSTANCE != null && Freecam.INSTANCE.isEnabled())
                ? new Vec3d(Freecam.INSTANCE.x, Freecam.INSTANCE.y, Freecam.INSTANCE.z)
                : new Vec3d(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ());
        double yaw = Math.toRadians(cam.getYaw());
        double pitch = Math.toRadians(cam.getPitch());
        double cyaw = Math.cos(yaw), syaw = Math.sin(yaw);
        double cpit = Math.cos(pitch), spit = Math.sin(pitch);

        // camera basis: forward, right, up
        double fx = -syaw * cpit, fy = -spit, fz = cyaw * cpit;
        double rx = -cyaw, ry = 0, rz = -syaw;
        double ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;

        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        double tan = Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2.0);
        double aspect = (double) sw / sh;

        for (Entry e : INSTANCE.entries) {
            double minX = 1e9, minY = 1e9, maxX = -1e9, maxY = -1e9;
            boolean ok = true;
            for (int i = 0; i < 8 && ok; i++) {
                double dx = e.pos().getX() + (i & 1) - cp.x;
                double dy = e.pos().getY() + ((i >> 1) & 1) - cp.y;
                double dz = e.pos().getZ() + ((i >> 2) & 1) - cp.z;
                double z = dx * fx + dy * fy + dz * fz;
                if (z < 0.05) { ok = false; break; }
                double x = dx * rx + dy * ry + dz * rz;
                double y = dx * ux + dy * uy + dz * uz;
                double px = (x / (z * tan * aspect) + 1.0) / 2.0 * sw;
                double py = (1.0 - y / (z * tan)) / 2.0 * sh;
                minX = Math.min(minX, px); maxX = Math.max(maxX, px);
                minY = Math.min(minY, py); maxY = Math.max(maxY, py);
            }
            if (!ok || maxX < 0 || minX > sw || maxY < 0 || minY > sh) continue;
            if (maxX - minX > sw * 2 || maxY - minY > sh * 2) continue;

            int x1 = (int) minX, y1 = (int) minY, x2 = (int) maxX, y2 = (int) maxY;
            if (x2 - x1 < 3) x2 = x1 + 3;
            if (y2 - y1 < 3) y2 = y1 + 3;
            int col = e.color();
            ctx.fill(x1, y1, x2, y1 + 1, col);
            ctx.fill(x1, y2 - 1, x2, y2, col);
            ctx.fill(x1, y1, x1 + 1, y2, col);
            ctx.fill(x2 - 1, y1, x2, y2, col);
        }
    }
}
