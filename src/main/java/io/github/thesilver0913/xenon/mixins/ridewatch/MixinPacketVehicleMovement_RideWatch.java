package io.github.thesilver0913.xenon.mixins.ridewatch;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.github.thesilver0913.xenon.ride.RideWatch;
import jp.ngt.rtm.network.PacketVehicleMovement;

/** 車両の位置のパケットが届いた時刻を、振り落としの見張りに知らせる。処理は変えない。 */
@Mixin(value = PacketVehicleMovement.class, remap = false)
public abstract class MixinPacketVehicleMovement_RideWatch {

    @Inject(
        method = "onMessage(Ljp/ngt/rtm/network/PacketVehicleMovement;Lcpw/mods/fml/common/network/simpleimpl/MessageContext;)Lcpw/mods/fml/common/network/simpleimpl/IMessage;",
        at = @At("HEAD"))
    private void xenon$arrived(PacketVehicleMovement message, MessageContext ctx,
        CallbackInfoReturnable<IMessage> cir) {
        RideWatch.onVehicleMovement(message.entityId);
    }
}
