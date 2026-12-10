package io.github.thesilver0913.xenon.mixins.translucent;

import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.translucent.TranslucentFaces;

/** B4：TextureManager で付けたテクスチャを覚える（中で TextureUtil.bindTexture を呼ぶので、終わったあとに記録する） */
@Mixin(TextureManager.class)
public abstract class MixinTextureManager_TranslucentSkip {

    @Inject(method = "bindTexture", at = @At("RETURN"))
    private void xenon$rememberTexture(ResourceLocation texture, CallbackInfo ci) {
        TranslucentFaces.boundTexture = texture;
    }
}
