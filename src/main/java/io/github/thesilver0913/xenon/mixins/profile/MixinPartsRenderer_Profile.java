package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import io.github.thesilver0913.xenon.profile.LoadProfiler.Section;
import jp.ngt.rtm.modelpack.modelset.ModelSetBase;
import jp.ngt.rtm.render.ModelObject;
import jp.ngt.rtm.render.PartsRenderer;

/** 描画スクリプトの init() と部品の準備にかかる時間を記録する。処理は変えない。 */
@Mixin(value = PartsRenderer.class, remap = false)
public abstract class MixinPartsRenderer_Profile {

    @Inject(method = "init", at = @At("HEAD"))
    private void xenon$initBegin(ModelSetBase modelSet, ModelObject modelObject, CallbackInfo ci) {
        LoadProfiler.begin(Section.SCRIPT_INIT);
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void xenon$initEnd(ModelSetBase modelSet, ModelObject modelObject, CallbackInfo ci) {
        LoadProfiler.end(Section.SCRIPT_INIT);
    }
}
