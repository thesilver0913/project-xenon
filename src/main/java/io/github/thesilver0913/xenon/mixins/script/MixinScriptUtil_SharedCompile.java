package io.github.thesilver0913.xenon.mixins.script;

import javax.script.ScriptEngine;
import javax.script.ScriptException;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import io.github.thesilver0913.xenon.script.SharedScripts;
import jdk.nashorn.api.scripting.NashornScriptEngineFactory;
import jp.ngt.ngtlib.io.ScriptUtil;

/**
 * A3：ScriptUtil.doScript(String, String) を、共有エンジンとコンパイル済みスクリプトの使い回しに置き換える。
 * 使えないとき（共有エンジンを作れない、別のクラスローダーから呼ばれた）は元の処理を呼ぶ。
 */
@Mixin(value = ScriptUtil.class, remap = false)
public abstract class MixinScriptUtil_SharedCompile {

    @Shadow
    private static NashornScriptEngineFactory SEM;

    @Shadow
    private static void init() {}

    @WrapMethod(method = "doScript(Ljava/lang/String;Ljava/lang/String;)Ljavax/script/ScriptEngine;")
    private static ScriptEngine xenon$sharedCompile(String s, String fileName, Operation<ScriptEngine> original) {
        if (SEM == null) {
            init(); // クラスローダーの除外設定（javax.・jdk.nashorn.）と工場の用意。元の処理の最初と同じ
        }
        ScriptEngine se;
        try {
            se = SharedScripts.eval(SEM, s, fileName);
        } catch (ScriptException e) {
            throw new RuntimeException("Script exec error" + "\n" + s, e); // 元と同じ形で投げる
        }
        return se != null ? se : original.call(s, fileName);
    }
}
