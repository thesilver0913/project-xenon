package io.github.thesilver0913.xenon.mixins.tickprofile;

import java.util.List;

import net.minecraft.entity.EntityTracker;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.chunk.Chunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.profile.TickProfiler;

/**
 * H1：Minecraftの追跡（誰にどのエンティティを見せるか）の時間を、2つに分けて測る。
 * <ul>
 * <li>追跡している全エンティティの更新（動いたら近くのプレイヤーを確かめ直す、位置を送る）</li>
 * <li>4ブロック以上動いたプレイヤーごとに、追跡している全エンティティを確かめ直す総当たり。時間は全体から前者を引いて出し、
 * 回数は確かめた組（プレイヤーとエンティティ）の数</li>
 * </ul>
 * プレイヤーにチャンクを送るたびの、そのチャンクのエンティティの探しも測る。<br>
 * 前者は1つずつ時計を読むので、その分だけ少し多めに出る。サーバーだけ（EntityTrackerはサーバーにしかない）。
 */
@Mixin(EntityTracker.class)
public abstract class MixinEntityTracker_TickProfile {

    @Unique
    private static long xenon$entryNanos, xenon$entries, xenon$pairs;

    @WrapMethod(method = "updateTrackedEntities")
    private void xenon$timeAll(Operation<Void> original) {
        if (!TickProfiler.active) {
            original.call();
            return;
        }
        xenon$entryNanos = xenon$entries = xenon$pairs = 0;
        long start = System.nanoTime();
        try {
            original.call();
        } finally {
            long total = System.nanoTime() - start;
            TickProfiler.sectionTotal("EntityTracker.updateTrackedEntities", total, 1);
            TickProfiler.sectionTotal("EntityTracker: each entry", xenon$entryNanos, xenon$entries);
            TickProfiler.sectionTotal("EntityTracker: moved players x all", total - xenon$entryNanos, xenon$pairs);
        }
    }

    @WrapOperation(
        method = "updateTrackedEntities",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityTrackerEntry;sendLocationToAllClients(Ljava/util/List;)V"))
    private void xenon$timeEntry(EntityTrackerEntry entry, List<?> players, Operation<Void> original) {
        if (!TickProfiler.active) {
            original.call(entry, players);
            return;
        }
        long start = System.nanoTime();
        original.call(entry, players);
        xenon$entryNanos += System.nanoTime() - start;
        xenon$entries++;
    }

    @WrapOperation(
        method = "updateTrackedEntities",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityTrackerEntry;tryStartWachingThis(Lnet/minecraft/entity/player/EntityPlayerMP;)V"))
    private void xenon$countPair(EntityTrackerEntry entry, EntityPlayerMP player, Operation<Void> original) {
        if (TickProfiler.active) xenon$pairs++;
        original.call(entry, player);
    }

    @WrapMethod(method = "func_85172_a")
    private void xenon$timeSentChunk(EntityPlayerMP player, Chunk chunk, Operation<Void> original) {
        if (!TickProfiler.active) {
            original.call(player, chunk);
            return;
        }
        long start = System.nanoTime();
        original.call(player, chunk);
        TickProfiler.sectionTotal("EntityTracker: chunk sent to player", System.nanoTime() - start, 1);
    }
}
