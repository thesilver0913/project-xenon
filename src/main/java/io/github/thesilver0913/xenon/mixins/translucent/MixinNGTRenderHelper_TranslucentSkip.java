package io.github.thesilver0913.xenon.mixins.translucent;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.translucent.TranslucentFaces;
import jp.ngt.ngtlib.renderer.IRenderer;
import jp.ngt.ngtlib.renderer.NGTRenderHelper;
import jp.ngt.ngtlib.renderer.model.Face;

/** B4：半透明の段用の表示リストを作る間だけ、不透明な画素にしか触れない面を飛ばす */
@Mixin(value = NGTRenderHelper.class, remap = false)
public abstract class MixinNGTRenderHelper_TranslucentSkip {

    /** renderCustomModelEveryParts の、面を1つずつ加える部分（ラムダ） */
    @WrapOperation(
        method = "lambda$null$3",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/ngtlib/renderer/NGTRenderHelper;addFace(Ljp/ngt/ngtlib/renderer/model/Face;Ljp/ngt/ngtlib/renderer/IRenderer;Z)V"))
    private static void xenon$filterFace(Face face, IRenderer renderer, boolean smoothing, Operation<Void> original) {
        TranslucentFaces.Mask mask = TranslucentFaces.compileFilter;
        if (mask != null && !TranslucentFaces.keep(face, mask)) return;
        original.call(face, renderer, smoothing);
    }
}
