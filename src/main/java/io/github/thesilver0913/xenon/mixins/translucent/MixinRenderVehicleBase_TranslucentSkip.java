package io.github.thesilver0913.xenon.mixins.translucent;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.translucent.TranslucentFaces;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;
import jp.ngt.rtm.entity.vehicle.RenderVehicleBase;
import jp.ngt.rtm.modelpack.modelset.ModelSetVehicleBaseClient;

/**
 * B4：車両の半透明の段の本体の描画（glAlphaFunc(GL_LESS, 1.0) のもとでの renderBody(…, 1, …)）の間だけ印を付ける。
 * 印がある間だけ、部品は半透明の段用の表示リストを使う。
 */
@Mixin(value = RenderVehicleBase.class, remap = false)
public abstract class MixinRenderVehicleBase_TranslucentSkip {

    @WrapOperation(
        method = "renderVehicleMain",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/entity/vehicle/RenderVehicleBase;renderBody(Ljp/ngt/rtm/entity/vehicle/EntityVehicleBase;Ljp/ngt/rtm/modelpack/modelset/ModelSetVehicleBaseClient;IF)V"))
    private void xenon$markTranslucentPass(RenderVehicleBase self, EntityVehicleBase vehicle,
        ModelSetVehicleBaseClient modelSet, int pass, float partialTick, Operation<Void> original) {
        if (pass != 1) {
            original.call(self, vehicle, modelSet, pass, partialTick);
            return;
        }
        TranslucentFaces.translucentPass = true;
        try {
            original.call(self, vehicle, modelSet, pass, partialTick);
        } finally {
            TranslucentFaces.translucentPass = false;
        }
    }
}
