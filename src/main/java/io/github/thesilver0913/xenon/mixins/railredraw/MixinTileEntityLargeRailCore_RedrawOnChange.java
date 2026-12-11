package io.github.thesilver0913.xenon.mixins.railredraw;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.rail.RailLook;
import jp.ngt.rtm.rail.TileEntityLargeRailBase;
import jp.ngt.rtm.rail.TileEntityLargeRailCore;

/**
 * レールの中心は、サーバーからデータを受け取るたびに、レールの通るブロック全部に区画の描き直しを頼む。
 * 空気のブロックと、最後に描いたときから見た目が変わっていないレールのブロックには頼まない。
 */
@Mixin(value = TileEntityLargeRailCore.class, remap = false)
public abstract class MixinTileEntityLargeRailCore_RedrawOnChange {

    @WrapOperation(
        method = "lambda$onDataPacket$2",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;markBlockForUpdate(III)V", remap = true),
        require = 0)
    private void xenon$markIfChanged(World world, int x, int y, int z, Operation<Void> original) {
        if (world.isRemote && world.blockExists(x, y, z)) {
            if (world.isAirBlock(x, y, z)) return;
            TileEntity tile = world.getTileEntity(x, y, z);
            if (tile instanceof TileEntityLargeRailBase
                && RailLook.unchanged((TileEntityLargeRailBase) tile, x, y, z)) {
                return;
            }
        }
        original.call(world, x, y, z);
    }
}
