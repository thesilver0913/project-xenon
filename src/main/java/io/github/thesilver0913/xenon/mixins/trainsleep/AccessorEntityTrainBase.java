package io.github.thesilver0913.xenon.mixins.trainsleep;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import jp.ngt.rtm.entity.train.EntityTrainBase;

/** 車両の状態（扉・灯火・ノッチなど）の配列を読む（{@code train_sleep} が変化を見張るため） */
@Mixin(value = EntityTrainBase.class, remap = false)
public interface AccessorEntityTrainBase {

    @Invoker("getByteArray")
    byte[] xenon$getByteArray();
}
