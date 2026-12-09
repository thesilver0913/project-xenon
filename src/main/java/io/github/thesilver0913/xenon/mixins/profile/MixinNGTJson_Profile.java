package io.github.thesilver0913.xenon.mixins.profile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import io.github.thesilver0913.xenon.profile.LoadProfiler.Section;
import jp.ngt.ngtlib.io.NGTJson;

/** JSONの解析時間を測る（サーバー・クライアント共通）。処理は変えない。 */
@Mixin(value = NGTJson.class, remap = false)
public abstract class MixinNGTJson_Profile {

    @Inject(method = "getObjectFromJson", at = @At("HEAD"))
    private static void xenon$jsonBegin(CallbackInfoReturnable<Object> cir) {
        LoadProfiler.begin(Section.JSON);
    }

    @Inject(method = "getObjectFromJson", at = @At("RETURN"))
    private static void xenon$jsonEnd(CallbackInfoReturnable<Object> cir) {
        LoadProfiler.end(Section.JSON);
    }
}
