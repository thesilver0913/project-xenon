package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.profile.RenderProfiler;
import jp.ngt.ngtlib.renderer.DisplayList;
import jp.ngt.rtm.render.Parts;
import jp.ngt.rtm.render.PartsRenderer;

/**
 * 部品の描画の回数と、部品の表示リストを呼ぶ回数・時間を数える（B2を決めるための計測）。処理は変えない。
 * <p>
 * 回数は、ほかの機能（B3・B4）が表示リストを差し替える前に数えたいので、先に当たるように優先度を下げる。
 */
@Mixin(value = Parts.class, remap = false, priority = 500)
public abstract class MixinParts_Profile {

    @Inject(method = "render", at = @At("HEAD"))
    private void xenon$countPartDraw(PartsRenderer<?, ?> renderer, CallbackInfo ci) {
        RenderProfiler.partDraws++;
    }

    @WrapOperation(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/ngtlib/renderer/GLHelper;callList(Ljp/ngt/ngtlib/renderer/DisplayList;)V"),
        require = 0)
    private void xenon$timeListCall(DisplayList list, Operation<Void> original) {
        long t = System.nanoTime();
        original.call(list);
        RenderProfiler.partList(System.nanoTime() - t);
    }
}
