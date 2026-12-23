package io.github.thesilver0913.xenon.mixins.chunksend;

import java.util.Iterator;
import java.util.Set;

import net.minecraft.entity.EntityTracker;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.IntHashMap;
import net.minecraft.world.chunk.Chunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.server.ChunkSendLookup;

/**
 * プレイヤーにチャンクを送ったときに、追跡している全エンティティをなめて「このチャンクにいるもの」を探すのをやめ、
 * チャンクが持つ一覧から引く（{@link ChunkSendLookup}）。なめる一覧を替えるだけで、判定と送信は元の処理が行う。
 */
@Mixin(EntityTracker.class)
public abstract class MixinEntityTracker_ChunkSend {

    @Shadow
    private IntHashMap trackedEntityIDs;

    @WrapOperation(
        method = "func_85172_a",
        at = @At(value = "INVOKE", target = "Ljava/util/Set;iterator()Ljava/util/Iterator;", remap = false),
        require = 1)
    private Iterator<?> xenon$inChunk(Set<?> set, Operation<Iterator<?>> original, EntityPlayerMP player, Chunk chunk) {
        Iterator<?> found = ChunkSendLookup.inChunk(this.trackedEntityIDs, chunk);
        return found != null ? found : original.call(set);
    }
}
