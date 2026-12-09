package io.github.thesilver0913.xenon.mixins.copyskip;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.config.XenonConfig;
import io.github.thesilver0913.xenon.model.SkipInitCopyStats;
import io.github.thesilver0913.xenon.script.ScriptModelAccess;
import jp.kaiz.kaizpatch.fixrtm.model.CachedModelUtil;
import jp.ngt.ngtlib.renderer.model.IModelNGT;
import jp.ngt.rtm.modelpack.ModelPackManager;
import jp.ngt.rtm.modelpack.cfg.ModelConfig.ModelSource;
import jp.ngt.rtm.modelpack.modelset.ModelSetBase;
import jp.ngt.rtm.render.ModelObject;

/**
 * A9b：描画スクリプトがモデルに触れないとき（{@link ScriptModelAccess}）、init() の前のモデルの複製と、
 * 前後の署名の計算を省く。複製しなかった場合も、KaizPatchXの「形が変わらなかったとき」と同じ道（共有モデルを使い、中身を外す）を通る。
 * <p>
 * 確認モード（settings.verify_skip_init_copy）では複製を省かず、省けると判断したスクリプトで実際に形が変わったら警告を出す。
 */
@Mixin(value = ModelObject.class, remap = false)
public abstract class MixinModelObject_SkipInitCopy {

    /** この ModelObject で複製を省いたか */
    @Unique
    private boolean xenon$skipCopy;
    /** 確認モードで「省ける」と判断したか */
    @Unique
    private boolean xenon$predictedUntouched;

    @WrapOperation(
        method = "<init>(Ljp/ngt/rtm/modelpack/cfg/ModelConfig$ModelSource;Ljp/ngt/rtm/modelpack/modelset/ModelSetBase;Ljp/ngt/rtm/render/PartsRenderer;[Ljava/lang/Object;)V",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/render/ModelObject;createInitModel(Ljava/lang/String;Ljp/ngt/rtm/modelpack/modelset/ModelSetBase;Ljp/ngt/ngtlib/renderer/model/IModelNGT;)Ljp/ngt/ngtlib/renderer/model/IModelNGT;"))
    private IModelNGT xenon$maybeSkipCopy(ModelObject self, String filePath, ModelSetBase modelSet,
        IModelNGT sharedModel, Operation<IModelNGT> original, @Local(argsOnly = true) ModelSource source) {
        // KaizPatchXが「形が変わらなければ共有モデルに戻す」扱いをするモデルだけが対象
        boolean untouched = CachedModelUtil.supportsIsolatedInitCopy(sharedModel)
            && ScriptModelAccess.leavesModelUntouched(source.rendererPath, ModelPackManager.INSTANCE::getScript);
        if (XenonConfig.get()
            .verifySkipInitCopy()) {
            this.xenon$predictedUntouched = untouched;
            return original.call(self, filePath, modelSet, sharedModel);
        }
        if (untouched) {
            this.xenon$skipCopy = true;
            SkipInitCopyStats.SKIPPED.incrementAndGet();
            return sharedModel;
        }
        return original.call(self, filePath, modelSet, sharedModel);
    }

    @WrapOperation(
        method = "<init>(Ljp/ngt/rtm/modelpack/cfg/ModelConfig$ModelSource;Ljp/ngt/rtm/modelpack/modelset/ModelSetBase;Ljp/ngt/rtm/render/PartsRenderer;[Ljava/lang/Object;)V",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/render/ModelObject;createModelSignature(Ljp/ngt/ngtlib/renderer/model/IModelNGT;)J"))
    private long xenon$skipSignatureBefore(ModelObject self, IModelNGT model, Operation<Long> original) {
        return this.xenon$skipCopy ? 0L : original.call(self, model);
    }

    @WrapOperation(
        method = "finishScriptInit",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/render/ModelObject;createModelSignature(Ljp/ngt/ngtlib/renderer/model/IModelNGT;)J"))
    private long xenon$skipSignatureAfter(ModelObject self, IModelNGT model, Operation<Long> original) {
        return this.xenon$skipCopy ? 0L : original.call(self, model);
    }

    /** 確認モード：省けると判断したのに形が変わった（共有モデルに戻らなかった）ものを数える */
    @Inject(method = "finishScriptInit", at = @At("RETURN"))
    private void xenon$verify(String filePath, String rendererPath, IModelNGT sharedModel, long signatureBefore,
        CallbackInfo ci) {
        if (!this.xenon$predictedUntouched) return;
        SkipInitCopyStats.VERIFIED.incrementAndGet();
        if (((ModelObject) (Object) this).model != sharedModel) {
            SkipInitCopyStats.MISSES.incrementAndGet();
            ProjectXenon.LOG.warn(
                "[skip_init_copy] verify: script {} changed model {} although it looked untouched",
                rendererPath,
                filePath);
        }
    }
}
