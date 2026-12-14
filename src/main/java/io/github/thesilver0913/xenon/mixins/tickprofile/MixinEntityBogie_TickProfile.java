package io.github.thesilver0913.xenon.mixins.tickprofile;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import io.github.thesilver0913.xenon.profile.TickProfiler;
import jp.ngt.rtm.entity.train.EntityBogie;

/** H1：台車の位置の更新（次のレールを探す）、周りのエンティティとの当たり判定、台車自身の毎tickの処理の時間 */
@Mixin(value = EntityBogie.class, remap = false)
public abstract class MixinEntityBogie_TickProfile {

    @WrapMethod(method = "updateBogiePos")
    private boolean xenon$timeBogiePos(float yaw, float pitch, EntityBogie other, Operation<Boolean> original) {
        if (!TickProfiler.active || ((EntityBogie) (Object) this).worldObj.isRemote)
            return original.call(yaw, pitch, other);
        long start = System.nanoTime();
        try {
            return original.call(yaw, pitch, other);
        } finally {
            TickProfiler.section("EntityBogie.updateBogiePos", start);
        }
    }

    /** 台車のエンティティとしての毎tickの処理（親の車両の更新の中で呼ばれる。水・溶岩・火などの確かめ） */
    @WrapMethod(method = "updateBogie")
    private void xenon$timeUpdateBogie(Operation<Void> original) {
        if (!TickProfiler.active || ((EntityBogie) (Object) this).worldObj.isRemote) {
            original.call();
            return;
        }
        long start = System.nanoTime();
        try {
            original.call();
        } finally {
            TickProfiler.section("EntityBogie.updateBogie", start);
        }
    }

    @WrapMethod(method = "updateCollision")
    private boolean xenon$timeCollision(Operation<Boolean> original) {
        if (!TickProfiler.active || ((EntityBogie) (Object) this).worldObj.isRemote) return original.call();
        long start = System.nanoTime();
        try {
            return original.call();
        } finally {
            TickProfiler.section("EntityBogie.updateCollision", start);
        }
    }
}
