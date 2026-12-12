package com.mango.client.module;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.EmptyChunk;
import net.minecraft.world.chunk.WorldChunk;

import java.util.*;

/**
 * Scans loaded chunks for signs of a player base: chests, ender chests, shulker boxes,
 * hoppers etc. plus blocks that don't generate naturally (concrete, beacons, iron/diamond
 * blocks, signs...). Chunks that score high enough are flagged "sus": you get a chat
 * notification and the chunk is outlined with a pulsing red glow, with every storage block
 * and suspicious block boxed. It is a guess - villages, temples and other structures can
 * also trigger it.
 */
public class BaseFinder extends Module {
    public static BaseFinder INSTANCE;

    private static final int THRESHOLD = 14;   // chunk score needed to be "sus"
    private static final int TYPE_CAP = 10;    // max points one block type can add
    private static final int PER_TICK = 2;     // chunks scanned per tick
    private static final int MAX_RADIUS = 12;  // chunks
    private static final int HIT_CAP = 64;

    private record Rule(int weight, int cat, int color) {}
    private static final Rule NONE = new Rule(0, 0, 0);
    private static final Map<Block, Rule> RULES = new HashMap<>();

    // categories
    private static final int CHEST = 1, ENDER = 2, SHULKER = 3, STORAGE = 4, SUS = 5;

    private static class Hit {
        final int x, y, z, color;
        Hit(int x, int y, int z, int color) { this.x = x; this.y = y; this.z = z; this.color = color; }
    }

    private static class Info {
        int cx, cz, score, minY, maxY;
        boolean suspicious;
        int chests, enders, shulkers, storage, susBlocks;
        List<Hit> hits = new ArrayList<>();
    }

    private final Map<Long, Info> infos = new HashMap<>();
    private final Set<Long> notified = new HashSet<>();
    private final ArrayDeque<Long> queue = new ArrayDeque<>();
    private Object lastWorld;

    public BaseFinder() {
        super("BaseFinder");
        INSTANCE = this;
    }

    // ------------------------------------------------------------ rules

    private static Rule rule(Block b) {
        Rule r = RULES.get(b);
        if (r == null) {
            r = makeRule(Registries.BLOCK.getId(b).getPath());
            RULES.put(b, r);
        }
        return r;
    }

    private static Rule makeRule(String id) {
        if (id.equals("ender_chest"))            return new Rule(6, ENDER, 0xFFA64DFF);
        if (id.endsWith("shulker_box"))          return new Rule(5, SHULKER, 0xFFFF66CC);
        if (id.equals("chest"))                  return new Rule(3, CHEST, 0xFFFF9800);
        if (id.equals("trapped_chest"))          return new Rule(3, CHEST, 0xFFFF2D2D);
        if (id.equals("barrel"))                 return new Rule(1, STORAGE, 0xFF9C6B3A);
        if (id.equals("hopper"))                 return new Rule(3, STORAGE, 0xFF8A8A8A);
        if (id.equals("dropper") || id.equals("dispenser")) return new Rule(2, STORAGE, 0xFFBDBDBD);
        if (id.equals("furnace") || id.equals("blast_furnace") || id.equals("smoker"))
                                                 return new Rule(1, STORAGE, 0xFFD0D0D0);
        int w = susWeight(id);
        if (w > 0) return new Rule(w, SUS, 0xFFFF5252);
        return NONE;
    }

