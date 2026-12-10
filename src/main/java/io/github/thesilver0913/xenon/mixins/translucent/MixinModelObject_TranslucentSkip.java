package io.github.thesilver0913.xenon.mixins.translucent;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.translucent.ScriptAlphaSafety;
import io.github.thesilver0913.xenon.translucent.TranslucentModel;
import jp.ngt.rtm.modelpack.ModelPackManager;
import jp.ngt.rtm.modelpack.cfg.ModelConfig.ModelSource;
import jp.ngt.rtm.modelpack.modelset.ModelSetBase;
import jp.ngt.rtm.render.ModelObject;
import jp.ngt.rtm.render.PartsRenderer;

/** B4：モデルごとに、描画スクリプトが面の振り分けの前提を崩さないか（{@link ScriptAlphaSafety}）を覚えておく */
@Mixin(value = ModelObject.class, remap = false)
public abstract class MixinModelObject_TranslucentSkip implements TranslucentModel {

    @Unique
    private boolean xenon$alphaSafe;

    @Inject(
        method = "<init>(Ljp/ngt/rtm/modelpack/cfg/ModelConfig$ModelSource;Ljp/ngt/rtm/modelpack/modelset/ModelSetBase;Ljp/ngt/rtm/render/PartsRenderer;[Ljava/lang/Object;)V",
        at = @At("RETURN"))
    private void xenon$checkScript(ModelSource source, ModelSetBase modelSet, PartsRenderer renderer, Object[] args,
        CallbackInfo ci) {
        this.xenon$alphaSafe = source != null
            && ScriptAlphaSafety.isSafe(source.rendererPath, ModelPackManager.INSTANCE::getScript);
    }

    @Override
    public boolean xenon$alphaSafe() {
        return this.xenon$alphaSafe;
    }
}
