package io.github.thesilver0913.xenon.mixins.servertick;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

import javax.script.ScriptEngine;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import jp.ngt.ngtlib.io.ScriptUtil;

/**
 * スクリプトに無い関数を呼んだときの例外を、エンジンと関数ごとに1回だけ出す（管理者のフォークから移した。Nishi0622さん作）。
 * <p>
 * {@code doScriptIgnoreError} はパックのスクリプトの関数を毎tick呼ぶ。関数が無いと、毎回 NoSuchMethodException と
 * スタックトレースをログに出し続け、それ自体が重かった。1回目は今までどおり出し、2回目からは呼ばずに null を返す
 * （呼んでも null が返るだけなので、動きは変わらない）。
 */
@Mixin(value = ScriptUtil.class, remap = false)
public abstract class MixinScriptUtil_MissingOnce {

    @Unique
    private static final Map<ScriptEngine, Set<String>> xenon$MISSING = Collections
        .synchronizedMap(new WeakHashMap<ScriptEngine, Set<String>>());

    @Inject(
        method = "doScriptIgnoreError(Ljavax/script/ScriptEngine;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/Object;",
        at = @At("HEAD"),
        cancellable = true)
    private static void xenon$skipMissing(ScriptEngine se, String func, Object[] args,
        CallbackInfoReturnable<Object> cir) {
        Set<String> missing = xenon$MISSING.get(se);
        if (missing != null && missing.contains(func)) cir.setReturnValue(null);
    }

    @WrapOperation(
        method = "doScriptIgnoreError(Ljavax/script/ScriptEngine;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/Object;",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/ngtlib/io/ScriptUtil;doScriptFunction(Ljavax/script/ScriptEngine;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object xenon$rememberMissing(ScriptEngine se, String func, Object[] args,
        Operation<Object> original) {
        try {
            return original.call(se, func, args);
        } catch (RuntimeException e) {
            if (e.getCause() instanceof NoSuchMethodException) {
                xenon$MISSING.computeIfAbsent(se, k -> ConcurrentHashMap.newKeySet())
                    .add(func);
            }
            throw e;
        }
    }
}
