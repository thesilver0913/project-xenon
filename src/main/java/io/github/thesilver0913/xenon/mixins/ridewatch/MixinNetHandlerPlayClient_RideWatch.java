package io.github.thesilver0913.xenon.mixins.ridewatch;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S13PacketDestroyEntities;
import net.minecraft.network.play.server.S1BPacketEntityAttach;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.ride.RideWatch;

/** 「乗る・降りる」と「エンティティを消す」のパケットを、振り落としの見張りに知らせる。処理は変えない。 */
@Mixin(NetHandlerPlayClient.class)
public abstract class MixinNetHandlerPlayClient_RideWatch {

    @Inject(method = "handleEntityAttach", at = @At("HEAD"), require = 0)
    private void xenon$attach(S1BPacketEntityAttach packet, CallbackInfo ci) {
        RideWatch.onAttach(packet.func_149403_d(), packet.func_149402_e(), packet.func_149404_c());
    }

    @Inject(method = "handleDestroyEntities", at = @At("HEAD"), require = 0)
    private void xenon$destroy(S13PacketDestroyEntities packet, CallbackInfo ci) {
        RideWatch.onDestroy(packet.func_149098_c());
    }
}
