package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import io.github.thesilver0913.xenon.profile.LoadProfiler.Section;
import jp.ngt.rtm.render.ModelObject;

/** ModelObjectの準備（コンストラクタの中で呼ばれるprivateメソッド）の内訳を測る。処理は変えない。 */
@Mixin(value = ModelObject.class, remap = false)
public abstract class MixinModelObject_Profile {

    @Inject(method = "getPartsRenderer", at = @At("HEAD"))
    private void xenon$rendererBegin(CallbackInfoReturnable<?> cir) {
        LoadProfiler.begin(Section.RENDERER_CREATE);
    }

    @Inject(method = "getPartsRenderer", at = @At("RETURN"))
    private void xenon$rendererEnd(CallbackInfoReturnable<?> cir) {
        LoadProfiler.end(Section.RENDERER_CREATE);
    }

    @Inject(method = "createInitModel", at = @At("HEAD"))
    private void xenon$copyBegin(CallbackInfoReturnable<?> cir) {
        LoadProfiler.begin(Section.MODEL_COPY);
    }

    @Inject(method = "createInitModel", at = @At("RETURN"))
    private void xenon$copyEnd(CallbackInfoReturnable<?> cir) {
        LoadProfiler.end(Section.MODEL_COPY);
    }

    @Inject(method = "finishScriptInit", at = @At("HEAD"))
    private void xenon$finishBegin(CallbackInfo ci) {
        LoadProfiler.begin(Section.FINISH_INIT);
    }

    @Inject(method = "finishScriptInit", at = @At("RETURN"))
    private void xenon$finishEnd(CallbackInfo ci) {
        LoadProfiler.end(Section.FINISH_INIT);
    }

    @Inject(method = "createModelSignature", at = @At("HEAD"))
    private void xenon$signatureBegin(CallbackInfoReturnable<Long> cir) {
        LoadProfiler.begin(Section.MODEL_SIGNATURE);
    }

    @Inject(method = "createModelSignature", at = @At("RETURN"))
    private void xenon$signatureEnd(CallbackInfoReturnable<Long> cir) {
        LoadProfiler.end(Section.MODEL_SIGNATURE);
    }
}
