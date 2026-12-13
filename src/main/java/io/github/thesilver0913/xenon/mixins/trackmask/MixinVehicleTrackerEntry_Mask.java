package io.github.thesilver0913.xenon.mixins.trackmask;

import java.util.List;
import java.util.Set;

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

import io.github.thesilver0913.xenon.server.ServerSwitches;
import jp.ngt.rtm.entity.vehicle.VehicleTrackerEntry;

/**
 * 「このプレイヤーはこの車両を追跡中か」を、まず目印のビットで確かめる（{@code tracking_mask}、フォークから移した。Nishi0622さん作）。
 * <p>
 * バニラの {@code EntityTracker} は、動いたプレイヤー1人ごとに、全部のEntityの {@code tryStartWachingThis} を呼ぶ。
 * 車両ではほとんどが「範囲の外で、追跡もしていない」で終わるが、そのたびに追跡中の一覧（{@code HashSet}）を引いていた。
 * 追跡中のプレイヤーのEntityのIDから64個のビットのどれか1つを決めて重ねて持ち、ビットが立っていなければ一覧を引かずに
 * 「追跡していない」とする（見ている人がいなければ、いつも引かない）。ビットが立っていても追跡中とは限らないので、そのときだけ引く。
 * <p>
 * 一覧から外したときは作り直す。ほかのMODが一覧を直接書き換えたときに備え、200tickに1回も作り直す（Entityごとにずらす）。
 */
@Mixin(value = VehicleTrackerEntry.class, remap = false)
public abstract class MixinVehicleTrackerEntry_Mask extends EntityTrackerEntry {

    @Unique
    private static final int xenon$REBUILD_TICKS = 200;

    @Unique
    private long xenon$mask;

    public MixinVehicleTrackerEntry_Mask(Entity entity, int range, int frequency, boolean velocity) {
        super(entity, range, frequency, velocity);
    }

    @Unique
    private static long xenon$bit(Object player) {
        return 1L << (((Entity) player).getEntityId() & 63);
    }

    @Unique
    private void xenon$rebuild() {
        long mask = 0L;
        for (Object o : this.trackingPlayers) mask |= xenon$bit(o);
        this.xenon$mask = mask;
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void xenon$init(CallbackInfo ci) {
        this.xenon$rebuild();
    }

    @Inject(method = "sendLocationToAllClients(Ljava/util/List;)V", at = @At("HEAD"), remap = true)
    private void xenon$periodicRebuild(List<?> players, CallbackInfo ci) {
        if ((this.ticks + this.myEntity.getEntityId()) % xenon$REBUILD_TICKS == 0) this.xenon$rebuild();
    }

    @WrapOperation(
        method = "tryStartWachingThis(Lnet/minecraft/entity/player/EntityPlayerMP;)V",
        at = @At(value = "INVOKE", target = "Ljava/util/Set;contains(Ljava/lang/Object;)Z", remap = false),
        remap = true)
    private boolean xenon$maskedContains(Set<?> set, Object player, Operation<Boolean> original) {
        if (ServerSwitches.trackingMaskFilter && (Object) set == this.trackingPlayers
            && (this.xenon$mask & xenon$bit(player)) == 0L) return false;
        return original.call(set, player);
    }

    @WrapOperation(
        method = "tryStartWachingThis(Lnet/minecraft/entity/player/EntityPlayerMP;)V",
        at = @At(value = "INVOKE", target = "Ljava/util/Set;add(Ljava/lang/Object;)Z", remap = false),
        remap = true)
    private boolean xenon$markAdd(Set<Object> set, Object player, Operation<Boolean> original) {
        boolean added = original.call(set, player);
        if ((Object) set == this.trackingPlayers) this.xenon$mask |= xenon$bit(player);
        return added;
    }

    @Inject(
        method = { "tryStartWachingThis(Lnet/minecraft/entity/player/EntityPlayerMP;)V",
            "removeFromWatchingList(Lnet/minecraft/entity/player/EntityPlayerMP;)V",
            "removePlayerFromTracker(Lnet/minecraft/entity/player/EntityPlayerMP;)V" },
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/Set;remove(Ljava/lang/Object;)Z",
            shift = At.Shift.AFTER,
            remap = false),
        remap = true)
    private void xenon$afterRemove(EntityPlayerMP player, CallbackInfo ci) {
        this.xenon$rebuild();
    }
}
