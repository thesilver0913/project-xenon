package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import io.github.thesilver0913.xenon.profile.LoadProfiler.Section;
import jp.ngt.rtm.modelpack.ModelPackManager;

/** モデルセット1件の登録時間を記録する（サーバー・クライアント共通）。処理は変えない。 */
@Mixin(value = ModelPackManager.class, remap = false)
public abstract class MixinModelPackManager_Profile {

    @Inject(method = "registerModelset", at = @At("HEAD"))
    private void xenon$registerBegin(String type, String json, CallbackInfoReturnable<String> cir) {
        LoadProfiler.begin(Section.REGISTER);
    }

    @Inject(method = "registerModelset", at = @At("RETURN"))
    private void xenon$registerEnd(String type, String json, CallbackInfoReturnable<String> cir) {
        LoadProfiler.end(Section.REGISTER);
    }
}
