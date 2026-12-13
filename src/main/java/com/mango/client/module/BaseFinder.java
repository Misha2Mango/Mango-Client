package com.mango.client.module;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.EmptyChunk;
import net.minecraft.world.chunk.WorldChunk;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Scans loaded chunks for signs of a player base: chests, ender chests, shulker boxes, hoppers etc.
 * plus blocks that don't generate naturally (concrete, beacons, iron/diamond blocks, signs...).
 * Chunks that score high enough are "sus": you get a chat message, an alert sound and a pulsing red
 * outline with every storage / suspicious block boxed.
 * Chunks that overlap a naturally generated structure (trial chambers, villages, strongholds, ancient
 * cities, temples, bastions...) are ignored. Pick the alert sound with the ALERT chip in the menu.
 */
public class BaseFinder extends Module {
    public static BaseFinder INSTANCE;

    private static final int THRESHOLD = 14;
    private static final int TYPE_CAP = 10;
    private static final int PER_TICK = 2;
    private static final int MAX_RADIUS = 10;
    private static final int HIT_CAP = 64;

    // alert sounds: Bell, Pling, Chime, Alarm, Silent
    private static final String[] STYLES = {"Bell", "Pling", "Chime", "Alarm", "Silent"};
    private static final String[] SND = {"block.note_block.bell", "block.note_block.pling",
            "block.amethyst_block.chime", "block.bell.use"};
    private static final float[][] PITCH = {{1.0f, 1.26f, 1.5f}, {1.0f, 1.5f}, {1.2f, 1.6f, 2.0f}, {0.8f, 0.8f, 0.8f}};
    private static final int[][] DELAY = {{0, 4, 8}, {0, 5}, {0, 4, 8}, {0, 8, 16}};

    private record Rule(int weight, int cat, int color, boolean marker) {}
    private static final Rule NONE = new Rule(0, 0, 0, false);
    private static final Rule MARKER = new Rule(0, 0, 0, true);
    private static final Map<Block, Rule> RULES = new HashMap<>();

    private static final int CHEST = 1, ENDER = 2, SHULKER = 3, STORAGE = 4, SUS = 5;

    private static class Hit {
        final int x, y, z, color;
        Hit(int x, int y, int z, int color) { this.x = x; this.y = y; this.z = z; this.color = color; }
    }

    private static class Info {
        int cx, cz, score, minY, maxY;
        boolean suspicious, hasMarker;
        int chests, enders, shulkers, storage, susBlocks;
        List<Hit> hits = new ArrayList<>();
    }

    private static final class Note {
        int delay; final String id; final float pitch;
        Note(int delay, String id, float pitch) { this.delay = delay; this.id = id; this.pitch = pitch; }
    }

    private final Map<Long, Info> infos = new HashMap<>();
    private final Set<Long> notified = new HashSet<>();
    private final ArrayDeque<Long> queue = new ArrayDeque<>();
    private final Set<Long> structureChunks = ConcurrentHashMap.newKeySet();
    private volatile boolean structuresReady = false;
    private final List<Note> notes = new ArrayList<>();
    /** chunks that contain structure-only marker blocks (found by scanning) */
    private final Set<Long> markerChunks = new HashSet<>();
    private Object lastWorld;

    public BaseFinder() {
        super("BaseFinder");
        INSTANCE = this;
    }

    @Override public String[] styles() { return STYLES; }
    @Override public String styleLabel() { return "ALERT"; }

    @Override
    public void cycleStyle() {
        super.cycleStyle();
        queueAlert(true); // preview the sound you just picked
    }

    // ------------------------------------------------------------ alert sounds

    private void playNote(String id, float pitch) {
        if (mc.player == null) return;
        mc.player.playSound(SoundEvent.of(Identifier.of("minecraft", id)), 0.9f, pitch);
    }

