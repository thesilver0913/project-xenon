package io.github.thesilver0913.xenon.mixins.profile;

import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.thesilver0913.xenon.profile.LoadProfiler;
import jp.kaiz.kaizpatch.fixrtm.model.CachedPolygonModel;
import jp.kaiz.kaizpatch.fixrtm.modelpack.FIXModelPack;
import jp.ngt.ngtlib.renderer.model.PolygonModel;
import jp.ngt.ngtlib.renderer.model.VecAccuracy;

/** fixRTMのモデルキャッシュが当たったか外れたかを数える。処理は変えない。 */
@Mixin(value = CachedPolygonModel.class, remap = false)
public abstract class MixinCachedPolygonModel_Profile {

    @Inject(
        method = "getCachedModel(Ljp/kaiz/kaizpatch/fixrtm/modelpack/FIXModelPack;Lnet/minecraft/util/ResourceLocation;Ljp/ngt/ngtlib/renderer/model/VecAccuracy;)Ljp/ngt/ngtlib/renderer/model/PolygonModel;",
        at = @At("RETURN"))
    private void xenon$cacheResult(FIXModelPack pack, ResourceLocation resource, VecAccuracy accuracy,
        CallbackInfoReturnable<PolygonModel> cir) {
        LoadProfiler.cacheResult(cir.getReturnValue() != null);
    }
}
