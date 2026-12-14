package io.github.thesilver0913.xenon.mixins.trainsleep;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.server.TrainSleep;
import jp.ngt.rtm.entity.train.EntityTrainBase;

/** H2：休止中の編成の車両は、この tick の更新を省く（{@link TrainSleep}、サーバーだけで働く） */
@Mixin(value = EntityTrainBase.class, remap = false)
public abstract class MixinEntityTrainBase_Sleep {

    @Inject(method = "onVehicleUpdate", at = @At("HEAD"), cancellable = true, require = 1)
    private void xenon$sleep(CallbackInfo ci) {
        if (TrainSleep.skipUpdate((EntityTrainBase) (Object) this)) ci.cancel();
    }
}
