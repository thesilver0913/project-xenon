package io.github.thesilver0913.xenon.mixins.lightskip;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.translucent.LightModel;
import io.github.thesilver0913.xenon.translucent.ScriptAlphaSafety;
import jp.ngt.rtm.modelpack.ModelPackManager;
import jp.ngt.rtm.modelpack.cfg.ModelConfig.ModelSource;
import jp.ngt.rtm.modelpack.modelset.ModelSetBase;
import jp.ngt.rtm.render.ModelObject;
import jp.ngt.rtm.render.PartsRenderer;

/**
 * B3：モデルごとに、描画スクリプトが面の振り分けの前提（透明度の判定、テクスチャの付け方と合成のしかた）を崩さないかを覚えておく。
 * 判定は B4 と同じ（{@link ScriptAlphaSafety}）
 */
@Mixin(value = ModelObject.class, remap = false)
public abstract class MixinModelObject_LightSkip implements LightModel {

    @Unique
    private boolean xenon$lightSafe;

    @Inject(
        method = "<init>(Ljp/ngt/rtm/modelpack/cfg/ModelConfig$ModelSource;Ljp/ngt/rtm/modelpack/modelset/ModelSetBase;Ljp/ngt/rtm/render/PartsRenderer;[Ljava/lang/Object;)V",
        at = @At("RETURN"))
    private void xenon$checkLightScript(ModelSource source, ModelSetBase modelSet, PartsRenderer renderer,
        Object[] args, CallbackInfo ci) {
        this.xenon$lightSafe = source != null
            && ScriptAlphaSafety.isSafe(source.rendererPath, ModelPackManager.INSTANCE::getScript);
    }

    @Override
    public boolean xenon$lightSafe() {
        return this.xenon$lightSafe;
    }
}
