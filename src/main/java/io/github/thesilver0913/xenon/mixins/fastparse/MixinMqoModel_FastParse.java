package io.github.thesilver0913.xenon.mixins.fastparse;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import io.github.thesilver0913.xenon.model.FastParse;
import jp.ngt.ngtlib.renderer.model.MqoModel;

/**
 * D1：MQOの面の行から V(…)・UV(…)・M(…)、オブジェクトの行から "…" を取り出す処理を、正規表現を使わない同じ処理にする。
 * 知らない正規表現が渡されたときは元の処理に任せる。
 */
@Mixin(value = MqoModel.class, remap = false)
public abstract class MixinMqoModel_FastParse {

    @WrapOperation(
        method = { "getVertexIndex", "getUV", "getMaterial", "getGroupObjectName" },
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/ngtlib/renderer/model/MqoModel;getMatchedString(Ljava/util/regex/Matcher;)Ljava/lang/String;"))
    private String xenon$findDelimited(MqoModel self, Matcher matcher, Operation<String> original,
        @Local(argsOnly = true) String line) {
        Pattern p = matcher.pattern();
        if (p.flags() == 0) {
            String open;
            char close;
            switch (p.pattern()) {
                case "V\\((.+?)\\)":
                    open = "V(";
                    close = ')';
                    break;
                case "UV\\((.+?)\\)":
                    open = "UV(";
                    close = ')';
                    break;
                case "M\\((.+?)\\)":
                    open = "M(";
                    close = ')';
                    break;
                case "\"(.+?)\"":
                    open = "\"";
                    close = '"';
                    break;
                default:
                    return original.call(self, matcher);
            }
            String s = FastParse.findDelimited(line, open, close);
            // 元の処理は、見つからないと group(1) の IllegalStateException を受けて "" を返す
            return s != null ? s : "";
        }
        return original.call(self, matcher);
    }
}
