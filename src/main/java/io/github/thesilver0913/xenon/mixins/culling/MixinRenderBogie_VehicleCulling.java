package io.github.thesilver0913.xenon.mixins.culling;

import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.culling.VehicleCulling;
import jp.ngt.ngtlib.math.Vec3;
import jp.ngt.rtm.entity.train.EntityBogie;
import jp.ngt.rtm.entity.train.EntityTrainBase;
import jp.ngt.rtm.entity.train.RenderBogie;
import jp.ngt.rtm.modelpack.cfg.TrainConfig;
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
        float[] box = VehicleCulling.bogieBox(set.bogieModels[index]);
        if (box == null) return;
        // 描画の位置は、台車のエンティティの位置ではなく、列車の位置と向きから求め直したもの（RenderBogie.renderBogie と同じ計算）
        if (!(set.getConfig() instanceof TrainConfig)) return;
        float[][] pos = ((TrainConfig) set.getConfig()).getBogiePos();
        if (pos == null || index >= pos.length || pos[index] == null || pos[index].length < 3) return;
        Vec3 off = new Vec3(pos[index][0], pos[index][1], pos[index][2])
            .rotateAroundX(
                train.prevRotationPitch
                    + MathHelper.wrapAngleTo180_float(train.rotationPitch - train.prevRotationPitch) * partialTick)
            .rotateAroundY(
                train.prevRotationYaw
                    + MathHelper.wrapAngleTo180_float(train.rotationYaw - train.prevRotationYaw) * partialTick);
        double rx = x - (bogie.lastTickPosX + (bogie.posX - bogie.lastTickPosX) * partialTick)
            + off.getX()
            + train.lastTickPosX
            + (train.posX - train.lastTickPosX) * partialTick;
        double ry = y - (bogie.lastTickPosY + (bogie.posY - bogie.lastTickPosY) * partialTick)
            + off.getY()
            + train.lastTickPosY
            + (train.posY - train.lastTickPosY) * partialTick;
        double rz = z - (bogie.lastTickPosZ + (bogie.posZ - bogie.lastTickPosZ) * partialTick)
            + off.getZ()
            + train.lastTickPosZ
            + (train.posZ - train.lastTickPosZ) * partialTick;
        float rYaw = bogie.prevRotationYaw
            + MathHelper.wrapAngleTo180_float(bogie.rotationYaw - bogie.prevRotationYaw) * partialTick;
        float rPitch = bogie.prevRotationPitch + (bogie.rotationPitch - bogie.prevRotationPitch) * partialTick;
        float rRoll = bogie.prevRotationRoll + (bogie.rotationRoll - bogie.prevRotationRoll) * partialTick;
        if (VehicleCulling.isOutside(rx, ry, rz, rYaw, rPitch, rRoll, box)) ci.cancel();
    }
}
