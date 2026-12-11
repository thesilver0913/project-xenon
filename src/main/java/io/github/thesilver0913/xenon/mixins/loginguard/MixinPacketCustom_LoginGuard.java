package io.github.thesilver0913.xenon.mixins.loginguard;

import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import jp.ngt.ngtlib.network.PacketCustom;

/**
 * ログイン中（クライアントにまだワールドがない間）に届いたパケットは、相手が見つからないものとして扱う。
 * 元はここで NullPointerException になり、Forgeに接続ごと切られていた。
 */
@Mixin(value = PacketCustom.class, remap = false)
public abstract class MixinPacketCustom_LoginGuard {

    @Inject(method = "getEntity", at = @At("HEAD"), cancellable = true)
    private void xenon$noWorldEntity(World world, CallbackInfoReturnable<Entity> cir) {
        if (world == null) cir.setReturnValue(null);
    }

    @Inject(method = "getTileEntity", at = @At("HEAD"), cancellable = true)
    private void xenon$noWorldTileEntity(World world, CallbackInfoReturnable<TileEntity> cir) {
        if (world == null) cir.setReturnValue(null);
    }
}
