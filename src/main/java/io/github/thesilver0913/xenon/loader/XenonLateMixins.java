package io.github.thesilver0913.xenon.loader;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.launchwrapper.Launch;

import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.compat.XenonFork;
import io.github.thesilver0913.xenon.config.Feature;
import io.github.thesilver0913.xenon.config.XenonConfig;
import io.github.tox1cozz.mixinbooterlegacy.ILateMixinLoader;
import io.github.tox1cozz.mixinbooterlegacy.LateMixin;

/**
 * KaizPatchXのクラスに当てるMixinを、Modの読み込み時（遅延Mixin）に登録する。
 * UniMixinsのmixinbooterlegacyモジュールのAPIを使う。機能ごとのMixin設定ファイルを並べ、
 * 設定で切られた機能は shouldMixinConfigQueue で false を返して設定ファイルごと読み込まない。
 */
@LateMixin
public class XenonLateMixins implements ILateMixinLoader {

    private static final Set<String> QUEUED = ConcurrentHashMap.newKeySet();

    /**
     * 管理者のKaizPatchXフォーク（rtm-multithreaded）が本体の中で同じことをしている機能。フォークが入っていれば止める。
     * 並列読み込みとスクリプトの使い回しは、フォークが同じ場所（ModelPackLoadThreadのスレッド数、ScriptUtil）を書き換えている。
     */
    private static final EnumSet<Feature> COVERED_BY_FORK = EnumSet.of(
        Feature.SCRIPT_CACHE,
        Feature.PARALLEL_LOAD,
        Feature.FAST_TE_LIST,
        Feature.SIGNAL_REDRAW,
        Feature.LOGIN_PACKET_GUARD,
        Feature.VEHICLE_RENDER_DISTANCE,
        Feature.FIX_SCRIPT_INIT,
        Feature.FIX_FORMATION_CHUNK,
        Feature.FIX_SEAT_DUP,
        Feature.FIX_FORMATION_ID,
        Feature.CHUNK_FORCE_SKIP,
        Feature.RAIL_BASE_NO_TICK,
        Feature.TE_NO_TICK,
        Feature.SIGNAL_NOTIFY,
        Feature.DATAMAP_SKIP_SAME,
        Feature.PROTECTION_LOGIN_SELF,
        Feature.TRACKING_MASK,
        Feature.TRAIN_NBT_WATCHER,
        Feature.FIX_RAIL_SECTION_ORDER,
        Feature.PACK_DIGEST_CACHE,
        Feature.FILE_LISTING_CACHE,
        Feature.ARCHIVE_INDEX,
        Feature.SOUND_ZIP_INDEX,
        Feature.SCRIPT_MISSING_ONCE,
        Feature.VEHICLE_PART_TICK,
        Feature.VEHICLE_PACKETS,
        Feature.FORMATION_SEND_ALIGN,
        Feature.BOGIE_SEARCH);

    @Override
    public List<String> getMixinConfigs() {
        if (isCrossTiePresent()) {
            // CrossTieとは併用しない前提（docs/spec.md「基本方針」）。落ちないよう重なる機能は止めるが、動作は確かめていない
            ProjectXenon.LOG.warn(
                "CrossTie is installed. Project Xenon is not meant to be used together with CrossTie; "
                    + "overlapping features are turned off, but this combination is not tested. Install only one of the two.");
        }
        if (XenonFork.isPresent()) {
            ProjectXenon.LOG.info(
                "The KaizPatchX fork rtm-multithreaded is installed; features it already provides are turned off: {}",
                COVERED_BY_FORK);
        }
        List<String> configs = new ArrayList<>();
        for (Feature feature : Feature.values()) {
            if (feature.mixinConfig != null) configs.add(feature.mixinConfig);
        }
        return configs;
    }

    @Override
    public boolean shouldMixinConfigQueue(String mixinConfig) {
        Feature feature = Feature.byMixinConfig(mixinConfig);
        if (feature == null) return false;
        boolean enabled = XenonConfig.get()
            .isEnabled(feature);
        if (!enabled) {
            ProjectXenon.LOG.info("Feature '{}' is disabled in config; skipping {}", feature.key, mixinConfig);
            return false;
        }
        if (COVERED_BY_FORK.contains(feature) && XenonFork.isPresent()) {
            ProjectXenon.LOG.info("Feature '{}' is skipped because the KaizPatchX fork provides it", feature.key);
            return false;
        }
        if (feature == Feature.SCRIPT_CACHE && isCrossTiePresent()) {
            ProjectXenon.LOG.info(
                "Feature '{}' is skipped because CrossTie replaces the same part (ScriptUtil.doScript)",
                feature.key);
            return false;
        }
        if (feature == Feature.LIGHT_SKIP && isCrossTiePresent()) {
            ProjectXenon.LOG.info(
                "Feature '{}' is skipped because CrossTie replaces the same part (NGTRenderHelper.renderCustomModelEveryParts)",
                feature.key);
            return false;
        }
        if (feature == Feature.TRANSLUCENT_SKIP && isCrossTiePresent()) {
            ProjectXenon.LOG.info(
                "Feature '{}' is skipped because CrossTie replaces the same part (NGTRenderHelper.renderCustomModelEveryParts)",
                feature.key);
            return false;
        }
        if (feature == Feature.SKIP_INIT_COPY && !XenonConfig.get()
            .isEnabled(Feature.FIX_MODEL_INIT_RACE)) {
            ProjectXenon.LOG.info("Feature '{}' is skipped because fix_model_init_race is off", feature.key);
            return false;
        }
        return true;
    }

    /** CrossTieが入っているか（CrossTieのMixin設定ファイルがクラスパスにあるか）で判断する */
    static boolean isCrossTiePresent() {
        return Launch.classLoader.getResource("mixins.crosstie.json") != null;
    }

    @Override
    public void onMixinConfigQueued(String mixinConfig) {
        ProjectXenon.LOG.info("Queued mixin config {}", mixinConfig);
        QUEUED.add(mixinConfig);
    }

    /** 実際に読み込まれた機能か（設定でオンでも、CrossTieなどで止めたものはfalse） */
    public static boolean isQueued(Feature feature) {
        if (feature.mixinConfig == null) return XenonConfig.get()
            .isEnabled(feature);
        return QUEUED.contains(feature.mixinConfig);
    }
}
