package io.github.thesilver0913.xenon.mixins.culling;

import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.culling.VehicleCulling;
import jp.ngt.rtm.entity.train.EntityTrainBase;
import jp.ngt.rtm.entity.train.util.TrainState.TrainStateType;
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
        VehicleCulling.Shape shape = VehicleCulling.vehicleShape(client, client.vehicleModel, client.getConfig());
        if (shape == null) return;
        EntityVehicleBase<?> v = (EntityVehicleBase<?>) entity;
        // 光の効果は列車の灯火が点いているときだけ描かれる（RenderVehicleBase.renderLightEffect）
        boolean lights = entity instanceof EntityTrainBase
            && ((EntityTrainBase) entity).getTrainStateData(TrainStateType.State_Light.id) > 0;
        // 向きは RenderVehicleBase.renderVehicleBase と同じ補間
        float rYaw = v.prevRotationYaw
            + MathHelper.wrapAngleTo180_float(v.rotationYaw - v.prevRotationYaw) * partialTick;
        float rPitch = v.prevRotationPitch + (v.rotationPitch - v.prevRotationPitch) * partialTick;
        float rRoll = v.prevRotationRoll + (v.rotationRoll - v.prevRotationRoll) * partialTick;
        if (VehicleCulling.isOutside(x, y, z, rYaw, rPitch, rRoll, lights ? shape.withLights : shape.body)) ci.cancel();
    }
}
