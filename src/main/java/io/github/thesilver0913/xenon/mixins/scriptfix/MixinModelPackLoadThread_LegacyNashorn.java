package io.github.thesilver0913.xenon.mixins.scriptfix;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import io.github.thesilver0913.xenon.script.LegacyNashorn;
import jp.ngt.rtm.modelpack.ModelPackLoadThread;

/** パックの読み込み（loadModelFromConfig）の間だけ、古いNashornでのスクリプトの1本ずつの実行を有効にする。 */
@Mixin(value = ModelPackLoadThread.class, remap = false)
public abstract class MixinModelPackLoadThread_LegacyNashorn {

    @WrapMethod(method = "loadModelFromConfig")
    private void xenon$markPackLoading(Operation<Void> original) {
        LegacyNashorn.setPackLoading(true);
        try {
            original.call();
        } finally {
            LegacyNashorn.setPackLoading(false);
        }
    }
}