    private void queueAlert(boolean preview) {
        int st = style % STYLES.length;
        if (st >= SND.length) return; // Silent
        for (int j = 0; j < PITCH[st].length; j++) {
            if (preview && j > 0) break;
            if (DELAY[st][j] == 0) playNote(SND[st], PITCH[st][j]);
            else notes.add(new Note(DELAY[st][j], SND[st], PITCH[st][j]));
        }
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

    /** Blocks that only exist in generated structures (or can't be obtained in survival). */
    private static boolean isMarker(String id) {
        switch (id) {
            case "vault": case "trial_spawner": case "heavy_core":
            case "end_portal_frame": case "end_portal": case "end_gateway":
            case "reinforced_deepslate": case "spawner": case "bell":
            case "suspicious_sand": case "suspicious_gravel": case "gilded_blackstone":
                return true;
            default:
                return id.startsWith("infested_");
        }
    }

    private static Rule makeRule(String id) {
        if (isMarker(id)) return MARKER;
        if (id.equals("ender_chest"))            return new Rule(6, ENDER, 0xFFA64DFF, false);
        if (id.endsWith("shulker_box"))          return new Rule(5, SHULKER, 0xFFFF66CC, false);
        if (id.equals("chest"))                  return new Rule(3, CHEST, 0xFFFF9800, false);
        if (id.equals("trapped_chest"))          return new Rule(3, CHEST, 0xFFFF2D2D, false);
        if (id.equals("barrel"))                 return new Rule(1, STORAGE, 0xFF9C6B3A, false);
        if (id.equals("hopper"))                 return new Rule(3, STORAGE, 0xFF8A8A8A, false);
        if (id.equals("dropper") || id.equals("dispenser")) return new Rule(2, STORAGE, 0xFFBDBDBD, false);
        if (id.equals("furnace") || id.equals("blast_furnace") || id.equals("smoker"))
                                                 return new Rule(1, STORAGE, 0xFFD0D0D0, false);
        int w = susWeight(id);
        if (w > 0) return new Rule(w, SUS, 0xFFFF5252, false);
        return NONE;
    }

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

    /** True if this chunk or any neighbour belongs to a generated structure. */
    private boolean ignored(long k) {
        int cx = keyX(k), cz = keyZ(k);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                long n = key(cx + dx, cz + dz);
                if (structureChunks.contains(n) || markerChunks.contains(n)) return true;
            }
        }
        return false;
    }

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
        long[] keys = new long[list.size()];
        for (int i = 0; i < keys.length; i++) {
            keys[i] = list.get(i)[0];
            queue.addLast(keys[i]);
        }

        final int r2 = (radius + 2) * (radius + 2);
        infos.keySet().removeIf(k -> {
            long dx = keyX(k) - pc.x, dz = keyZ(k) - pc.z;
            return dx * dx + dz * dz > r2;
        });

        // Ask the (single-player) server which of these chunks belong to generated structures.
        var server = mc.getServer();
        if (server == null) { structuresReady = true; return; }
        structuresReady = false;
        var worldKey = mc.world.getRegistryKey();
        server.execute(() -> {
            ServerWorld sw = server.getWorld(worldKey);
            if (sw != null) {
                for (long k : keys) {
                    var c = sw.getChunk(keyX(k), keyZ(k), ChunkStatus.FULL, false);
                    boolean has = c != null
                            && (!c.getStructureStarts().isEmpty() || !c.getStructureReferences().isEmpty());
                    if (has) structureChunks.add(k); else structureChunks.remove(k);
                }
            }
            structuresReady = true;
        });
    }

    @Override
    public void onTick() {
        if (mc.world == null || mc.player == null) return;

        // delayed notes of the alert sound
        if (!notes.isEmpty()) {
            Iterator<Note> it = notes.iterator();
            while (it.hasNext()) {
                Note n = it.next();
                if (--n.delay <= 0) { playNote(n.id, n.pitch); it.remove(); }
            }
        }

        if (mc.world != lastWorld) {
            infos.clear(); notified.clear(); queue.clear(); structureChunks.clear(); markerChunks.clear();
            structuresReady = false;
            lastWorld = mc.world;
        }
        if (queue.isEmpty()) rebuildQueue();
        if (!structuresReady) return;

        int done = 0;
        while (done < PER_TICK && !queue.isEmpty()) {
            long k = queue.pollFirst();
            if (structureChunks.contains(k)) { infos.remove(k); continue; } // natural structure: ignore
            int cx = keyX(k), cz = keyZ(k);
            WorldChunk wc = mc.world.getChunk(cx, cz);
            if (wc == null || wc instanceof EmptyChunk) continue;
            Info info = analyze(wc, cx, cz);
            infos.put(k, info);
            if (info.hasMarker) markerChunks.add(k); else markerChunks.remove(k);
            done++;
        }

        // announce once a full pass is finished, so structure info is complete first
        if (queue.isEmpty()) {
            for (Map.Entry<Long, Info> e : infos.entrySet()) {
                Info i = e.getValue();
                if (i.suspicious && !ignored(e.getKey()) && notified.add(e.getKey())) announce(i);
            }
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
                        if (r.marker()) info.hasMarker = true;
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
        queueAlert(false);
    }

    public String status() {
        int sus = 0;
        for (Map.Entry<Long, Info> e : infos.entrySet()) {
            if (e.getValue().suspicious && !ignored(e.getKey())) sus++;
        }
        return "BaseFinder: " + infos.size() + " scanned, " + sus + " sus | ignoring "
                + structureChunks.size() + " structure + " + markerChunks.size() + " marker chunks";
    }

    // ------------------------------------------------------------ drawing

    public static void render(DrawContext ctx) {
        if (INSTANCE == null || !INSTANCE.isEnabled() || mc.world == null || mc.player == null) return;
        if (!Proj.begin()) return;

        final double px = mc.player.getX(), pz = mc.player.getZ();
        List<Info> list = new ArrayList<>();
        for (Map.Entry<Long, Info> e : INSTANCE.infos.entrySet()) {
            if (e.getValue().suspicious && !INSTANCE.ignored(e.getKey())) list.add(e.getValue());
        }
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
            Proj.wire(ctx, x0, y0, z0, x1, y1, z1, halo, 6, 6);
            Proj.wire(ctx, x0, y0, z0, x1, y1, z1, core, 2, 3);

            for (Hit h : i.hits) Proj.box(ctx, h.x, h.y, h.z, h.color);
            n++;
        }
    }
}
