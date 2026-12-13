package io.github.thesilver0913.xenon.mixins.signalnotify;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.server.ServerSwitches;
import jp.ngt.rtm.electric.TileEntitySignal;

/**
 * 信号機の強さが変わったことを、毎tickの処理で前に知らせた強さと違うときだけ知らせる
 * （{@code signal_notify}、フォークから移した。Nishi0622さん作）。
 * <p>
 * 元は {@code setElectricity} のたびに保存の印を付け、装置の更新パケットを見ている人全員へ送っていた。
 * Signal Controllerなどは1tickに2回、別の強さを書くので、強さが変わらなくても毎tickパケットが出て、
 * 受け取ったプレイヤーの側では区画の作り直しが起きていた。書いた強さはそのまま持ち、
 * 毎tickの処理の初めに、前に知らせた強さと違えば1回だけ知らせる。
 */
@Mixin(value = TileEntitySignal.class, remap = false)
public abstract class MixinTileEntitySignal_NotifyOnChange extends TileEntity {

    @Shadow
    private int signalLevel;

    @Unique
    private int xenon$notifiedLevel;

    @Inject(method = "readFromNBT", at = @At("RETURN"), remap = true)
    private void xenon$loaded(NBTTagCompound nbt, CallbackInfo ci) {
        this.xenon$notifiedLevel = this.signalLevel;
    }

    @Inject(method = "updateEntity", at = @At("HEAD"), remap = true)
    private void xenon$notifyIfChanged(CallbackInfo ci) {
        if (this.worldObj == null || this.worldObj.isRemote) return;
        if (!ServerSwitches.signalOnlyOnChange) {
            this.xenon$notifiedLevel = this.signalLevel;
            return;
        }
        if (this.signalLevel == this.xenon$notifiedLevel) return;
        this.xenon$notifiedLevel = this.signalLevel;
        this.markDirty();
        this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
    }

    @WrapOperation(
        method = "setElectricity(IIII)V",
        at = @At(value = "INVOKE", target = "Ljp/ngt/rtm/electric/TileEntitySignal;markDirty()V", remap = true))
    private void xenon$noDirty(TileEntitySignal self, Operation<Void> original) {
        if (!ServerSwitches.signalOnlyOnChange) original.call(self);
        // 毎tickの処理で、強さが変わっていれば付ける
    }

    @WrapOperation(
        method = "setElectricity(IIII)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;markBlockForUpdate(III)V", remap = true))
    private void xenon$noNotify(World world, int x, int y, int z, Operation<Void> original) {
        if (!ServerSwitches.signalOnlyOnChange) original.call(world, x, y, z);
        // 毎tickの処理で、強さが変わっていれば知らせる
    }
}
