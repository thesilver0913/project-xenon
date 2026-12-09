package io.github.thesilver0913.xenon.mixins.copyskip;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.model.SkipInitCopyStats;
import jp.ngt.rtm.modelpack.ModelPackLoadThread;

/** A9b：パックの読み込みが終わったら、複製を省いた件数をログに出す */
@Mixin(value = ModelPackLoadThread.class, remap = false)
public abstract class MixinModelPackLoadThread_SkipInitCopy {

    @Inject(method = "loadModelFromConfig", at = @At("RETURN"))
    private void xenon$logSkipped(CallbackInfo ci) {
        SkipInitCopyStats.log();
    }
}
