package io.github.thesilver0913.xenon.mixins.lightskip;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.translucent.LightFaces;
import io.github.thesilver0913.xenon.translucent.TranslucentFaces;
import jp.ngt.ngtlib.renderer.IRenderer;
import jp.ngt.ngtlib.renderer.NGTRenderHelper;
import jp.ngt.ngtlib.renderer.model.Face;

/** B3：発光の段用の表示リストを作る間だけ、発光用のテクスチャの透明な画素にしか触れない面を飛ばす */
@Mixin(value = NGTRenderHelper.class, remap = false)
public abstract class MixinNGTRenderHelper_LightSkip {

    /** renderCustomModelEveryParts の、面を1つずつ加える部分（ラムダ） */
    @WrapOperation(
        method = "lambda$null$3",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/ngtlib/renderer/NGTRenderHelper;addFace(Ljp/ngt/ngtlib/renderer/model/Face;Ljp/ngt/ngtlib/renderer/IRenderer;Z)V"))
    private static void xenon$filterLightFace(Face face, IRenderer renderer, boolean smoothing,
        Operation<Void> original) {
        TranslucentFaces.Mask mask = LightFaces.compileFilter;
        if (mask != null && !TranslucentFaces.keep(face, mask)) return;
        original.call(face, renderer, smoothing);
    }
}
