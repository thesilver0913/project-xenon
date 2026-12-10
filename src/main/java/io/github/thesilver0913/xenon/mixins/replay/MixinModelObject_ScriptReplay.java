package io.github.thesilver0913.xenon.mixins.replay;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.replay.ReplayModel;
import io.github.thesilver0913.xenon.replay.ScriptReplay;
import jp.ngt.rtm.modelpack.ModelPackManager;
import jp.ngt.rtm.modelpack.cfg.ModelConfig.ModelSource;
import jp.ngt.rtm.modelpack.modelset.ModelSetBase;
import jp.ngt.rtm.render.ModelObject;
import jp.ngt.rtm.render.PartsRenderer;

/** B1：モデルごとに、描画スクリプトを記録して再生してよいかを本文の名前で判断して覚える */
@Mixin(value = ModelObject.class, remap = false)
public abstract class MixinModelObject_ScriptReplay implements ReplayModel {

    @Unique
    private boolean xenon$replaySafe;

    @Inject(
        method = "<init>(Ljp/ngt/rtm/modelpack/cfg/ModelConfig$ModelSource;Ljp/ngt/rtm/modelpack/modelset/ModelSetBase;Ljp/ngt/rtm/render/PartsRenderer;[Ljava/lang/Object;)V",
        at = @At("RETURN"))
    private void xenon$checkScript(ModelSource source, ModelSetBase modelSet, PartsRenderer renderer, Object[] args,
        CallbackInfo ci) {
        if (source == null) return;
        String path = source.rendererPath;
        String text = null;
        if (path != null && !path.isEmpty()) {
            try {
                text = ModelPackManager.INSTANCE.getScript(path);
            } catch (RuntimeException e) {
                return;
            }
        }
        this.xenon$replaySafe = ScriptReplay.isSafeScript(path == null || path.isEmpty() ? null : path, text);
    }

    @Override
    public boolean xenon$replaySafe() {
        return this.xenon$replaySafe;
    }
}
