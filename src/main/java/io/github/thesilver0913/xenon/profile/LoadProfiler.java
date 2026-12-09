package io.github.thesilver0913.xenon.profile;

import java.lang.management.ManagementFactory;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;

import io.github.thesilver0913.xenon.ProjectXenon;

/**
 * パックの読み込みの内訳を測る（段階2の計測用。docs/spec.md「段階2の記録」）。
 * 読み込みは複数のスレッドで並行に進むため、区分ごとの時間は各スレッドの合計（延べ時間）になる。
 * 経過時間（壁時計）は読み込みスレッド全体の開始と終了だけで測る。
 */
public final class LoadProfiler {

    /** 測る区分 */
    public enum Section {

        /** モデルセット1件の登録全体（JSONの解析からモデル・スクリプトの準備まで） */
        REGISTER("register"),
        /** モデルファイルの読み込み（fixRTMのキャッシュを引く時間と、外れたときの解析を含む） */
        MODEL_LOAD("model_load"),
        /** 描画・音声スクリプトのコンパイルと評価（ScriptUtil.doScript） */
        SCRIPT_EVAL("script_eval"),
        /** 描画スクリプトの init() と部品の準備（PartsRenderer.init） */
        SCRIPT_INIT("script_init"),
        /** モデルセットのJSONの解析（NGTJson.getObjectFromJson） */
        JSON("json"),
        /** レンダラーの作成（ModelObject.getPartsRenderer。描画スクリプトの評価を含む） */
        RENDERER_CREATE("renderer_create"),
        /** スクリプトの init() 用にモデルを複製する（ModelObject.createInitModel） */
        MODEL_COPY("model_copy"),
        /** init() のあとの後始末（ModelObject.finishScriptInit。モデルの署名の計算と、形を変えたモデルの保存を含む） */
        FINISH_INIT("finish_init"),
        /** モデルの署名の計算（ModelObject.createModelSignature。init() の前後で2回呼ばれる） */
        MODEL_SIGNATURE("model_signature"),
        /** 共有モデルの詰め直し（CachedModelUtil.compact） */
        COMPACT("compact"),
        /** fixRTMのキャッシュからモデルの中身を復元する（CachedPolygonModel$AsyncCachedModel.ensureLoadedForSharedUse） */
        CACHE_RESTORE("cache_restore"),
        /** モデルの丸ごと複製（PolygonModel.deepCopy。法線の計算し直しを含む） */
        DEEP_COPY("deep_copy"),
        /** 部品ごとの頂点法線の計算（GroupObject.calcVertexNormals） */
        NORMALS("normals");

        public final String key;

        Section(String key) {
            this.key = key;
        }
    }

    private static final Map<Section, LongAdder> NANOS = new EnumMap<>(Section.class);
    private static final Map<Section, LongAdder> COUNTS = new EnumMap<>(Section.class);
    /** 入れ子（再帰や親子の呼び出し）を二重に数えないための、スレッドごとの深さと開始時刻 */
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[Section.values().length]);
    private static final ThreadLocal<long[]> START = ThreadLocal.withInitial(() -> new long[Section.values().length]);

    private static final LongAdder CACHE_HIT = new LongAdder();
    private static final LongAdder CACHE_MISS = new LongAdder();

    private static volatile long threadStartNanos;

    static {
        for (Section section : Section.values()) {
            NANOS.put(section, new LongAdder());
            COUNTS.put(section, new LongAdder());
        }
    }

    private LoadProfiler() {}

    public static void begin(Section section) {
        int i = section.ordinal();
        int[] depth = DEPTH.get();
        if (depth[i]++ == 0) {
            START.get()[i] = System.nanoTime();
        }
    }

    public static void end(Section section) {
        int i = section.ordinal();
        int[] depth = DEPTH.get();
        if (depth[i] <= 0) return; // beginを通らずに終わった（例外で入口を飛ばした場合など）
        if (--depth[i] == 0) {
            NANOS.get(section)
                .add(System.nanoTime() - START.get()[i]);
            COUNTS.get(section)
                .increment();
        }
    }

    public static void cacheResult(boolean hit) {
        (hit ? CACHE_HIT : CACHE_MISS).increment();
    }

    public static void loadThreadStarted() {
        threadStartNanos = System.nanoTime();
        ProjectXenon.LOG
            .info("[profile] RTM model pack loading started ({} ms after JVM start)", sinceJvmStartMillis());
    }

    public static void loadThreadFinished() {
        long wall = (System.nanoTime() - threadStartNanos) / 1_000_000L;
        ProjectXenon.LOG.info(
            "[profile] RTM model pack loading finished: wall={} ms, {} ms after JVM start",
            wall,
            sinceJvmStartMillis());
        for (Section section : Section.values()) {
            ProjectXenon.LOG.info(
                "[profile]   {}: count={}, total={} ms (summed over threads)",
                section.key,
                COUNTS.get(section)
                    .sum(),
                NANOS.get(section)
                    .sum() / 1_000_000L);
        }
        ProjectXenon.LOG.info("[profile]   fixrtm_cache: hit={}, miss={}", CACHE_HIT.sum(), CACHE_MISS.sum());
    }

    private static long sinceJvmStartMillis() {
        return System.currentTimeMillis() - ManagementFactory.getRuntimeMXBean()
            .getStartTime();
    }
}
