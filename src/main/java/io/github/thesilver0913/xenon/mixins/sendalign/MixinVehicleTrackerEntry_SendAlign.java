package io.github.thesilver0913.xenon.mixins.sendalign;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTrackerEntry;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import io.github.thesilver0913.xenon.server.FormationSendTiming;
import io.github.thesilver0913.xenon.server.ServerSwitches;
import jp.ngt.rtm.entity.train.EntityBogie;
import jp.ngt.rtm.entity.train.EntityTrainBase;
import jp.ngt.rtm.entity.train.util.Formation;
import jp.ngt.rtm.entity.vehicle.VehicleTrackerEntry;

/**
 * 同じ編成の車両と台車の位置を、同じtickに送る（{@link FormationSendTiming}。管理者のフォークから移した。Nishi0622さん作）。
 * <p>
 * 元の「送るtickか」の判定 {@code ticks % updateFrequency == 0} の {@code ticks} を、送るなら0、送らないなら1に差し替える。
 * 編成に入っていない車両は元のまま。
 */
@Mixin(value = VehicleTrackerEntry.class, remap = false)
public abstract class MixinVehicleTrackerEntry_SendAlign extends EntityTrackerEntry {

    @Unique
    private EntityTrainBase xenon$bogieTrain;

    public MixinVehicleTrackerEntry_SendAlign(Entity entity, int range, int frequency, boolean velocity) {
        super(entity, range, frequency, velocity);
    }

    @ModifyExpressionValue(
        method = "sendLocationToAllClients(Ljava/util/List;)V",
        at = @At(
            value = "FIELD",
            target = "Ljp/ngt/rtm/entity/vehicle/VehicleTrackerEntry;ticks:I",
            opcode = org.objectweb.asm.Opcodes.GETFIELD,
            ordinal = 1),
        remap = true)
    private int xenon$alignTick(int ticks) {
        if (!ServerSwitches.alignFormationSend || this.updateFrequency <= 1) return ticks;
        Entity entity = this.myEntity;
        boolean isTrain = entity instanceof EntityTrainBase;
        EntityTrainBase train = null;
        if (isTrain) {
            train = (EntityTrainBase) entity;
        } else if (entity instanceof EntityBogie) {
            // 車両のいない台車は、毎tick探し直さない（getTrain() は見つからないとワールドを引き直す）
            train = this.xenon$bogieTrain;
            if (train == null || train.isDead) {
                train = ticks % 20 == 0 ? ((EntityBogie) entity).getTrain() : null;
                this.xenon$bogieTrain = train;
            }
        }
        if (train == null) return ticks;
        Formation formation = train.getFormation();
        if (formation == null) return ticks;
        boolean send = isTrain ? FormationSendTiming.trainTick(formation, this.updateFrequency)
            : FormationSendTiming.fixedTick(formation, this.updateFrequency);
        return send ? 0 : 1;
    }
}
