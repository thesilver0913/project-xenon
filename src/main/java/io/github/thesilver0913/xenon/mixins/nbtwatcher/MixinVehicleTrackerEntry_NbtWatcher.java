package io.github.thesilver0913.xenon.mixins.nbtwatcher;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.player.EntityPlayerMP;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import io.github.thesilver0913.xenon.server.ServerSwitches;
import jp.ngt.ngtlib.network.PacketNBT;
import jp.ngt.rtm.entity.vehicle.VehicleTrackerEntry;

/**
 * 列車のデータ（{@code PacketNBT}）を、列車を見え始めた人にだけ送る（{@code train_nbt_watcher}、フォークから移した。Nishi0622さん作）。
 * <p>
 * 元は誰かが列車を見え始めるたびに、サーバーの全員へ車両1両ぶんのデータを送っていた。
 * <p>
 * プレイヤーの側は、このデータを通信のスレッドですぐ処理し、そのときに車両がまだいなければ捨てる。出現のパケットは
 * ゲームの処理の番まで待たされるので、データが先に着くと捨てられ、車両のモデルが出ないままになる。元は誰かが見え始めるたびに
 * 全員へ送り直されていたので後で埋まっていた。見え始めた人にだけ送るので、10tick後と40tick後にもう一度送る（まだ見ている人にだけ）。
 */
@Mixin(value = VehicleTrackerEntry.class, remap = false)
public abstract class MixinVehicleTrackerEntry_NbtWatcher extends EntityTrackerEntry {

    @Unique
    private static final int[] xenon$RESEND_TICKS = { 10, 40 };

    /** 送り直す予定 {プレイヤー, 送るtick} */
    @Unique
    private List<Object[]> xenon$resend;

    public MixinVehicleTrackerEntry_NbtWatcher(Entity entity, int range, int frequency, boolean velocity) {
        super(entity, range, frequency, velocity);
    }

    @WrapOperation(
        method = "tryStartWachingThis(Lnet/minecraft/entity/player/EntityPlayerMP;)V",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/ngtlib/network/PacketNBT;sendToClient(Lnet/minecraft/entity/Entity;)V",
            remap = false),
        remap = true)
    private void xenon$sendToWatcher(Entity entity, Operation<Void> original,
        @Local(argsOnly = true) EntityPlayerMP player) {
        if (!ServerSwitches.nbtToWatcherOnly) {
            original.call(entity);
            return;
        }
        PacketNBT.sendTo(entity, player);
        if (this.xenon$resend == null) this.xenon$resend = new ArrayList<>(2);
        for (int t : xenon$RESEND_TICKS) this.xenon$resend.add(new Object[] { player, this.ticks + t });
    }

    @Inject(method = "sendLocationToAllClients(Ljava/util/List;)V", at = @At("TAIL"), remap = true)
    private void xenon$resendNbt(List<?> players, CallbackInfo ci) {
        if (this.xenon$resend == null || this.xenon$resend.isEmpty()) return;
        for (Iterator<Object[]> it = this.xenon$resend.iterator(); it.hasNext();) {
            Object[] e = it.next();
            if (this.ticks < (Integer) e[1]) continue;
            it.remove();
            EntityPlayerMP player = (EntityPlayerMP) e[0];
            if (!this.myEntity.isDead && this.trackingPlayers.contains(player)
                && player.playerNetServerHandler != null) {
                PacketNBT.sendTo(this.myEntity, player);
            }
        }
    }
}
