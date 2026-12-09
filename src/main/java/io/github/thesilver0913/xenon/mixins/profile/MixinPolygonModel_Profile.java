package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import io.github.thesilver0913.xenon.profile.LoadProfiler.Section;
import jp.ngt.ngtlib.renderer.model.PolygonModel;

/** PolygonModel.deepCopy の時間を測る（A9の調査用）。処理は変えない。 */
@Mixin(value = PolygonModel.class, remap = false)
public abstract class MixinPolygonModel_Profile {

    @Inject(method = "deepCopy", at = @At("HEAD"))
    private void xenon$begin(CallbackInfoReturnable<?> cir) {
        LoadProfiler.begin(Section.DEEP_COPY);
    }

    @Inject(method = "deepCopy", at = @At("RETURN"))
    private void xenon$end(CallbackInfoReturnable<?> cir) {
        LoadProfiler.end(Section.DEEP_COPY);
    }
}
