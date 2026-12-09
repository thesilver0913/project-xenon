package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import io.github.thesilver0913.xenon.profile.LoadProfiler.Section;
import jp.ngt.ngtlib.renderer.model.IModelNGT;
import jp.ngt.rtm.modelpack.ModelPackManager;
import jp.ngt.rtm.modelpack.cfg.ModelConfig;

/** モデルファイルの読み込み時間を記録する（クライアントだけにあるメソッド）。処理は変えない。 */
@Mixin(value = ModelPackManager.class, remap = false)
public abstract class MixinModelPackManagerClient_Profile {

    @Inject(method = "loadModelDirect", at = @At("HEAD"))
    private void xenon$modelBegin(String modelName, int drawMode, ModelConfig cfg,
        CallbackInfoReturnable<IModelNGT> cir) {
        LoadProfiler.begin(Section.MODEL_LOAD);
    }

    @Inject(method = "loadModelDirect", at = @At("RETURN"))
    private void xenon$modelEnd(String modelName, int drawMode, ModelConfig cfg,
        CallbackInfoReturnable<IModelNGT> cir) {
        LoadProfiler.end(Section.MODEL_LOAD);
    }
}
