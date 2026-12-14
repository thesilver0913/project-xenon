package io.github.thesilver0913.xenon.mixins.bogietick;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import jp.ngt.rtm.entity.train.EntityBogie;
import jp.ngt.rtm.entity.train.EntityTrainBase;

/**
 * G1：車両に付いている台車は、サーバーでEntityの共通処理（水・溶岩・火・ポータルの判定）をしない。
 * 当たり判定の箱の中のブロックを毎tick調べるので、走っている台車の数だけ負荷になっていた。
 * 前の位置と向きを覚えることと、奈落に落ちたら消すことはする。座席の {@code vehicle_part_tick} と同じ考え方。
 * クライアントと、車両が見つからない台車は今までどおり。
 */
@Mixin(value = EntityBogie.class, remap = false)
public abstract class MixinEntityBogie_LightTick extends Entity {

    public MixinEntityBogie_LightTick(World world) {
        super(world);
    }

    @WrapOperation(
        method = "updateBogie",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;onUpdate()V", remap = true),
        require = 1)
    private void xenon$lightEntityUpdate(EntityBogie self, Operation<Void> original) {
        EntityTrainBase train = self.getTrain();
        if (this.worldObj.isRemote || train == null || train.isDead) {
            original.call(self);
            return;
        }
        if (this.ridingEntity != null && this.ridingEntity.isDead) this.ridingEntity = null;
        this.prevDistanceWalkedModified = this.distanceWalkedModified;
        this.prevPosX = this.posX;
        this.prevPosY = this.posY;
        this.prevPosZ = this.posZ;
        this.prevRotationPitch = this.rotationPitch;
        this.prevRotationYaw = this.rotationYaw;
        if (this.posY < -64.0D) this.kill();
    }
}
