package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import io.github.thesilver0913.xenon.profile.LoadProfiler.Section;
import jp.ngt.ngtlib.renderer.model.GroupObject;

/** GroupObject.calcVertexNormals の時間を測る（A9の調査用）。処理は変えない。 */
@Mixin(value = GroupObject.class, remap = false)
public abstract class MixinGroupObject_Profile {

    @Inject(method = "calcVertexNormals", at = @At("HEAD"))
    private void xenon$begin(CallbackInfo ci) {
        LoadProfiler.begin(Section.NORMALS);
    }

    @Inject(method = "calcVertexNormals", at = @At("RETURN"))
    private void xenon$end(CallbackInfo ci) {
        LoadProfiler.end(Section.NORMALS);
    }
}
