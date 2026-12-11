package io.github.thesilver0913.xenon.mixins.loginguard;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import jp.ngt.ngtlib.util.NGTUtil;
import jp.ngt.rtm.network.PacketLargeRailBase;

/** ログイン中（クライアントにまだワールドがない間）に届いたPacketLargeRailBaseは捨てる。元は NullPointerException で接続を切られていた。 */
@Mixin(value = PacketLargeRailBase.class, remap = false)
public abstract class MixinPacketLargeRailBase_LoginGuard {

    @Inject(
        method = "onMessage(Ljp/ngt/rtm/network/PacketLargeRailBase;Lcpw/mods/fml/common/network/simpleimpl/MessageContext;)Lcpw/mods/fml/common/network/simpleimpl/IMessage;",
        at = @At("HEAD"),
        cancellable = true)
    private void xenon$dropWithoutWorld(PacketLargeRailBase message, MessageContext ctx,
        CallbackInfoReturnable<IMessage> cir) {
        if (NGTUtil.getClientWorld() == null) cir.setReturnValue(null);
    }
}
