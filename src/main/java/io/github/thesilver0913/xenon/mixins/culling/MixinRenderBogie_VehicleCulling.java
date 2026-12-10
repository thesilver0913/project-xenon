package io.github.thesilver0913.xenon.mixins.culling;

import net.minecraft.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.culling.VehicleCulling;
import jp.ngt.rtm.entity.train.EntityBogie;
import jp.ngt.rtm.entity.train.EntityTrainBase;
import jp.ngt.rtm.entity.train.RenderBogie;
import jp.ngt.rtm.modelpack.modelset.ModelSetTrainClient;

/** 視錐台の外の台車を描かない（{@link VehicleCulling}） */
@Mixin(value = RenderBogie.class, remap = false)
public abstract class MixinRenderBogie_VehicleCulling {

    @Inject(
        method = { "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V",
            "doRender(Lnet/minecraft/entity/Entity;DDDFF)V" },
        at = @At("HEAD"),
        cancellable = true,
        require = 1)
    private void xenon$cull(Entity entity, double x, double y, double z, float yaw, float partialTick,
        CallbackInfo ci) {
        if (VehicleCulling.camera == null || !(entity instanceof EntityBogie)) return;
        EntityBogie bogie = (EntityBogie) entity;
        EntityTrainBase train = bogie.getTrain();
        if (train == null || !(train.getModelSet() instanceof ModelSetTrainClient)) return;
        ModelSetTrainClient set = (ModelSetTrainClient) train.getModelSet();
        int index = bogie.getBogieId();
        if (set.isDummy() || set.bogieModels == null || index < 0 || index >= set.bogieModels.length) return;
        float r = VehicleCulling.bogieRadius(set.bogieModels[index]);
        if (VehicleCulling.isOutside(x, y, z, r)) ci.cancel();
    }
}
