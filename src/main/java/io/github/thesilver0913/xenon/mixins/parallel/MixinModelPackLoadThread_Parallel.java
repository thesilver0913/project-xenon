package io.github.thesilver0913.xenon.mixins.parallel;

import java.util.concurrent.ExecutorService;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.config.Feature;
import io.github.thesilver0913.xenon.config.XenonConfig;
import io.github.thesilver0913.xenon.loader.XenonLateMixins;
import jp.ngt.rtm.modelpack.ModelPackLoadThread;

/**
 * A2：パック読み込みのスレッド数を変える。
 * KaizPatchXは loadSpeed=2（既定）のときだけ Executors.newFixedThreadPool(コア数÷3) を使う。その引数だけを差し替える。
 * loadSpeed=1（1本）と3（全コア）は利用者が選んだものなので触らない。
 */
@Mixin(value = ModelPackLoadThread.class, remap = false)
public abstract class MixinModelPackLoadThread_Parallel {

    @WrapOperation(
        method = "loadModelFromConfig",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/concurrent/Executors;newFixedThreadPool(I)Ljava/util/concurrent/ExecutorService;"))
    private ExecutorService xenon$moreThreads(int rtmThreads, Operation<ExecutorService> original) {
        if (!XenonLateMixins.isQueued(Feature.FIX_MODEL_INIT_RACE)) {
            ProjectXenon.LOG.warn(
                "[parallel_load] fix_model_init_race is off; keeping RTM's thread count ({}) to avoid invisible models",
                rtmThreads);
            return original.call(rtmThreads);
        }
        int threads = XenonConfig.get()
            .loadThreads();
        ProjectXenon.LOG
            .info("[parallel_load] Loading model packs with {} threads (RTM default: {})", threads, rtmThreads);
        return original.call(threads);
    }
}
