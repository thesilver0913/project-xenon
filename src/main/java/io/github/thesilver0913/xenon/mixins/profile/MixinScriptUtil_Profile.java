package io.github.thesilver0913.xenon.mixins.profile;

import javax.script.ScriptEngine;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import io.github.thesilver0913.xenon.profile.LoadProfiler.Section;
import jp.ngt.ngtlib.io.ScriptUtil;

/**
 * スクリプトの評価時間を測る（サーバー・クライアント共通）。処理は変えない。
 * A3（script_cache）が元の処理を呼ばずに返す場合も測れるよう、メソッド全体を外側から包む。
 * 優先度を高くして（値を大きくして）、A3の包みより外側に来るようにする。
 */
@Mixin(value = ScriptUtil.class, remap = false, priority = 1500)
public abstract class MixinScriptUtil_Profile {

    @WrapMethod(method = "doScript(Ljava/lang/String;Ljava/lang/String;)Ljavax/script/ScriptEngine;")
    private static ScriptEngine xenon$profileScript(String script, String fileName, Operation<ScriptEngine> original) {
        LoadProfiler.begin(Section.SCRIPT_EVAL);
        try {
            return original.call(script, fileName);
        } finally {
            LoadProfiler.end(Section.SCRIPT_EVAL);
        }
    }
}
