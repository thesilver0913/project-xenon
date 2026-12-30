package io.github.thesilver0913.xenon.mixins.trainsmooth;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.smooth.SmoothTrain;
import io.github.thesilver0913.xenon.smooth.TrainMotion;
import io.github.thesilver0913.xenon.smooth.TrainSmoothing;
import jp.ngt.rtm.entity.train.EntityTrainBase;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;

/**
 * 列車の車両について、サーバーから届いた位置へ寄せ始める時機を {@link TrainSmoothing} に任せる。列車でない車両（自動車など）は
 * 元のまま。
 */
@Mixin(value = EntityVehicleBase.class, remap = false)
public abstract class MixinEntityVehicleBase_Smooth implements SmoothTrain {

    @Unique
    private TrainMotion xenon$motion;
    @Unique
    private boolean xenon$moving;

    @Override
    public TrainMotion xenon$motion() {
        if (this.xenon$motion == null) this.xenon$motion = new TrainMotion();
        return this.xenon$motion;
    }

    @Shadow(remap = true)
    public abstract void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int increments);

    @Override
    public void xenon$moveTo(double x, double y, double z, float yaw, float pitch) {
        this.xenon$moving = true;
        try {
            setPositionAndRotation2(x, y, z, yaw, pitch, 3);
        } finally {
            this.xenon$moving = false;
        }
    }

    @Inject(
        method = "setPositionAndRotation2(DDDFFI)V",
        at = @At("HEAD"),
        cancellable = true,
        remap = true,
        require = 1)
    private void xenon$receive(double x, double y, double z, float yaw, float pitch, int increments, CallbackInfo ci) {
        if (this.xenon$moving || !((Object) this instanceof EntityTrainBase)) return;
        TrainSmoothing.receive((EntityTrainBase) (Object) this, x, y, z, yaw, pitch);
        ci.cancel();
    }

    @Inject(method = "setRollAndSpeed(FF)V", at = @At("HEAD"), require = 1)
    private void xenon$receiveSpeed(float speed, float roll, CallbackInfo ci) {
        if ((Object) this instanceof EntityTrainBase) xenon$motion().receiveSpeed(speed);
    }

    @Inject(method = "updatePosAndRotationClient()V", at = @At("HEAD"), require = 1)
    private void xenon$update(CallbackInfo ci) {
        if ((Object) this instanceof EntityTrainBase) TrainSmoothing.update((EntityTrainBase) (Object) this);
    }
}
