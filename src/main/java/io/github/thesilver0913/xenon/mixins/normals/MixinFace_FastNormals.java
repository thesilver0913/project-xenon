package io.github.thesilver0913.xenon.mixins.normals;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import jp.ngt.ngtlib.math.Vec3;
import jp.ngt.ngtlib.renderer.model.Face;

/**
 * A9：頂点法線の計算（Face.calcVertexNormals）の中で、結果を使わずに捨てている角度の計算（Vec3.getAngle、acos）を省く。
 * getAngle は値を計算して返すだけで、ほかに影響しないので、省いても結果は変わらない。
 */
@Mixin(value = Face.class, remap = false)
public abstract class MixinFace_FastNormals {

    @WrapOperation(
        method = "calcVertexNormals",
        at = @At(value = "INVOKE", target = "Ljp/ngt/ngtlib/math/Vec3;getAngle(Ljp/ngt/ngtlib/math/Vec3;)D"))
    private double xenon$skipUnusedAngle(Vec3 self, Vec3 other, Operation<Double> original) {
        return 0.0D;
    }
}
