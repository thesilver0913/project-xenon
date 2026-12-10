package io.github.thesilver0913.xenon.mixins.replay;

import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.replay.ScriptReplay;

/** B1：記録の途中でテクスチャが初めて読み込まれる（中身の転送が表示リストに入ってしまう）ときは、記録を使えないことにする */
@Mixin(TextureManager.class)
public abstract class MixinTextureManager_ScriptReplay {

    @Inject(method = "bindTexture", at = @At("HEAD"))
    private void xenon$checkLoaded(ResourceLocation texture, CallbackInfo ci) {
        if (ScriptReplay.recording && ((TextureManager) (Object) this).getTexture(texture) == null) {
            ScriptReplay.textureLoadedWhileRecording(texture);
        }
    }
}
