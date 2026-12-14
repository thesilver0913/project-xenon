package io.github.thesilver0913.xenon.config;

import java.io.File;
import java.util.EnumMap;
import java.util.Map;

import net.minecraftforge.common.config.Configuration;

import cpw.mods.fml.common.Loader;

/**
 * config/projectxenon.cfg の読み込み。
 * Mixinの読み込み（Modの初期化より前）で使うため、ForgeのConfigurationを直接開いて読む。
 * 読むのは1回だけで、以降は同じ内容を返す。
 */
public final class XenonConfig {

    public static final String FILE_NAME = "projectxenon.cfg";
    public static final String CATEGORY_FEATURES = "features";

    private static XenonConfig instance;

    public static final String CATEGORY_SETTINGS = "settings";

    private final Map<Feature, Boolean> enabled = new EnumMap<>(Feature.class);
    /** A2 並列読み込みのスレッド数。0なら自動（CPUのコア数−1、最低1） */
    private final int loadThreads;
    /** A9b の確認モード */
    private final boolean verifySkipInitCopy;
    /** memory_guard が知らせるヒープの使用率（GCのあと） */
    private final int memoryWarnPercent;
    private final int scriptReplayDistance;
    private final int vehicleRenderDistance;
    private final int trainSleepDistance;
    /** translucent_skip で、完全に透明な画素だけに触れる面も半透明の段で省くか */
    private final boolean translucentSkipClear;
    private final boolean translucentSkipShaders;

    private XenonConfig(File file) {
        Configuration cfg = new Configuration(file);
        cfg.load();
        cfg.addCustomCategoryComment(
            CATEGORY_FEATURES,
            "Turn each Project Xenon feature on or off. A feature that is off is not loaded at all,\n"
                + "so RTM behaves as it does without this mod. Restart the game after changing.");
        for (Feature feature : Feature.values()) {
            boolean value = cfg.getBoolean(feature.key, CATEGORY_FEATURES, feature.defaultEnabled, feature.comment);
            enabled.put(feature, value);
        }
        cfg.addCustomCategoryComment(CATEGORY_SETTINGS, "Detailed settings for each feature.");
        this.loadThreads = cfg.getInt(
            "load_threads",
            CATEGORY_SETTINGS,
            0,
            0,
            64,
            "parallel_load: number of threads for RTM model pack loading. 0 = automatic (CPU cores - 1, at least 1).\n"
                + "Used only when RTM's \"ModelPack load speed\" is 2 (the default).");
        this.verifySkipInitCopy = cfg.getBoolean(
            "verify_skip_init_copy",
            CATEGORY_SETTINGS,
            false,
            "skip_init_copy: do not skip anything, but log a warning for each script that was judged 'untouched'\n"
                + "and still changed its model. Use once after adding packs, then set back to false.");
        this.memoryWarnPercent = cfg.getInt(
            "memory_warn_percent",
            CATEGORY_SETTINGS,
            90,
            50,
            99,
            "memory_guard: warn when the heap is still this full (percent of -Xmx) right after garbage collection.");
        this.scriptReplayDistance = cfg.getInt(
            "script_replay_distance",
            CATEGORY_SETTINGS,
            48,
            16,
            1024,
            "script_replay: vehicles nearer than this (blocks) run their render script every frame.");
        this.vehicleRenderDistance = cfg.getInt(
            "vehicle_render_distance",
            CATEGORY_SETTINGS,
            1024,
            0,
            4096,
            "vehicle_render_distance: draw vehicles up to this distance (blocks). 0 = Minecraft's own distance (about 140).");
        this.trainSleepDistance = cfg.getInt(
            "train_sleep_distance",
            CATEGORY_SETTINGS,
            64,
            16,
            1024,
            "train_sleep: a parked formation with a player nearer than this (blocks) to any of its cars keeps updating\n"
                + "every tick (for scripts that react to players in the cab and the like).");
        this.translucentSkipClear = cfg.getBoolean(
            "translucent_skip_clear",
            CATEGORY_SETTINGS,
            true,
            "translucent_skip: also skip faces that touch only fully opaque and fully transparent (alpha 0) pixels in the\n"
                + "translucent pass. Fully transparent pixels draw no color, but RTM's translucent pass lets them write depth,\n"
                + "which can hide translucent things behind them. Packs with transparent gaps between parts in the texture\n"
                + "(HC13000 and others) send most of the body to the translucent pass otherwise. false = skip only faces whose\n"
                + "pixels are all fully opaque (exactly the same picture as without this mod).");
        this.translucentSkipShaders = cfg.getBoolean(
            "translucent_skip_shaders",
            CATEGORY_SETTINGS,
            false,
            "translucent_skip: keep working while a SwanSong shader pack is loaded (it still steps aside for OptiFine and\n"
                + "Angelica shaders). Roughly halves the translucent pass under shaders, but faint white dots can appear on some\n"
                + "vehicles (roof edges and the like), because the shader pack's redraw in the translucent pass used to hide them.\n"
                + "Under shaders, fully transparent pixels are always counted, whatever translucent_skip_clear says.");
        if (cfg.hasChanged()) {
            cfg.save();
        }
    }

    public static synchronized XenonConfig get() {
        if (instance == null) {
            instance = new XenonConfig(
                new File(
                    Loader.instance()
                        .getConfigDir(),
                    FILE_NAME));
        }
        return instance;
    }

    /** A2 並列読み込みで使うスレッド数（自動のときはここで決める） */
    public int loadThreads() {
        if (loadThreads > 0) return loadThreads;
        return Math.max(
            Runtime.getRuntime()
                .availableProcessors() - 1,
            1);
    }

    public int trainSleepDistance() {
        return trainSleepDistance;
    }

    public int scriptReplayDistance() {
        return scriptReplayDistance;
    }

    public int vehicleRenderDistance() {
        return vehicleRenderDistance;
    }

    public boolean translucentSkipClear() {
        return translucentSkipClear;
    }

    public boolean translucentSkipShaders() {
        return translucentSkipShaders;
    }

    public int memoryWarnPercent() {
        return memoryWarnPercent;
    }

    public boolean verifySkipInitCopy() {
        return verifySkipInitCopy;
    }

    public boolean isEnabled(Feature feature) {
        Boolean value = enabled.get(feature);
        return value != null ? value : feature.defaultEnabled;
    }
}
