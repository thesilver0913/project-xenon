package io.github.thesilver0913.xenon.mixins.railredraw;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.rail.RailLook;
import io.github.thesilver0913.xenon.rail.RailLookHolder;
import jp.ngt.rtm.rail.TileEntityLargeRailBase;

/**
 * 大型レールのブロックは、クライアントで最初にレールの中心が見つかったtickに、区画の描き直しを頼む（中心がないうちは岩盤を描くため）。
 * 区画がすでに中心のある状態で描かれていれば同じ見た目になるので、そのときは頼まない。
 */
@Mixin(TileEntityLargeRailBase.class)
public abstract class MixinTileEntityLargeRailBase_RedrawOnChange implements RailLookHolder {

    @Unique
    private volatile RailLook xenon$drawnLook;

    @Override
    public RailLook xenon$getDrawnLook() {
        return xenon$drawnLook;
    }

    @Override
    public void xenon$setDrawnLook(RailLook look) {
        xenon$drawnLook = look;
    }

    @WrapOperation(
        method = "updateEntity",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;markBlockForUpdate(III)V"),
        require = 0)
    private void xenon$markIfChanged(World world, int x, int y, int z, Operation<Void> original) {
        if (world.isRemote && RailLook.unchanged((TileEntityLargeRailBase) (Object) this, x, y, z)) return;
        original.call(world, x, y, z);
    }
}
