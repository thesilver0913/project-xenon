package io.github.thesilver0913.xenon.mixins.rideresync;

import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.player.EntityPlayerMP;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.server.RideResync;

/**
 * バニラの追跡の入れ物で、追跡を始めた相手がこのEntityに乗っている本人なら、乗るパケットを本人にも送り直す
 * （{@link RideResync}）。座席（{@code EntityFloor}）は、{@code vehicle_packets} を切っているとこちらを通る。
 */
@Mixin(EntityTrackerEntry.class)
public abstract class MixinEntityTrackerEntry_RideResync {

    @Unique
    private boolean xenon$added;

    /** 乗っている本人には、追跡を外さない（外すのは距離の判定に外れたときだけで、本人は乗り物のそばにいる） */
    @Inject(method = "tryStartWachingThis", at = @At("HEAD"), cancellable = true)
    private void xenon$keepRider(EntityPlayerMP player, CallbackInfo ci) {
        if (RideResync.keepTracking((EntityTrackerEntry) (Object) this, player)) ci.cancel();
    }

    @Inject(
        method = "tryStartWachingThis",
        at = @At(value = "INVOKE", target = "Ljava/util/Set;add(Ljava/lang/Object;)Z", remap = false))
    private void xenon$markAdded(EntityPlayerMP player, CallbackInfo ci) {
        this.xenon$added = true;
    }

    @Inject(method = "tryStartWachingThis", at = @At("TAIL"))
    private void xenon$resync(EntityPlayerMP player, CallbackInfo ci) {
        if (!this.xenon$added) return;
        this.xenon$added = false;
        RideResync.afterSpawn((EntityTrackerEntry) (Object) this, player);
    }
}
