package io.github.thesilver0913.xenon.mixins.servertick;

import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.world.ChunkCoordIntPair;
import net.minecraftforge.common.ForgeChunkManager.Ticket;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.server.ChunkForcing;
import jp.ngt.rtm.entity.train.EntityTrainBase;
import jp.ngt.rtm.entity.train.util.TrainState.TrainStateType;

/**
 * 列車のチャンクローダーで、毎tickの強制読み込みを結果が変わらないときは呼ばない（{@link ChunkForcing}）。
 * 元は「周りのチャンクを1つずつ forceChunk」→「自分のチャンクを forceChunk」の順。前者を飛ばし、後者の所でまとめて判断する。
 */
@Mixin(value = EntityTrainBase.class, remap = false)
public abstract class MixinEntityTrainBase_ChunkForce {

    @Shadow
    private Ticket ticket;

    @Shadow
    @Final
    private Set<ChunkCoordIntPair> loadedChunks;

    @WrapOperation(
        method = "forceChunkLoading(II)V",
        at = @At(value = "INVOKE", target = "Ljava/util/Set;forEach(Ljava/util/function/Consumer;)V"))
    private void xenon$deferNeighbours(Set<?> set, Consumer<?> action, Operation<Void> original) {
        // 下の forceChunk の所でまとめて行う
    }

    @WrapOperation(
        method = "forceChunkLoading(II)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraftforge/common/ForgeChunkManager;forceChunk(Lnet/minecraftforge/common/ForgeChunkManager$Ticket;Lnet/minecraft/world/ChunkCoordIntPair;)V"))
    private void xenon$forceIfChanged(Ticket t, ChunkCoordIntPair myChunk, Operation<Void> original) {
        EntityTrainBase self = (EntityTrainBase) (Object) this;
        int r = self.getTrainStateData(TrainStateType.State_ChunkLoader.id);
        ChunkForcing.forceTrain(t, this.loadedChunks, myChunk, r);
    }
}
