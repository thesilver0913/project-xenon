package io.github.thesilver0913.xenon.translucent;

/** B4：ModelObject に付け加える問い合わせ（MixinModelObject_TranslucentSkip が実装する） */
public interface TranslucentModel {

    /** 描画スクリプトが面の振り分けの前提を崩さないか */
    boolean xenon$alphaSafe();
}
