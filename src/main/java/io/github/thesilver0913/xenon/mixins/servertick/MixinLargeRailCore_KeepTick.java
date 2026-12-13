package io.github.thesilver0913.xenon.mixins.servertick;

import org.spongepowered.asm.mixin.Mixin;

import jp.ngt.rtm.rail.TileEntityLargeRailBase;
import jp.ngt.rtm.rail.TileEntityLargeRailCore;

/** レールの中心は、サーバーでも今までどおりtickの巡回に入れる（{@link MixinLargeRailBase_NoServerTick} の打ち消し） */
@Mixin(value = TileEntityLargeRailCore.class, remap = false)
public abstract class MixinLargeRailCore_KeepTick extends TileEntityLargeRailBase {

    @Override
    public boolean canUpdate() {
        return true;
    }
}
