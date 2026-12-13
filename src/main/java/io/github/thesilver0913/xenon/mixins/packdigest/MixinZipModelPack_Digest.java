package io.github.thesilver0913.xenon.mixins.packdigest;

import java.io.File;
import java.io.InputStream;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import io.github.thesilver0913.xenon.pack.PackDigestMemo;
import jp.kaiz.kaizpatch.fixrtm.util.DigestUtils;

/** zipのパックのSHA-1を、大きさと更新時刻が前回と同じなら計算し直さない（{@code pack_digest_cache}） */
@Mixin(targets = "jp.kaiz.kaizpatch.fixrtm.modelpack.FIXFileLoader$ZipModelPack", remap = false)
public abstract class MixinZipModelPack_Digest {

    @WrapOperation(
        method = "<init>(Ljava/io/File;Ljava/nio/charset/Charset;)V",
        at = @At(
            value = "INVOKE",
            target = "Ljp/kaiz/kaizpatch/fixrtm/util/DigestUtils;sha1Hex(Ljava/io/InputStream;)Ljava/lang/String;"))
    private String xenon$memo(DigestUtils utils, InputStream stream, Operation<String> original,
        @Local(argsOnly = true) File file) {
        return PackDigestMemo.digest(file, stream, () -> original.call(utils, stream));
    }
}
