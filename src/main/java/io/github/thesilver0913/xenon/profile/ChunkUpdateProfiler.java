package io.github.thesilver0913.xenon.profile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import cpw.mods.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper;
import io.github.thesilver0913.xenon.ProjectXenon;

/**
 * チャンクの作り直しを数える（計測用、クライアントだけ）。
 * 「このブロックを描き直して」という知らせ（RenderGlobalのmarkBlock…）を、ブロックの種類と、知らせを出したコードごとに数え、
 * 実際に作り直した区画（WorldRendererのupdateRenderer）の数と時間と一緒に、RenderProfilerの報告に足す。
 * 知らせは描画スレッドから来るはずだが、念のためsynchronizedにする（数は1秒に数十回ほどなので負担は小さい）。
 * あわせて、区画が「描き終わった状態から、作り直しが要る状態」に変わったときの知らせを区画に覚えさせ、作り直しの原因として数える
 * （同じ区画への2回目からの知らせは、作り直しを増やさないので原因にしない）。
 */
public final class ChunkUpdateProfiler {

    /** 知らせの種類 */
    public static final int BLOCK = 0;
    public static final int LIGHT = 1;
    public static final int RANGE = 2;

    private static final String[] KIND_NAMES = { "block", "light", "range" };
    private static final int TOP = 5;

    private static final int[] kindCounts = new int[3];
    private static final Map<String, int[]> bySource = new HashMap<>();
    private static final Map<Long, int[]> byPosition = new HashMap<>();
    private static final Map<Long, String> positionBlock = new HashMap<>();
    private static final Map<String, int[]> byCause = new HashMap<>();
    /** 処理中の知らせ（描画スレッドだけ） */
    private static String currentKey;

    // 作り直し（描画スレッドだけ）
    private static int rebuilds;
    private static long rebuildNanos;
    private static long rebuildMaxNanos;
    private static long rebuildStart;

    private ChunkUpdateProfiler() {}

    public static void mark(int kind, int x, int y, int z) {
        String block = kind == RANGE ? "(range)" : blockName(x, y, z);
        String key = KIND_NAMES[kind] + " " + block + " <- " + caller();
        currentKey = key;
        synchronized (ChunkUpdateProfiler.class) {
            kindCounts[kind]++;
            bySource.computeIfAbsent(key, k -> new int[1])[0]++;
            if (kind == BLOCK) {
                long pos = pack(x, y, z);
                byPosition.computeIfAbsent(pos, k -> new int[1])[0]++;
                positionBlock.put(pos, block);
            }
        }
    }

    public static void markEnd() {
        currentKey = null;
    }

    /** 区画が作り直しの要る状態になった。区画に覚えさせる原因を返す */
    public static String dirtyCause() {
        String key = currentKey;
        return key != null ? key : "(no request: new or moved section)";
    }

    public static void rebuildBegin() {
        rebuildStart = System.nanoTime();
    }

    public static void rebuildEnd(String cause) {
        if (rebuildStart == 0) return;
        long t = System.nanoTime() - rebuildStart;
        rebuildStart = 0;
        synchronized (ChunkUpdateProfiler.class) {
            byCause.computeIfAbsent(cause != null ? cause : "(unknown)", k -> new int[1])[0]++;
        }
        rebuilds++;
        rebuildNanos += t;
        if (t > rebuildMaxNanos) rebuildMaxNanos = t;
    }

    static synchronized void report(int frames, double seconds) {
        ProjectXenon.LOG.info(
            String.format(
                "[profile] chunk updates: rebuilt=%d sections (%.1f/s, %.2f ms per frame, max %.2f ms), "
                    + "requests: block=%d, light=%d, range=%d",
                rebuilds,
                rebuilds / seconds,
                frames > 0 ? rebuildNanos / 1e6 / frames : 0.0,
                rebuildMaxNanos / 1e6,
                kindCounts[BLOCK],
                kindCounts[LIGHT],
                kindCounts[RANGE]));
        for (Map.Entry<String, int[]> e : top(byCause)) {
            ProjectXenon.LOG.info("[profile]   chunk rebuild cause: {} x{}", e.getKey(), e.getValue()[0]);
        }
        for (Map.Entry<String, int[]> e : top(bySource)) {
            ProjectXenon.LOG.info("[profile]   chunk update source: {} x{}", e.getKey(), e.getValue()[0]);
        }
        for (Map.Entry<Long, int[]> e : top(byPosition)) {
            long p = e.getKey();
            ProjectXenon.LOG.info(
                "[profile]   chunk update spot: {} {} {} {} x{}",
                unpackX(p),
                unpackY(p),
                unpackZ(p),
                positionBlock.get(p),
                e.getValue()[0]);
        }
    }

    static synchronized void reset() {
        kindCounts[0] = kindCounts[1] = kindCounts[2] = 0;
        bySource.clear();
        byPosition.clear();
        positionBlock.clear();
        byCause.clear();
        rebuilds = 0;
        rebuildNanos = 0;
        rebuildMaxNanos = 0;
    }

    private static <K> List<Map.Entry<K, int[]>> top(Map<K, int[]> map) {
        List<Map.Entry<K, int[]>> list = new ArrayList<>(map.entrySet());
        list.sort((a, b) -> Integer.compare(b.getValue()[0], a.getValue()[0]));
        return list.size() > TOP ? list.subList(0, TOP) : list;
    }

    private static String blockName(int x, int y, int z) {
        World world = Minecraft.getMinecraft().theWorld;
        if (world == null || y < 0 || y > 255 || !world.blockExists(x, y, z)) return "?";
        Block block = world.getBlock(x, y, z);
        Object name = Block.blockRegistry.getNameForObject(block);
        return name != null ? name.toString()
            : block.getClass()
                .getName();
    }

    /**
     * 知らせを出したコードを、呼び出し履歴から1つ選ぶ。
     * 本体の描画・ワールドの処理と、Javaや本MODの部分は飛ばし、最初に来たクラス（RTMの装置、受け取った通信の処理など）を返す。
     * 本番では本体のクラス名が難読化されているので、FMLの対応表でもとの名前に戻す（本体のメソッド名は戻らないのでクラス名だけ）。
     */
    private static String caller() {
        for (StackTraceElement f : new Throwable().getStackTrace()) {
            String cls = FMLDeobfuscatingRemapper.INSTANCE.map(
                f.getClassName()
                    .replace('.', '/'));
            if (cls.startsWith("java/") || cls.startsWith("sun/")
                || cls.startsWith("jdk/")
                || cls.startsWith("io/github/thesilver0913/xenon/")
                || cls.startsWith("org/spongepowered/")
                || cls.startsWith("net/minecraft/client/renderer/")
                || cls.startsWith("net/minecraft/world/")
                || cls.equals("net/minecraft/client/multiplayer/WorldClient")) {
                continue;
            }
            String simple = cls.substring(cls.lastIndexOf('/') + 1);
            if (cls.startsWith("net/minecraft/") || cls.startsWith("cpw/")) return simple;
            return simple + "." + f.getMethodName();
        }
        return "?";
    }

    private static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    private static int unpackX(long p) {
        return (int) (p >> 38) << 6 >> 6;
    }

    private static int unpackZ(long p) {
        return (int) (p >> 12 & 0x3FFFFFF) << 6 >> 6;
    }

    private static int unpackY(long p) {
        return (int) (p & 0xFFF);
    }
}
