package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.profile.RenderProfiler;
import jp.ngt.rtm.entity.vehicle.RenderVehicleBase;

/** 車両1両の描画時間を測る。処理は変えない。 */
@Mixin(value = RenderVehicleBase.class, remap = false)
public abstract class MixinRenderVehicleBase_Profile {

    @Inject(method = "renderVehicleBase", at = @At("HEAD"))
    private void xenon$vehicleBegin(CallbackInfo ci) {
        RenderProfiler.vehicleBegin();
    }

    @Inject(method = "renderVehicleBase", at = @At("RETURN"))
    private void xenon$vehicleEnd(CallbackInfo ci) {
        RenderProfiler.vehicleEnd();
    }
}
