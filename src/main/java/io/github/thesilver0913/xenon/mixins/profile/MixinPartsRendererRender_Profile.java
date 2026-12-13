package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.profile.RenderProfiler;
import jp.ngt.rtm.render.PartsRenderer;
import jp.ngt.rtm.render.RenderPass;

/** 描画スクリプトの render() の呼び出し回数、マウス選択用の描画の回数、描いた形式の数を数える。処理は変えない。 */
@Mixin(value = PartsRenderer.class, remap = false)
public abstract class MixinPartsRendererRender_Profile {

    @Inject(method = "render", at = @At("HEAD"))
    private void xenon$countRender(Object target, int pass, float partialTick, CallbackInfo ci) {
        RenderProfiler.scriptRender(this, pass == RenderPass.PICK.id);
    }
}
