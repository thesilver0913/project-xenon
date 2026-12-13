package io.github.thesilver0913.xenon.mixins.archiveindex;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.thesilver0913.xenon.pack.ArchiveIndex;
import jp.ngt.ngtlib.io.NGTFileLoader;

/** パックのzipの中のファイルを、zipごとの名前の表から引く（{@code archive_index}） */
@Mixin(value = NGTFileLoader.class, remap = false)
public abstract class MixinNGTFileLoader_ArchiveIndex {

    @Inject(method = "getStreamFromArchive", at = @At("HEAD"), cancellable = true)
    private static void xenon$indexed(File file, String suffix, CallbackInfoReturnable<InputStream> cir)
        throws IOException {
        InputStream stream = ArchiveIndex.streamFromArchive(file, suffix);
        if (stream != null) cir.setReturnValue(stream);
    }
}
