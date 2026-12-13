package io.github.thesilver0913.xenon.mixins.filelisting;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.thesilver0913.xenon.pack.ModsListing;
import jp.ngt.ngtlib.io.FileMatcher;
import jp.ngt.ngtlib.io.NGTFileLoader;
import jp.ngt.ngtlib.io.ScanResult;

/** mods以下を探すたびに全部たどり直さず、覚えた一覧に照らす（{@code file_listing_cache}） */
@Mixin(value = NGTFileLoader.class, remap = false)
public abstract class MixinNGTFileLoader_Listing {

    @Inject(
        method = "findFile([Ljp/ngt/ngtlib/io/FileMatcher;)Ljp/ngt/ngtlib/io/ScanResult;",
        at = @At("HEAD"),
        cancellable = true)
    private static void xenon$fromListing(FileMatcher[] matchers, CallbackInfoReturnable<ScanResult> cir) {
        cir.setReturnValue(ModsListing.findFile(matchers));
    }
}
