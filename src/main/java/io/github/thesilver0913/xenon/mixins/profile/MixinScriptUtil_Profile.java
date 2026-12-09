package io.github.thesilver0913.xenon.mixins.profile;

import javax.script.ScriptEngine;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import io.github.thesilver0913.xenon.profile.LoadProfiler.Section;
import jp.ngt.ngtlib.io.ScriptUtil;

/** スクリプトのコンパイルと評価の時間を記録する。他の2つの doScript はこれを呼ぶので、ここだけ測る。 */
@Mixin(value = ScriptUtil.class, remap = false)
public abstract class MixinScriptUtil_Profile {

    @Inject(method = "doScript(Ljava/lang/String;Ljava/lang/String;)Ljavax/script/ScriptEngine;", at = @At("HEAD"))
    private static void xenon$scriptBegin(String script, String fileName, CallbackInfoReturnable<ScriptEngine> cir) {
        LoadProfiler.begin(Section.SCRIPT_EVAL);
    }

    @Inject(method = "doScript(Ljava/lang/String;Ljava/lang/String;)Ljavax/script/ScriptEngine;", at = @At("RETURN"))
    private static void xenon$scriptEnd(String script, String fileName, CallbackInfoReturnable<ScriptEngine> cir) {
        LoadProfiler.end(Section.SCRIPT_EVAL);
    }
}
