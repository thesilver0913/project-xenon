package io.github.thesilver0913.xenon.mixins.packdigest;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.pack.PackDigestMemo;
import jp.kaiz.kaizpatch.fixrtm.modelpack.FIXFileLoader;

/** パックを全部開き終えたら、SHA-1の覚え書きを書き出す（{@code pack_digest_cache}） */
@Mixin(value = FIXFileLoader.class, remap = false)
public abstract class MixinFIXFileLoader_SaveDigest {

    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void xenon$save(CallbackInfo ci) {
        PackDigestMemo.save();
    }
}
