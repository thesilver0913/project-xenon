package io.github.thesilver0913.xenon.mixins.profile;

import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.entity.EntityLivingBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.profile.ChunkUpdateProfiler;

/** 区画（16×16×16）の描画用のデータを作り直した数と時間を測る。処理は変えない。OptiFineが作り直しを置き換えているときは当たらない。 */
@Mixin(WorldRenderer.class)
public abstract class MixinWorldRenderer_Profile {

    @Shadow
    public boolean needsUpdate;

    /** 描き終わった状態から作り直しの要る状態に変えた知らせ */
    @Unique
    private String xenon$dirtyCause;

    @Inject(method = "markDirty", at = @At("HEAD"), require = 0)
    private void xenon$dirty(CallbackInfo ci) {
        if (!needsUpdate) xenon$dirtyCause = ChunkUpdateProfiler.dirtyCause();
    }

    @Inject(method = "updateRenderer", at = @At("HEAD"), require = 0)
    private void xenon$rebuildBegin(EntityLivingBase viewer, CallbackInfo ci) {
        ChunkUpdateProfiler.rebuildBegin();
    }

    @Inject(method = "updateRenderer", at = @At("RETURN"), require = 0)
    private void xenon$rebuildEnd(EntityLivingBase viewer, CallbackInfo ci) {
        ChunkUpdateProfiler.rebuildEnd(xenon$dirtyCause);
        xenon$dirtyCause = null;
    }
}
