package io.github.thesilver0913.xenon.mixins.fix;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import jp.kaiz.kaizpatch.fixrtm.model.CachedModelUtil;
import jp.ngt.ngtlib.renderer.model.IModelNGT;
import jp.ngt.rtm.modelpack.modelset.ModelSetBase;
import jp.ngt.rtm.render.ModelObject;
import jp.ngt.rtm.render.PartsRenderer;

/**
 * C2：複数スレッドでパックを読み込むと、共有モデルの部品が空になる不具合を直す。
 * <p>
 * KaizPatchXは、モデルを読み込むとき（ModelPackManager.loadModel）にキャッシュモデルの中身を読み戻し、
 * レンダラーの準備（PartsRenderer.init）が終わると中身をメモリから外す（CachedModelUtil.compact）。
 * 台車のように複数のモデルセットが同じモデルを使うと、あるスレッドが読み戻してから準備するまでの間に、
 * 別のスレッドが同じモデルを外してしまうことがある。すると BasicPartsRenderer などが空の部品一覧で準備され、
 * そのモデルはゲームを終えるまで表示されない。
 * <p>
 * ここでは、レンダラーの準備をモデルを鍵にした排他の中で行い、準備の直前に中身があることを確かめ直す。
 * 外す側（{@link MixinCachedModelUtil_InitRace}）も同じ鍵を取るので、準備の途中で外されることはない。
 * 1本のスレッドで読み込むときの結果は変わらない。
 */
@Mixin(value = ModelObject.class, remap = false)
public abstract class MixinModelObject_InitRace {

    @WrapOperation(
        method = "<init>(Ljp/ngt/rtm/modelpack/cfg/ModelConfig$ModelSource;Ljp/ngt/rtm/modelpack/modelset/ModelSetBase;Ljp/ngt/rtm/render/PartsRenderer;[Ljava/lang/Object;)V",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/render/PartsRenderer;init(Ljp/ngt/rtm/modelpack/modelset/ModelSetBase;Ljp/ngt/rtm/render/ModelObject;)V"))
    private void xenon$initUnderModelLock(PartsRenderer<?, ?> renderer, ModelSetBase modelSet, ModelObject modelObj,
        Operation<Void> original) {
        IModelNGT model = modelObj.model;
        if (model == null) {
            original.call(renderer, modelSet, modelObj);
            return;
        }
        synchronized (model) {
            // 共有のキャッシュモデルなら中身を読み戻す（すでにあれば何もしない）。スクリプト用の複製には何もしない
            CachedModelUtil.prepareSharedUse(model);
            original.call(renderer, modelSet, modelObj);
        }
    }
}