    /** Blocks that basically never generate in the wild (or only in rare structures). */
    private static int susWeight(String id) {
        switch (id) {
            case "beacon": case "netherite_block": return 8;
            case "enchanting_table": case "lodestone": case "respawn_anchor":
            case "slime_block": case "honey_block":
            case "iron_block": case "gold_block": case "diamond_block": case "emerald_block":
            case "lapis_block": case "redstone_block": case "coal_block":
            case "raw_iron_block": case "raw_gold_block": case "raw_copper_block":
            case "bricks": case "quartz_block": case "chiseled_quartz_block": case "quartz_pillar":
            case "smooth_quartz": case "tinted_glass":
                return 4;
            case "nether_portal": return 5;
            case "anvil": case "chipped_anvil": case "damaged_anvil":
            case "observer": case "piston": case "sticky_piston":
            case "repeater": case "comparator": case "redstone_lamp":
                return 3;
            case "note_block": case "jukebox": case "brewing_stand": case "smooth_stone":
            case "dried_kelp_block": case "scaffolding":
                return 2;
            case "glass": case "crafting_table": case "bookshelf": case "chiseled_bookshelf":
                return 1;
            default: break;
        }
        if (id.contains("glazed_terracotta")) return 4;
        if (id.contains("concrete")) return 3;
        if (id.endsWith("stained_glass")) return 2;
        if (id.endsWith("_sign") || id.endsWith("_hanging_sign")) return 2;
        if (id.startsWith("stripped_") && (id.endsWith("_log") || id.endsWith("_wood"))) return 2;
        return 0;
    }

    // ------------------------------------------------------------ scanning

    private static long key(int cx, int cz) { return ((long) cz << 32) | (cx & 0xFFFFFFFFL); }
    private static int keyX(long k) { return (int) k; }
    private static int keyZ(long k) { return (int) (k >> 32); }

