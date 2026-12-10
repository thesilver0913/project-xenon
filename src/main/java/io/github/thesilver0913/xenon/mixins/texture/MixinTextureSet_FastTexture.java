package io.github.thesilver0913.xenon.mixins.texture;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.texture.RtmTextures;
import jp.ngt.ngtlib.renderer.model.Material;
import jp.ngt.ngtlib.renderer.model.TextureSet;

/** B5：RTMのモデルが使うテクスチャを覚える */
@Mixin(value = TextureSet.class, remap = false)
public abstract class MixinTextureSet_FastTexture {

    @Inject(
        method = "<init>(Ljp/ngt/ngtlib/renderer/model/Material;IZ[Ljava/lang/String;)V",
        at = @At("RETURN"),
        require = 1)
    private void xenon$register(Material material, int size, boolean alpha, String[] args, CallbackInfo ci) {
        RtmTextures.register((TextureSet) (Object) this);
    }
}
