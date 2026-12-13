package io.github.thesilver0913.xenon.mixins.soundindex;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;

import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.thesilver0913.xenon.pack.ArchiveIndex;
import jp.ngt.rtm.modelpack.RTMResourceManager;

/** 音のzipの中のファイルを、zipごとに覚えた並びから引く（{@code sound_zip_index}、クライアント） */
@Mixin(value = RTMResourceManager.class, remap = false)
public abstract class MixinRTMResourceManager_SoundIndex {

    @Inject(method = "getInputStreamFromZip", at = @At("HEAD"), cancellable = true)
    private void xenon$indexed(String zipPath, ResourceLocation location, Charset charset,
        CallbackInfoReturnable<InputStream> cir) throws IOException {
        cir.setReturnValue(ArchiveIndex.streamFromSoundZip(zipPath, location, charset));
    }
}
