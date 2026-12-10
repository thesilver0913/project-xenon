package io.github.thesilver0913.xenon.mixins.texture;

import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.compat.XenonShaders;
import io.github.thesilver0913.xenon.replay.ScriptReplay;
import io.github.thesilver0913.xenon.texture.FastTexture;
import io.github.thesilver0913.xenon.texture.RtmTextures;

/**
 * B5の1：RTMのテクスチャを初めて結び付けるとき、元の SimpleTexture の代わりに {@link FastTexture} で読み込む。
 * シェーダーを使っている間（OptiFineのシェーダーは法線などのテクスチャを SimpleTexture の中で一緒に読む）と、
 * B1の記録の途中（転送の命令が表示リストに入ってしまう）は、元の手順に任せる。
 */
@Mixin(TextureManager.class)
public abstract class MixinTextureManager_FastTexture {

    @Inject(method = "bindTexture", at = @At("HEAD"))
    private void xenon$fastLoad(ResourceLocation texture, CallbackInfo ci) {
        TextureManager self = (TextureManager) (Object) this;
        if (ScriptReplay.recording || !RtmTextures.contains(texture)
            || self.getTexture(texture) != null
            || XenonShaders.active()) return;
        self.loadTexture(texture, new FastTexture(texture, null));
    }
}
