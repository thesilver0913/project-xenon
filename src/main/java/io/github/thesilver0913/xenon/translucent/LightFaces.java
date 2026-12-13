package io.github.thesilver0913.xenon.translucent;

import net.minecraft.util.ResourceLocation;

/**
 * B3（{@code light_skip}）：車両の発光の段で、光らない面を省く。
 * <p>
 * KaizPatchXは車両の発光の段（{@code RenderVehicleBase.renderLight}）で、灯火の状態ごとに（最大3回）、
 * 材質の発光用のテクスチャを付けて車体をまるごと描き直す。そのときの透明度の判定は「0.1より大きい」、色の透明度は0.8なので、
 * 発光用のテクスチャの透明度0の画素は、色も奥行きも書かない。テクスチャ座標の範囲（外側に1画素の余裕）の画素が
 * すべて透明度0の面は、この段では何も描かないので、省いても画面は変わらない。面の判定は B4（{@link TranslucentFaces}）と同じ表で行う。
 */
public final class LightFaces {

    /** 車両の発光の段（renderLight の中の renderBody）を描いている間だけ true。描画スレッドだけで使う */
    public static boolean lightPass;
    /** TextureManager.bindTexture で最後に付けたテクスチャ */
    public static ResourceLocation boundTexture;
    /** 表示リストを作る間だけ設定する、面の振り分け */
    public static TranslucentFaces.Mask compileFilter;

    private LightFaces() {}
}
