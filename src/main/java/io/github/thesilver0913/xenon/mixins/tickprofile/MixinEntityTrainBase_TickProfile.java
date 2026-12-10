package io.github.thesilver0913.xenon.mixins.tickprofile;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import io.github.thesilver0913.xenon.profile.TickProfiler;
import jp.ngt.rtm.entity.train.EntityTrainBase;

/** H1：列車の更新の中の、編成の移動（先頭車だけが行う）とチャンクの確保の時間 */
@Mixin(value = EntityTrainBase.class, remap = false)
public abstract class MixinEntityTrainBase_TickProfile {

    @WrapMethod(method = "updateMovement")
    private void xenon$timeMovement(Operation<Void> original) {
        if (!TickProfiler.active || ((EntityTrainBase) (Object) this).worldObj.isRemote) {
            original.call();
            return;
        }
        long start = System.nanoTime();
        try {
            original.call();
        } finally {
            TickProfiler.section("EntityTrainBase.updateMovement", start);
        }
    }

    @WrapMethod(method = "updateChunks")
    private void xenon$timeChunks(Operation<Void> original) {
        if (!TickProfiler.active || ((EntityTrainBase) (Object) this).worldObj.isRemote) {
            original.call();
            return;
        }
        long start = System.nanoTime();
        try {
            original.call();
        } finally {
            TickProfiler.section("EntityTrainBase.updateChunks", start);
        }
    }
}
