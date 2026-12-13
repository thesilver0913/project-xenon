package io.github.thesilver0913.xenon.mixins.vehiclepacket;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.server.VehiclePackets;
import jp.ngt.rtm.entity.train.parts.EntityFloor;

/** 座席を、移動パケットを送らない車両の入れ物で追跡する（{@link MixinVehicleTrackerEntry_Packets}） */
@Mixin(value = EntityFloor.class, remap = false)
public abstract class MixinEntityFloor_Track {

    @Unique
    private boolean xenon$tracked;

    @Inject(method = "onUpdate()V", at = @At("HEAD"), remap = true)
    private void xenon$track(CallbackInfo ci) {
        EntityFloor self = (EntityFloor) (Object) this;
        if (!this.xenon$tracked && !self.worldObj.isRemote) this.xenon$tracked = VehiclePackets.track(self);
    }
}
