package io.github.thesilver0913.xenon.mixins.culling;

import net.minecraft.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.culling.VehicleCulling;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;
import jp.ngt.rtm.entity.vehicle.RenderVehicleBase;
import jp.ngt.rtm.modelpack.modelset.ModelSetVehicleBase;
import jp.ngt.rtm.modelpack.modelset.ModelSetVehicleBaseClient;

/** 視錐台の外の車両を描かない（{@link VehicleCulling}）。開発環境ではMCPの名前、本番ではsrgの名前 */
@Mixin(value = RenderVehicleBase.class, remap = false)
public abstract class MixinRenderVehicleBase_VehicleCulling {

    @Inject(
        method = { "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V",
            "doRender(Lnet/minecraft/entity/Entity;DDDFF)V" },
        at = @At("HEAD"),
        cancellable = true,
        require = 1)
    private void xenon$cull(Entity entity, double x, double y, double z, float yaw, float partialTick,
        CallbackInfo ci) {
        if (VehicleCulling.camera == null || !(entity instanceof EntityVehicleBase)) return;
        ModelSetVehicleBase<?> set = ((EntityVehicleBase<?>) entity).getModelSet();
        if (!(set instanceof ModelSetVehicleBaseClient) || set.isDummy()) return;
        ModelSetVehicleBaseClient<?> client = (ModelSetVehicleBaseClient<?>) set;
        float r = VehicleCulling.vehicleRadius(client, client.vehicleModel, client.getConfig());
        if (VehicleCulling.isOutside(x, y, z, r)) ci.cancel();
    }
}
