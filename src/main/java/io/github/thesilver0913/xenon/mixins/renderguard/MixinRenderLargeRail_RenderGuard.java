package io.github.thesilver0913.xenon.mixins.renderguard;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import io.github.thesilver0913.xenon.guard.RenderGuard;
import jp.ngt.rtm.rail.RenderLargeRail;
import jp.ngt.rtm.rail.TileEntityLargeRailCore;

/**
 * C1：レール1本の描画で例外が出ても落とさない。
 * 元は ClassCastException だけを受け流し、それ以外（壊れたレールの形の計算、プロパティがないなど）はそのまま投げる。
 * レールの形の計算（renderRailStatic）はスクリプトではなくJavaの処理なので、execScriptFunc の受け止めでは捕まらない。
 */
@Mixin(value = RenderLargeRail.class, remap = false)
public abstract class MixinRenderLargeRail_RenderGuard {

    @WrapMethod(method = "renderTileEntityLargeRail")
    private void xenon$guardRail(TileEntityLargeRailCore tile, double x, double y, double z, float partialTick,
        Operation<Void> original) {
        if (RenderGuard.isSuspended(tile)) return;
        try {
            original.call(tile, x, y, z, partialTick);
        } catch (RuntimeException e) {
            String name;
            try {
                name = tile.getProperty() != null ? tile.getProperty().railModel : "(no rail property)";
            } catch (RuntimeException e2) {
                name = "(unknown rail)";
            }
            RenderGuard.onError(tile, name, "renderRail", true, e);
        }
    }
}
