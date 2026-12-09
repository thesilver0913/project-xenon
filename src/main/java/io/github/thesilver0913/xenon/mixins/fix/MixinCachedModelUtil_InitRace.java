package io.github.thesilver0913.xenon.mixins.fix;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import jp.kaiz.kaizpatch.fixrtm.model.CachedModelUtil;
import jp.ngt.ngtlib.renderer.model.IModelNGT;

/** C2：共有モデルを外す処理を、レンダラーの準備と同じ鍵の排他の中で行う（{@link MixinModelObject_InitRace}）。 */
@Mixin(value = CachedModelUtil.class, remap = false)
public abstract class MixinCachedModelUtil_InitRace {

    @WrapMethod(method = "compact")
    private static void xenon$compactUnderModelLock(IModelNGT model, Operation<Void> original) {
        if (model == null) {
            original.call(model);
            return;
        }
        synchronized (model) {
            original.call(model);
        }
    }
}