    private void rebuildQueue() {
        int radius = Math.min(mc.options.getClampedViewDistance(), MAX_RADIUS);
        var pc = mc.player.getChunkPos();
        List<long[]> list = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                list.add(new long[]{key(pc.x + dx, pc.z + dz), (long) dx * dx + (long) dz * dz});
            }
        }
        list.sort(Comparator.comparingLong(a -> a[1]));
        for (long[] e : list) queue.addLast(e[0]);

        final int r2 = (radius + 2) * (radius + 2);
        infos.keySet().removeIf(k -> {
            long dx = keyX(k) - pc.x, dz = keyZ(k) - pc.z;
            return dx * dx + dz * dz > r2;
        });
    }

    @Override
    public void onTick() {
        if (mc.world == null || mc.player == null) return;
        if (mc.world != lastWorld) {
            infos.clear(); notified.clear(); queue.clear();
            lastWorld = mc.world;
        }
        if (queue.isEmpty()) rebuildQueue();

        int done = 0;
        while (done < PER_TICK && !queue.isEmpty()) {
            long k = queue.pollFirst();
            int cx = keyX(k), cz = keyZ(k);
            WorldChunk wc = mc.world.getChunk(cx, cz);
            if (wc == null || wc instanceof EmptyChunk) continue;
            Info info = analyze(wc, cx, cz);
            infos.put(k, info);
            if (info.suspicious && notified.add(k)) announce(info);
            done++;
        }
    }

    private Info analyze(WorldChunk chunk, int cx, int cz) {
        Info info = new Info();
        info.cx = cx; info.cz = cz;
        info.minY = Integer.MAX_VALUE; info.maxY = Integer.MIN_VALUE;
        Map<Block, Integer> counts = new HashMap<>();
        List<Hit> storageHits = new ArrayList<>(), susHits = new ArrayList<>();

        ChunkSection[] sections = chunk.getSectionArray();
        int bottom = chunk.getBottomY();
        for (int i = 0; i < sections.length; i++) {
            ChunkSection s = sections[i];
            if (s == null || s.isEmpty()) continue;
            int baseY = bottom + i * 16;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState st = s.getBlockState(x, y, z);
                        if (st.isAir()) continue;
                        Block b = st.getBlock();
                        Rule r = rule(b);
                        if (r.weight() == 0) continue;

                        counts.merge(b, 1, Integer::sum);
                        int wy = baseY + y;
                        info.minY = Math.min(info.minY, wy);
                        info.maxY = Math.max(info.maxY, wy);
                        Hit h = new Hit(cx * 16 + x, wy, cz * 16 + z, r.color());
                        switch (r.cat()) {
                            case CHEST -> { info.chests++; if (storageHits.size() < HIT_CAP) storageHits.add(h); }
                            case ENDER -> { info.enders++; if (storageHits.size() < HIT_CAP) storageHits.add(h); }
                            case SHULKER -> { info.shulkers++; if (storageHits.size() < HIT_CAP) storageHits.add(h); }
                            case STORAGE -> { info.storage++; if (storageHits.size() < HIT_CAP) storageHits.add(h); }
                            default -> { info.susBlocks++; if (susHits.size() < HIT_CAP) susHits.add(h); }
                        }
                    }
                }
            }
        }

        for (Map.Entry<Block, Integer> e : counts.entrySet()) {
            info.score += Math.min(e.getValue() * rule(e.getKey()).weight(), TYPE_CAP);
        }
        if (info.minY == Integer.MAX_VALUE) { info.minY = 0; info.maxY = 0; }
        info.suspicious = info.score >= THRESHOLD;
        info.hits.addAll(storageHits);
        info.hits.addAll(susHits);
        return info;
    }

    private void announce(Info i) {
        List<String> parts = new ArrayList<>();
        if (i.chests > 0)    parts.add(i.chests + (i.chests == 1 ? " chest" : " chests"));
        if (i.enders > 0)    parts.add(i.enders + (i.enders == 1 ? " ender chest" : " ender chests"));
        if (i.shulkers > 0)  parts.add(i.shulkers + (i.shulkers == 1 ? " shulker box" : " shulker boxes"));
        if (i.storage > 0)   parts.add(i.storage + " other storage/utility");
        if (i.susBlocks > 0) parts.add(i.susBlocks + " suspicious blocks");
        String msg = "[Mango] Sus chunk found near X " + (i.cx * 16 + 8) + " Z " + (i.cz * 16 + 8)
                + " (chunk " + i.cx + ", " + i.cz + ", Y " + i.minY + " to " + i.maxY + "): "
                + String.join(", ", parts);
        mc.player.sendMessage(Text.literal(msg).formatted(Formatting.RED), false);
        mc.player.sendMessage(Text.literal("Sus chunk found!").formatted(Formatting.RED, Formatting.BOLD), true);
    }

    public String status() {
        int sus = 0;
        for (Info i : infos.values()) if (i.suspicious) sus++;
        return "BaseFinder: " + infos.size() + " chunks scanned, " + sus + " sus";
    }

    // ------------------------------------------------------------ drawing

    public static void render(DrawContext ctx) {
        if (INSTANCE == null || !INSTANCE.isEnabled() || mc.world == null || mc.player == null) return;
        if (!Proj.begin()) return;

        final double px = mc.player.getX(), pz = mc.player.getZ();
        List<Info> list = new ArrayList<>();
        for (Info i : INSTANCE.infos.values()) if (i.suspicious) list.add(i);
        if (list.isEmpty()) return;
        list.sort(Comparator.comparingDouble((Info i) -> {
            double dx = i.cx * 16 + 8 - px, dz = i.cz * 16 + 8 - pz;
            return dx * dx + dz * dz;
        }));

        long t = System.currentTimeMillis();
        int pulse = (int) (120 + 70 * Math.sin(t / 180.0));
        int core = (pulse << 24) | 0xFF2020;
        int halo = 0x40FF0000;
        int mesh = 0x30FF3030;

        int n = 0;
        for (Info i : list) {
            if (n >= 6) break;
            double x0 = i.cx * 16, z0 = i.cz * 16, x1 = x0 + 16, z1 = z0 + 16;
            double y0 = i.minY - 1, y1 = Math.max(i.maxY + 2, y0 + 6);

            if (n < 3) {
                for (int g = 4; g < 16; g += 4) {
                    Proj.line(ctx, x0 + g, y0, z0, x0 + g, y0, z1, mesh, 2, 4);
                    Proj.line(ctx, x0, y0, z0 + g, x1, y0, z0 + g, mesh, 2, 4);
                }
            }
            Proj.wire(ctx, x0, y0, z0, x1, y1, z1, halo, 6, 6);   // soft outer glow
            Proj.wire(ctx, x0, y0, z0, x1, y1, z1, core, 2, 3);   // bright pulsing core

            for (Hit h : i.hits) Proj.box(ctx, h.x, h.y, h.z, h.color);
            n++;
        }
    }
}
