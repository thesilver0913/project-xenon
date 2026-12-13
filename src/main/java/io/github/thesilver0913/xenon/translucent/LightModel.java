package io.github.thesilver0913.xenon.translucent;

/** B3：ModelObject に付け加える問い合わせ（MixinModelObject_LightSkip が実装する） */
public interface LightModel {

    /** 描画スクリプトが面の振り分けの前提を崩さないか */
    boolean xenon$lightSafe();
}
