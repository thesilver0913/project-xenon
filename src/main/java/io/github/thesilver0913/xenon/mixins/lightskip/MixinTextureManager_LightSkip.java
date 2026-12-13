package io.github.thesilver0913.xenon.mixins.lightskip;

import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.translucent.LightFaces;

/** B3：TextureManager で付けたテクスチャを覚える */
@Mixin(TextureManager.class)
public abstract class MixinTextureManager_LightSkip {

    @Inject(method = "bindTexture", at = @At("RETURN"))
    private void xenon$rememberLightTexture(ResourceLocation texture, CallbackInfo ci) {
        LightFaces.boundTexture = texture;
    }
}
