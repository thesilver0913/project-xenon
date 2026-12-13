package io.github.thesilver0913.xenon.mixins.protectlogin;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import jp.ngt.ngtlib.NGTCore;
import jp.ngt.ngtlib.event.NGTEventHandler;
import jp.ngt.ngtlib.network.PacketProtection;
import jp.ngt.ngtlib.protection.ProtectionManager;

/**
 * ログインしたときの保護データを、ログインした人にだけ送る（{@code protection_login_self}、フォークから移した。Nishi0622さん作）。
 * <p>
 * 元はログインのたびに、保護の件数ぶんのパケットを接続している全員へ送り直していた（件数×人数）。
 * ほかの人はログインしたときにもう受け取っているので、ログインした人にだけ送る。
 */
@Mixin(value = NGTEventHandler.class, remap = false)
public abstract class MixinNGTEventHandler_LoginSelf {

    @WrapOperation(
        method = "onPlayerLoggedIn",
        at = @At(value = "INVOKE", target = "Ljp/ngt/ngtlib/protection/ProtectionManager;sendDataToClient()V"))
    private void xenon$sendToSelf(ProtectionManager manager, Operation<Void> original, PlayerLoggedInEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) {
            original.call(manager);
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        for (java.util.Map.Entry<String, NBTTagCompound> e : manager.getLockObj()
            .getDatas()
            .entrySet()) {
            NGTCore.NETWORK_WRAPPER.sendTo(new PacketProtection(e.getKey(), e.getValue()), player);
        }
    }
}
