package io.github.thesilver0913.xenon.mixins.fastparse;

import java.util.regex.Matcher;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import io.github.thesilver0913.xenon.model.FastParse;
import jp.ngt.ngtlib.renderer.model.PolygonModel;

/** D1：モデルファイルの行ごとの空白の置き換えと、数値の読み取りを速くする（結果は元と同じ） */
@Mixin(value = PolygonModel.class, remap = false)
public abstract class MixinPolygonModel_FastParse {

    /** preParse の line.replaceAll("\\s+", " ") を、正規表現を使わない同じ処理にする */
    @WrapOperation(
        method = "preParse",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/regex/Matcher;replaceAll(Ljava/lang/String;)Ljava/lang/String;"))
    private String xenon$collapseWhitespace(Matcher matcher, String replacement, Operation<String> original,
        @Local(argsOnly = true) String line) {
        if (" ".equals(replacement) && "\\s+".equals(
            matcher.pattern()
                .pattern())
            && matcher.pattern()
                .flags() == 0) {
            return FastParse.collapseWhitespace(line);
        }
        return original.call(matcher, replacement);
    }

    @WrapOperation(
        method = "getFloat",
        at = @At(value = "INVOKE", target = "Ljava/lang/Float;parseFloat(Ljava/lang/String;)F"))
    private float xenon$parseFloat(String s, Operation<Float> original) {
        float f = FastParse.parseFloatOrNaN(s);
        return f == f ? f : original.call(s);
    }
}
