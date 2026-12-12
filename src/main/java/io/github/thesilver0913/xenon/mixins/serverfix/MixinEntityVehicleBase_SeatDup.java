package io.github.thesilver0913.xenon.mixins.serverfix;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import jp.ngt.ngtlib.math.Vec3;
import jp.ngt.rtm.entity.train.parts.EntityFloor;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;

/**
 * 読み込みのたびに座席が増える不具合を直す（管理者のフォークから移した。Nishi0622さん作。置き換えは本MODで足した）。
 * <p>
 * 座席（EntityFloor）は車両の読み込みごとに作り直される。保存データから遅れて読み込まれた古い座席が、
 * 作り直しの後で車両に名乗り出ると、そのまま足されて同じ位置の座席が増えていく。
 * 作り直しが済んだ後に名乗り出た、知らない座席は消す。
 * <p>
 * ただし、走っている間に座席だけが閉じたチャンクに残ってワールドから外れ、そのチャンクが読み込み直されて
 * 戻ってきたときは、重複ではない。車両の一覧にある、ワールドから外れた同じ位置の座席と置き換えて残す
 * （消すと、車両を読み込み直すまでその座席に座れなくなる）。サーバーだけ。
 */
@Mixin(value = EntityVehicleBase.class, remap = false)
public abstract class MixinEntityVehicleBase_SeatDup {

    @Shadow
    protected List<EntityFloor> vehicleFloors;

    @Shadow
    private boolean floorLoaded;

    @Inject(method = "setFloor(Ljp/ngt/rtm/entity/train/parts/EntityFloor;)V", at = @At("HEAD"), cancellable = true)
    private void xenon$dropStaleFloor(EntityFloor floor, CallbackInfo ci) {
        World world = ((Entity) (Object) this).worldObj;
        if (world.isRemote || !this.floorLoaded || this.vehicleFloors.contains(floor)) return;
        ci.cancel();
        Vec3 v = floor.getPartVec();
        for (int i = 0; i < this.vehicleFloors.size(); i++) {
            EntityFloor old = this.vehicleFloors.get(i);
            if (old != null && !old.isDead && world.getEntityByID(old.getEntityId()) == old) continue;
            if (old != null && !xenon$samePlace(old.getPartVec(), v)) continue;
            this.vehicleFloors.set(i, floor);
            return;
        }
        floor.setDead();
    }

    @Unique
    private static boolean xenon$samePlace(Vec3 a, Vec3 b) {
        return Math.abs(a.getX() - b.getX()) < 0.01D && Math.abs(a.getY() - b.getY()) < 0.01D
            && Math.abs(a.getZ() - b.getZ()) < 0.01D;
    }
}
