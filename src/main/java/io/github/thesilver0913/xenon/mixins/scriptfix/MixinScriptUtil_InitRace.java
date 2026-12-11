package io.github.thesilver0913.xenon.mixins.scriptfix;

import javax.script.ScriptEngine;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import io.github.thesilver0913.xenon.script.LegacyNashorn;
import jdk.nashorn.api.scripting.NashornScriptEngineFactory;
import jp.ngt.ngtlib.io.ScriptUtil;

/**
 * C2：スクリプトの準備とスクリプトの実行の、複数スレッドでの不具合を直す。
 * <ul>
 * <li>準備（init）を1回だけにする。パックは複数スレッドで読み込まれるので、元は準備が同時に走り、
 * LaunchClassLoaderの除外リスト（HashSet）に同時に書き込んで、Forgeの項目（com.mojang. など）が消えることがあった。
 * 消えるとauthlibのクラスが二重に読み込まれ、NoClassDefFoundErrorで落ちる</li>
 * <li>古いJava 8（ランチャーに付いてくる8u51など）では、パックの読み込み中だけ、スクリプトの実行を1本ずつにする。
 * そのNashornは、エンジンどうしで共有する表を排他なしで書き換えるので、同時に動かすと固まることがある</li>
 * </ul>
 */
@Mixin(value = ScriptUtil.class, remap = false)
public abstract class MixinScriptUtil_InitRace {

    @Shadow
    private static NashornScriptEngineFactory SEM;

    @WrapMethod(method = "init")
    private static void xenon$initOnce(Operation<Void> original) {
        synchronized (ScriptUtil.class) {
            if (SEM == null) original.call();
        }
    }

    @WrapMethod(method = "doScript(Ljava/lang/String;Ljava/lang/String;)Ljavax/script/ScriptEngine;")
    private static ScriptEngine xenon$serialDoScript(String s, String fileName, Operation<ScriptEngine> original) {
        if (!LegacyNashorn.serialize()) return original.call(s, fileName);
        synchronized (LegacyNashorn.LOCK) {
            return original.call(s, fileName);
        }
    }

    @WrapMethod(method = "doScriptFunction")
    private static Object xenon$serialFunction(ScriptEngine se, String func, Object[] args,
        Operation<Object> original) {
        if (!LegacyNashorn.serialize()) return original.call(se, func, args);
        synchronized (LegacyNashorn.LOCK) {
            return original.call(se, func, args);
        }
    }
}
