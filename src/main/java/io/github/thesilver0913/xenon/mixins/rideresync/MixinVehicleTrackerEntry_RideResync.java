package io.github.thesilver0913.xenon.mixins.rideresync;

import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.player.EntityPlayerMP;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.server.RideResync;
import jp.ngt.rtm.entity.vehicle.VehicleTrackerEntry;

/**
 * KaizPatchXの車両の追跡の入れ物（追跡の始め方を自前で持つ）で、{@link MixinEntityTrackerEntry_RideResync} と同じことをする。
 * 運転席は列車のEntityそのものに乗るので、運転士もこちらを通る。
 */
@Mixin(value = VehicleTrackerEntry.class, remap = false)
public abstract class MixinVehicleTrackerEntry_RideResync {

    @Unique
    private boolean xenon$added;

    /** 乗っている本人には、追跡を外さない（外すのは距離の判定に外れたときだけで、本人は乗り物のそばにいる） */
    @Inject(
        method = "tryStartWachingThis(Lnet/minecraft/entity/player/EntityPlayerMP;)V",
        at = @At("HEAD"),
        cancellable = true,
        remap = true)
    private void xenon$keepRider(EntityPlayerMP player, CallbackInfo ci) {
        if (RideResync.keepTracking((EntityTrackerEntry) (Object) this, player)) ci.cancel();
    }

    @Inject(
        method = "tryStartWachingThis(Lnet/minecraft/entity/player/EntityPlayerMP;)V",
        at = @At(value = "INVOKE", target = "Ljava/util/Set;add(Ljava/lang/Object;)Z", remap = false),
        remap = true)
    private void xenon$markAdded(EntityPlayerMP player, CallbackInfo ci) {
        this.xenon$added = true;
    }

    @Inject(
        method = "tryStartWachingThis(Lnet/minecraft/entity/player/EntityPlayerMP;)V",
        at = @At("TAIL"),
        remap = true)
    private void xenon$resync(EntityPlayerMP player, CallbackInfo ci) {
        if (!this.xenon$added) return;
        this.xenon$added = false;
        RideResync.afterSpawn((EntityTrackerEntry) (Object) this, player);
    }
}
