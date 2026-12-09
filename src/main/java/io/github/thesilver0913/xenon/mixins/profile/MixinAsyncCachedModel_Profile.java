package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import io.github.thesilver0913.xenon.profile.LoadProfiler.Section;

/** fixRTMのキャッシュからモデルの中身を復元する時間を測る（A9の調査用）。処理は変えない。 */
@Mixin(targets = "jp.kaiz.kaizpatch.fixrtm.model.CachedPolygonModel$AsyncCachedModel", remap = false)
public abstract class MixinAsyncCachedModel_Profile {

    @Inject(method = "ensureLoadedForSharedUse", at = @At("HEAD"))
    private void xenon$begin(CallbackInfo ci) {
        LoadProfiler.begin(Section.CACHE_RESTORE);
    }

    @Inject(method = "ensureLoadedForSharedUse", at = @At("RETURN"))
    private void xenon$end(CallbackInfo ci) {
        LoadProfiler.end(Section.CACHE_RESTORE);
    }
}
