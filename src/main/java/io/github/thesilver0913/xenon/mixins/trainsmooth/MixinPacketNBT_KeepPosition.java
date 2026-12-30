package io.github.thesilver0913.xenon.mixins.trainsmooth;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.smooth.TrainSmoothing;
import jp.ngt.ngtlib.network.PacketNBT;

/**
 * 列車のデータが送り直されたとき（だれかの視界に入ったとき、モデルを変えたとき）、走っている車両が、データに入っている
 * 位置へ瞬間移動しないようにする。位置は位置のパケットだけで動かす。
 */
@Mixin(value = PacketNBT.class, remap = false)
public abstract class MixinPacketNBT_KeepPosition {

    @WrapOperation(
        method = "onGetPacket",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;readFromNBT(Lnet/minecraft/nbt/NBTTagCompound;)V",
            remap = true),
        require = 1)
    private void xenon$keepPosition(Entity entity, NBTTagCompound nbt, Operation<Void> original) {
        TrainSmoothing.keepPosition(entity, () -> original.call(entity, nbt));
    }
}
