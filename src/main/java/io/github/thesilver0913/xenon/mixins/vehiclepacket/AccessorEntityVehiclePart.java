package io.github.thesilver0913.xenon.mixins.vehiclepacket;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import jp.ngt.rtm.entity.train.parts.EntityVehiclePart;

@Mixin(value = EntityVehiclePart.class, remap = false)
public interface AccessorEntityVehiclePart {

    @Accessor("isIndependent")
    boolean xenon$isIndependent();
}
