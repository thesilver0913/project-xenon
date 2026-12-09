package io.github.thesilver0913.xenon.mixins.normals;

import java.util.HashMap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import io.github.thesilver0913.xenon.model.VertexFaceMap;
import jp.ngt.ngtlib.renderer.model.GroupObject;

/** A9：頂点法線の計算で使う表を、引き当ての速い {@link VertexFaceMap} にする。計算の結果は変わらない。 */
@Mixin(value = GroupObject.class, remap = false)
public abstract class MixinGroupObject_FastNormals {

    @WrapOperation(method = "calcVertexNormals", at = @At(value = "NEW", target = "(I)Ljava/util/HashMap;"))
    private HashMap<?, ?> xenon$fastFaceMap(int initialCapacity, Operation<HashMap<?, ?>> original) {
        return new VertexFaceMap(initialCapacity);
    }
}
