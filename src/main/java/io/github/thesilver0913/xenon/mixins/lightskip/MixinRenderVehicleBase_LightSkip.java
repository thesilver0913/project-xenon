package io.github.thesilver0913.xenon.mixins.lightskip;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.translucent.LightFaces;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;
import jp.ngt.rtm.entity.vehicle.RenderVehicleBase;
import jp.ngt.rtm.modelpack.modelset.ModelSetVehicleBaseClient;

/** B3：車両の発光の段（renderLight の中の renderBody(…, 2〜4, …)）の間だけ印を付ける */
@Mixin(value = RenderVehicleBase.class, remap = false)
public abstract class MixinRenderVehicleBase_LightSkip {

    @WrapOperation(
        method = "renderLight",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/entity/vehicle/RenderVehicleBase;renderBody(Ljp/ngt/rtm/entity/vehicle/EntityVehicleBase;Ljp/ngt/rtm/modelpack/modelset/ModelSetVehicleBaseClient;IF)V"))
    private void xenon$markLightPass(RenderVehicleBase self, EntityVehicleBase vehicle,
        ModelSetVehicleBaseClient modelSet, int pass, float partialTick, Operation<Void> original) {
        LightFaces.lightPass = true;
        try {
            original.call(self, vehicle, modelSet, pass, partialTick);
        } finally {
            LightFaces.lightPass = false;
        }
    }
}
