package io.github.thesilver0913.xenon.loader;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.launchwrapper.Launch;

import io.github.thesilver0913.xenon.ProjectXenon;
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

    @Override
    public List<String> getMixinConfigs() {
        List<String> configs = new ArrayList<>();
        for (Feature feature : Feature.values()) {
            configs.add(feature.mixinConfig);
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
        if (feature == Feature.SCRIPT_CACHE && isCrossTiePresent()) {
            ProjectXenon.LOG.info(
                "Feature '{}' is skipped because CrossTie replaces the same part (ScriptUtil.doScript)",
                feature.key);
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
    }
}
