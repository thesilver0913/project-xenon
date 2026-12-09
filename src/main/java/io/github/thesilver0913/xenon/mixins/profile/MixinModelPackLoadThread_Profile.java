package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import jp.ngt.rtm.modelpack.ModelPackLoadThread;

/** パック読み込みスレッド全体の開始と終了を記録する。処理は変えない。 */
@Mixin(value = ModelPackLoadThread.class, remap = false)
public abstract class MixinModelPackLoadThread_Profile {

    @Inject(method = "loadModelFromConfig", at = @At("HEAD"))
    private void xenon$profileStart(CallbackInfo ci) {
        LoadProfiler.loadThreadStarted();
    }

    @Inject(method = "loadModelFromConfig", at = @At("RETURN"))
    private void xenon$profileFinish(CallbackInfo ci) {
        LoadProfiler.loadThreadFinished();
    }
}
