package io.github.thesilver0913.xenon.mixins.tickguard;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

/**
 * C1：RTMのエンティティの毎tickの更新（onUpdate）で例外が出ても落とさない（{@link io.github.thesilver0913.xenon.guard.TickGuard}）。
 * <p>
 * 対象は毎tickの更新を持つRTMのクラスすべて。開発環境ではMCPの名前、本番ではsrgの名前なので両方を書く（どちらか一方だけが当たる）。
 * サブクラスの更新から親クラスの更新を呼ぶと入れ子になるが、受け止め・計測の側で扱う。
 */
@Mixin(
    targets = { "jp.ngt.rtm.entity.vehicle.EntityVehicleBase", "jp.ngt.rtm.entity.train.EntityBogie",
        "jp.ngt.rtm.entity.EntityInstalledObject", "jp.ngt.rtm.entity.EntityTrainDetector",
        "jp.ngt.rtm.entity.EntityMMBoundingBox", "jp.ngt.rtm.entity.train.parts.EntityVehiclePart",
        "jp.ngt.rtm.entity.train.parts.EntityArtillery", "jp.ngt.rtm.entity.train.parts.EntityCargo",
        "jp.ngt.rtm.entity.train.parts.EntityContainer", "jp.ngt.rtm.entity.train.parts.EntityFloor",
        "jp.ngt.rtm.entity.train.parts.EntityTie", "jp.ngt.rtm.electric.EntityElectricalWiring",
        "jp.ngt.rtm.entity.npc.EntityNPC" },
    remap = false)
public abstract class MixinRtmEntity_TickGuard {

    @WrapMethod(method = { "func_70071_h_", "onUpdate" })
    private void xenon$wrapUpdate(Operation<Void> original) {
        net.minecraft.entity.Entity self = (net.minecraft.entity.Entity) (Object) this;
        if (io.github.thesilver0913.xenon.guard.TickGuard.isSuspended(self)) return;
        try {
            original.call();
        } catch (VirtualMachineError e) {
            throw e;
        } catch (Exception | LinkageError e) {
            io.github.thesilver0913.xenon.guard.TickGuard.onError(self, e);
        }
    }
}
