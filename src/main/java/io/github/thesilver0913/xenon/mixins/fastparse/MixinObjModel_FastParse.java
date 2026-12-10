package io.github.thesilver0913.xenon.mixins.fastparse;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.model.FastParse;
import jp.ngt.ngtlib.renderer.model.ObjModel;

/** D1：OBJの座標の読み取りを速くする（結果は元と同じ） */
@Mixin(value = ObjModel.class, remap = false)
public abstract class MixinObjModel_FastParse {

    @WrapOperation(
        method = { "parseVertex", "parseVertexNormal", "parseTextureCoordinate" },
        at = @At(value = "INVOKE", target = "Ljava/lang/Float;parseFloat(Ljava/lang/String;)F"))
    private float xenon$parseFloat(String s, Operation<Float> original) {
        float f = FastParse.parseFloatOrNaN(s);
        return f == f ? f : original.call(s);
    }
}
