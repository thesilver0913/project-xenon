package io.github.thesilver0913.xenon.replay;

/** B1：ModelObject に付け加える問い合わせ（MixinModelObject_ScriptReplay が実装する） */
public interface ReplayModel {

    /** 描画スクリプトを記録して再生してよいか（{@link ScriptReplay#isSafeScript}） */
    boolean xenon$replaySafe();
}
