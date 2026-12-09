package io.github.thesilver0913.xenon.mixins.probe;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import io.github.thesilver0913.xenon.ProjectXenon;
import jp.ngt.rtm.RTMCore;

/**
 * 段階0の動作確認用。RTMCore.preInit の先頭でログを1行出すだけで、処理は変えない。
 * remap = false：KaizPatchXのメソッドは難読化されていないので、名前の対応表を使わない。
 */
@Mixin(value = RTMCore.class, remap = false)
public abstract class MixinRTMCore_Probe {

    @Inject(method = "preInit", at = @At("HEAD"))
    private void xenon$probe(FMLPreInitializationEvent event, CallbackInfo ci) {
        ProjectXenon.LOG.info("[probe] Mixin applied: RTMCore.preInit reached (KaizPatchX {})", kaizPatchVersion());
    }

    /** 定数はコンパイル時に埋め込まれるため、実行中のKaizPatchXの版はリフレクションで読む */
    private static String kaizPatchVersion() {
        try {
            return String.valueOf(
                Class.forName("jp.kaiz.kaizpatch.KaizPatchX")
                    .getField("VERSION")
                    .get(null));
        } catch (ReflectiveOperationException e) {
            return "unknown";
        }
    }
}
