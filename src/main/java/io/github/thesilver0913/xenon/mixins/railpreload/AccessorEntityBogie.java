package io.github.thesilver0913.xenon.mixins.railpreload;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import jp.ngt.rtm.entity.train.EntityBogie;
import jp.ngt.rtm.rail.TileEntityLargeRailCore;
import jp.ngt.rtm.rail.util.RailMap;

/** 台車が今いるレールと、その上の位置（{@code rail_preload} が先のレールをたどる起点） */
@Mixin(value = EntityBogie.class, remap = false)
public interface AccessorEntityBogie {

    @Accessor("currentRailMap")
    RailMap xenon$getCurrentRailMap();

    @Accessor("currentRailObj")
    TileEntityLargeRailCore xenon$getCurrentRailObj();

    @Accessor("split")
    int xenon$getSplit();

    @Accessor("prevPosIndex")
    int xenon$getPrevPosIndex();
}
