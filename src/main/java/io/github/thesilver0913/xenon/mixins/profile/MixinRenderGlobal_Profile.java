package io.github.thesilver0913.xenon.mixins.profile;

import net.minecraft.client.renderer.RenderGlobal;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.profile.ChunkUpdateProfiler;

/** 「このブロックを描き直して」という知らせを数える。処理は変えない。 */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobal_Profile {

    @Inject(method = "markBlockForUpdate", at = @At("HEAD"), require = 0)
    private void xenon$markBlock(int x, int y, int z, CallbackInfo ci) {
        ChunkUpdateProfiler.mark(ChunkUpdateProfiler.BLOCK, x, y, z);
    }

    @Inject(method = "markBlockForRenderUpdate", at = @At("HEAD"), require = 0)
    private void xenon$markLight(int x, int y, int z, CallbackInfo ci) {
        ChunkUpdateProfiler.mark(ChunkUpdateProfiler.LIGHT, x, y, z);
    }

    @Inject(
        method = { "markBlockForUpdate", "markBlockForRenderUpdate", "markBlockRangeForRenderUpdate" },
        at = @At("RETURN"),
        require = 0)
    private void xenon$markEnd(CallbackInfo ci) {
        ChunkUpdateProfiler.markEnd();
    }

    @Inject(method = "markBlockRangeForRenderUpdate", at = @At("HEAD"), require = 0)
    private void xenon$markRange(int x1, int y1, int z1, int x2, int y2, int z2, CallbackInfo ci) {
        ChunkUpdateProfiler.mark(ChunkUpdateProfiler.RANGE, x1, y1, z1);
    }
}
