package io.github.thesilver0913.xenon.config;

/**
 * 設定で個別に切れる機能の一覧。
 * 1つの機能が1つのMixin設定ファイルを持ち、機能を切るとその設定ファイルごと読み込まない（docs/spec.md「差し替え点の選び方」）。
 */
public enum Feature {

    /** 段階0の動作確認用。KaizPatchXの初期化（RTMCore.preInit）でログを1行出すだけ。 */
    PROBE("probe", "mixins.projectxenon.probe.json", true,
        "Stage 0 check: logs one line when KaizPatchX (RTMCore.preInit) initializes. No gameplay effect.");

    /** cfgファイルでの項目名 */
    public final String key;
    /** この機能のMixin設定ファイル（src/main/resources直下） */
    public final String mixinConfig;
    public final boolean defaultEnabled;
    /** cfgファイルに書く説明。cfgは利用者が開くので英語にする */
    public final String comment;

    Feature(String key, String mixinConfig, boolean defaultEnabled, String comment) {
        this.key = key;
        this.mixinConfig = mixinConfig;
        this.defaultEnabled = defaultEnabled;
        this.comment = comment;
    }

    /** Mixin設定ファイル名から機能を引く。見つからなければnull。 */
    public static Feature byMixinConfig(String mixinConfig) {
        for (Feature feature : values()) {
            if (feature.mixinConfig.equals(mixinConfig)) return feature;
        }
        return null;
    }
}
