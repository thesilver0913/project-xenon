package io.github.thesilver0913.xenon.mixins.railredraw;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.rail.RailLook;
import io.github.thesilver0913.xenon.rail.RailLookHolder;
import jp.ngt.rtm.rail.RenderBlockLargeRail;
import jp.ngt.rtm.rail.TileEntityLargeRailBase;
import jp.ngt.rtm.rail.TileEntityLargeRailCore;

/** 大型レールのブロックを区画に描いたとき、描いた見た目をブロックに覚えさせる。描き方は変えない。 */
@Mixin(value = RenderBlockLargeRail.class, remap = false)
public abstract class MixinRenderBlockLargeRail_RememberLook {

    @WrapOperation(
        method = "renderWorldBlock",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/rail/TileEntityLargeRailBase;getRailCore()Ljp/ngt/rtm/rail/TileEntityLargeRailCore;"))
    private TileEntityLargeRailCore xenon$core(TileEntityLargeRailBase tile,
        Operation<TileEntityLargeRailCore> original) {
        TileEntityLargeRailCore core = original.call(tile);
        RailLook look = RailLook.early(core);
        // 4隅の高さまで進むときは、そちらで覚える
        ((RailLookHolder) tile).xenon$setDrawnLook(look);
        return core;
    }

    @WrapOperation(
        method = "renderWorldBlock",
        at = @At(value = "INVOKE", target = "Ljp/ngt/rtm/rail/TileEntityLargeRailBase;getBlockHeights(IIIFZ)[F"))
    private float[] xenon$corners(TileEntityLargeRailBase tile, int x, int y, int z, float height, boolean useCache,
        Operation<float[]> original) {
        float[] corners = original.call(tile, x, y, z, height, useCache);
        TileEntityLargeRailCore core = tile.getRailCore();
        if (core != null && core.getProperty() != null) {
            ((RailLookHolder) tile).xenon$setDrawnLook(RailLook.of(core.getProperty(), corners));
        }
        return corners;
    }
}
