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

    private final Map<Feature, Boolean> enabled = new EnumMap<>(Feature.class);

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

    public boolean isEnabled(Feature feature) {
        Boolean value = enabled.get(feature);
        return value != null ? value : feature.defaultEnabled;
    }
}
