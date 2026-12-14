package io.github.thesilver0913.xenon.mixins.servertick;

import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import jp.ngt.rtm.entity.train.parts.EntityVehiclePart;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;

/**
 * 座席など車両に付いた部品の、サーバーの毎tickの処理を減らす（管理者のフォークから移した。Nishi0622さん作）。
 * <ul>
 * <li>親の車両が見つからない間は、読み込みから40tickは毎tick、その後は20tickに1回だけ探す（探すたびに全Entityを調べる）</li>
 * <li>車両も自分も動いていないtickは、位置の計算を省く</li>
 * <li>車両に付いている間は、Entityの共通処理（水・溶岩・火・ポータルの判定）をしない。当たり判定の中のブロックを
 * 毎tick調べるので、座席の数だけ負荷になっていた。前の位置を覚えることと、奈落に落ちたら消すことはする</li>
 * </ul>
 * クライアントと、車両から外れた部品は今までどおり。
 * <p>
 * 更新の本体は本番ではsrgの名前（{@code func_70071_h_}）なので、差し込み先の名前は {@code remap = true} で変換させる。
 * 0.1.0-pre.10までは変換させておらず、この3か所が当たっていなかった（{@code require = 1} で当たらなければ止まるようにした）。
 */
@Mixin(value = EntityVehiclePart.class, remap = false)
public abstract class MixinEntityVehiclePart_Tick extends Entity {

    @Shadow
    public boolean needsUpdatePos;

    @Shadow
    protected boolean isIndependent;

    @Shadow
    private EntityVehicleBase parent;

    @Unique
    private int xenon$parentSearches;

    @Unique
    private boolean xenon$posCached;

    @Unique
    private double xenon$vx, xenon$vy, xenon$vz, xenon$px, xenon$py, xenon$pz;

    @Unique
    private float xenon$vyaw, xenon$vpitch, xenon$vroll;

    public MixinEntityVehiclePart_Tick(World world) {
        super(world);
    }

    @WrapOperation(
        method = "onUpdate()V",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/entity/train/parts/EntityVehiclePart;loadTrainFromUUID(Ljava/util/UUID;)Z",
            remap = false),
        remap = true,
        require = 1)
    private boolean xenon$searchLess(EntityVehiclePart self, UUID uuid, Operation<Boolean> original) {
        int n = this.xenon$parentSearches++;
        if (n < 40 || n % 20 == 0) return original.call(self, uuid);
        return false;
    }

    @WrapOperation(
        method = "onUpdate()V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;onUpdate()V", remap = true),
        remap = true,
        require = 1)
    private void xenon$lightEntityUpdate(EntityVehiclePart self, Operation<Void> original) {
        if (this.worldObj.isRemote || this.isIndependent || this.parent == null || this.parent.isDead) {
            original.call(self);
            return;
        }
        if (this.ridingEntity != null && this.ridingEntity.isDead) this.ridingEntity = null;
        this.prevDistanceWalkedModified = this.distanceWalkedModified;
        this.prevPosX = this.posX;
        this.prevPosY = this.posY;
        this.prevPosZ = this.posZ;
        this.prevRotationPitch = this.rotationPitch;
        this.prevRotationYaw = this.rotationYaw;
        if (this.posY < -64.0D) this.kill();
    }

    @WrapOperation(
        method = "onUpdate()V",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/entity/train/parts/EntityVehiclePart;updatePartPos(Ljp/ngt/rtm/entity/vehicle/EntityVehicleBase;)V",
            remap = false),
        remap = true,
        require = 1)
    private void xenon$updateIfMoved(EntityVehiclePart self, EntityVehicleBase v, Operation<Void> original) {
        if (!this.worldObj.isRemote && !this.needsUpdatePos
            && this.xenon$posCached
            && v.posX == this.xenon$vx
            && v.posY == this.xenon$vy
            && v.posZ == this.xenon$vz
            && v.rotationYaw == this.xenon$vyaw
            && v.rotationPitch == this.xenon$vpitch
            && v.rotationRoll == this.xenon$vroll
            && this.posX == this.xenon$px
            && this.posY == this.xenon$py
            && this.posZ == this.xenon$pz
            && this.rotationYaw == v.rotationYaw
            && this.rotationPitch == v.rotationPitch) {
            return;
        }
        original.call(self, v);
        this.xenon$vx = v.posX;
        this.xenon$vy = v.posY;
        this.xenon$vz = v.posZ;
        this.xenon$vyaw = v.rotationYaw;
        this.xenon$vpitch = v.rotationPitch;
        this.xenon$vroll = v.rotationRoll;
        this.xenon$px = this.posX;
        this.xenon$py = this.posY;
        this.xenon$pz = this.posZ;
        this.xenon$posCached = true;
    }

    /** 車両との相対位置が変わったら、次は必ず計算し直す */
    @Inject(method = "setPartPos(FFF)V", at = @At("TAIL"))
    private void xenon$forgetPos(float x, float y, float z, CallbackInfo ci) {
        this.xenon$posCached = false;
    }
}
