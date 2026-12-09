package io.github.thesilver0913.xenon.config;

/**
 * 設定で個別に切れる機能の一覧。
 * 1つの機能が1つのMixin設定ファイルを持ち、機能を切るとその設定ファイルごと読み込まない（docs/spec.md「差し替え点の選び方」）。
 */
public enum Feature {

    /** 段階0の動作確認用。KaizPatchXの初期化（RTMCore.preInit）でログを1行出すだけ。 */
    PROBE("probe", "mixins.projectxenon.probe.json", true,
        "Stage 0 check: logs one line when KaizPatchX (RTMCore.preInit) initializes. No gameplay effect."),

    /**
     * A3 スクリプトの事前コンパイル。共有のNashornエンジンを1つだけ作り、同じスクリプトは1回だけコンパイルして使い回す。
     * CrossTieが入っているときは、CrossTieが同じ所を置き換えるので読み込まない。
     */
    SCRIPT_CACHE("script_cache", "mixins.projectxenon.script.json", true,
        "A3: compile each RTM script once and reuse it, sharing one script engine (faster pack loading, less memory).\n"
            + "Skipped automatically when CrossTie is installed."),

    /**
     * A9 頂点法線の計算を速くする。モデルの複製（描画スクリプトの init() の前）と、キャッシュがないときの解析で効く。
     * 計算の結果は変わらない。
     */
    FAST_NORMALS("fast_normals", "mixins.projectxenon.normals.json", true,
        "A9: speed up vertex normal calculation of RTM models (used when copying a model for script init\n"
            + "and when parsing a model without cache). The result is the same."),

    /** 計測用。パックの読み込みの内訳と、ゲーム中のフレーム時間・RTMの描画時間をログに出す。挙動は変えない。 */
    PROFILE("profile", "mixins.projectxenon.profile.json", false,
        "Measurement: logs RTM model pack loading time and, in game, frame time and RTM render time every 10 s (prefix [profile]). No gameplay effect.");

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
