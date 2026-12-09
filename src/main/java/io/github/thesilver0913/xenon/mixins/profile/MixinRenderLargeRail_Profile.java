package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.profile.RenderProfiler;
import jp.ngt.rtm.rail.RenderLargeRail;

/** レール1本の描画時間を測る。Minecraftのメソッド名を避け、KaizPatchXのprivateメソッドに入れる。処理は変えない。 */
@Mixin(value = RenderLargeRail.class, remap = false)
public abstract class MixinRenderLargeRail_Profile {

    @Inject(method = "renderTileEntityLargeRail", at = @At("HEAD"))
    private void xenon$railBegin(CallbackInfo ci) {
        RenderProfiler.railBegin();
    }

    @Inject(method = "renderTileEntityLargeRail", at = @At("RETURN"))
    private void xenon$railEnd(CallbackInfo ci) {
        RenderProfiler.railEnd();
    }
}
