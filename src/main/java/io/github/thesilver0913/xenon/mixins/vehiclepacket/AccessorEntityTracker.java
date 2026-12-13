package io.github.thesilver0913.xenon.mixins.vehiclepacket;

import java.util.Set;

import net.minecraft.entity.EntityTracker;
import net.minecraft.util.IntHashMap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** EntityTrackerの追跡の一覧と、IDの表 */
@Mixin(EntityTracker.class)
public interface AccessorEntityTracker {

    @Accessor("trackedEntities")
    Set<Object> xenon$getTrackedEntities();

    @Accessor("trackedEntityIDs")
    IntHashMap xenon$getTrackedEntityIDs();
}
