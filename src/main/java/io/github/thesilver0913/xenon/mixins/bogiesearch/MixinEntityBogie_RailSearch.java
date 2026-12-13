package io.github.thesilver0913.xenon.mixins.bogiesearch;

import java.util.UUID;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import io.github.thesilver0913.xenon.server.RailPointSearch;
import jp.ngt.rtm.entity.train.EntityBogie;
import jp.ngt.rtm.rail.util.RailMap;

/**
 * 後ろの台車のレール上の位置探しを、同じ答えのまま速くする（{@link RailPointSearch}。管理者のフォークから移した）。
 * <p>
 * {@code updateBogiePos} の「前の台車との距離が車両の長さに一番近い点」を探す for 文の前、{@code indexMax} を決めた所で
 * 先に答えを求め、for 文は1回も回らないように {@code indexMax} を {@code indexMin - 1} にする。求めた答えは
 * for 文の後で {@code pIndex} を初めて読む所（{@code prevPosIndex} に入れる所）で {@code pIndex} へ戻す。ほかの分かれ道（先頭の台車、初めての位置）は元のまま。
 * <p>
 * あわせて、車両が見つからない台車は、読み込みから40tickは毎tick、その後は20tickに1回だけ車両を探す（探すたびに全Entityを調べる）。
 */
@Mixin(value = EntityBogie.class, remap = false)
public abstract class MixinEntityBogie_RailSearch {

    @Shadow
    private int split;

    @Unique
    private int xenon$found = Integer.MIN_VALUE;

    @Unique
    private int xenon$trainSearches;

    @ModifyVariable(
        method = "updateBogiePos(FFLjp/ngt/rtm/entity/train/EntityBogie;)Z",
        at = @At("STORE"),
        index = 16,
        require = 1)
    private int xenon$searchFirst(int indexMax, @Local(index = 15) int indexMin, @Local(index = 10) RailMap rm,
        @Local(index = 6) double py, @Local(argsOnly = true, ordinal = 1) float trainLength,
        @Local(argsOnly = true) EntityBogie frontBogie) {
        double[] fp = frontBogie.getPosBuf();
        double tlSq = trainLength * trainLength;
        this.xenon$found = RailPointSearch.search(rm, this.split, indexMin, indexMax, fp[0], fp[1], fp[2], py, tlSq, 0);
        // 元の for 文は回さない
        return indexMin - 1;
    }

    @ModifyVariable(
        method = "updateBogiePos(FFLjp/ngt/rtm/entity/train/EntityBogie;)Z",
        at = @At(value = "LOAD", ordinal = 0),
        index = 11,
        require = 1)
    private int xenon$useFound(int pIndex) {
        int found = this.xenon$found;
        if (found == Integer.MIN_VALUE) return pIndex;
        this.xenon$found = Integer.MIN_VALUE;
        return found;
    }

    @WrapOperation(
        method = "checkUnloadTrain()V",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/entity/train/EntityBogie;loadTrainFromUUID(Ljava/util/UUID;)Z"))
    private boolean xenon$searchLess(EntityBogie self, UUID uuid, Operation<Boolean> original) {
        int n = this.xenon$trainSearches++;
        if (n < 40 || n % 20 == 0) return original.call(self, uuid);
        return false;
    }
}
