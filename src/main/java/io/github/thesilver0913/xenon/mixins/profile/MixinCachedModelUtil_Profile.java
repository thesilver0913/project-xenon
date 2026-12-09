package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import io.github.thesilver0913.xenon.profile.LoadProfiler.Section;
import jp.kaiz.kaizpatch.fixrtm.model.CachedModelUtil;

/** 共有モデルの詰め直しの時間を測る。処理は変えない。 */
@Mixin(value = CachedModelUtil.class, remap = false)
public abstract class MixinCachedModelUtil_Profile {

    @Inject(method = "compact", at = @At("HEAD"))
    private static void xenon$compactBegin(CallbackInfo ci) {
        LoadProfiler.begin(Section.COMPACT);
    }

    @Inject(method = "compact", at = @At("RETURN"))
    private static void xenon$compactEnd(CallbackInfo ci) {
        LoadProfiler.end(Section.COMPACT);
    }
}
