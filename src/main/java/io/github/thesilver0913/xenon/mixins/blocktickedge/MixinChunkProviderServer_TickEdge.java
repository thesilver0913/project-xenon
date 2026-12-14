package io.github.thesilver0913.xenon.mixins.blocktickedge;

import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/**
 * 草と菌糸が広がる先を調べるために、読み込まれていないチャンクを読み込ませない（{@code block_tick_edge}）。
 * <p>
 * 草と菌糸のランダムな更新は、前後左右1ブロックを調べ、{@code World.getBlock} は読み込まれていないチャンクを
 * その場で（サーバーのスレッドで、ディスクから）読み込む。プレイヤーの周りは、更新されるチャンクの外側にも
 * 読み込まれたチャンクがあるので起きないが、チャンクローダーが1つずつ確保したチャンクは周りが読み込まれておらず、
 * 端の草が隣のチャンクを次々に読み込む（読み込まれたチャンクは次の自動保存まで残る）。Minecraft 1.8以降は、
 * 同じ場合に草の更新を飛ばしている。
 * <p>
 * {@code BlockGrass} も、それを呼ぶ {@code WorldServer} も本MODより先に読み込まれるので、読み込む側で止める。
 * {@code provideChunk} がチャンクを読み込む呼び出し（{@code loadChunk}）の所で呼び出し元を調べ、草か菌糸の更新なら、
 * 読み込まずに空のチャンクを返す（草は隣を空気と見て、広がらない）。読み込まれているチャンクを頼まれたときは通らない。
 * <p>
 * 0.1.0-pre.10までは {@code provideChunk} の初めで、読み込まれているかを表で先に引いていた。表を引く回数が倍になり、
 * 表が偏っているとそれだけで重かったので、元の処理が読み込むと決めた所で止める形に変えた（結果は同じ）。
 */
@Mixin(ChunkProviderServer.class)
public abstract class MixinChunkProviderServer_TickEdge {

    @Shadow
    private Chunk defaultEmptyChunk;

    @WrapOperation(
        method = "provideChunk",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/gen/ChunkProviderServer;loadChunk(II)Lnet/minecraft/world/chunk/Chunk;"),
        require = 1)
    private Chunk xenon$noLoadForGrass(ChunkProviderServer self, int x, int z, Operation<Chunk> original) {
        if (fromGrassTick()) return this.defaultEmptyChunk;
        return original.call(self, x, z);
    }

    private static boolean fromGrassTick() {
        StackTraceElement[] stack = new Throwable().getStackTrace();
        // provideChunk ← World.getChunkFromChunkCoords ← World.getBlock など ← 草の更新。浅い所だけ見る
        int n = Math.min(stack.length, 10);
        for (int i = 1; i < n; i++) {
            String c = stack[i].getClassName();
            if (c.equals("net.minecraft.block.BlockGrass") || c.equals("net.minecraft.block.BlockMycelium")) {
                return true;
            }
        }
        return false;
    }
}
