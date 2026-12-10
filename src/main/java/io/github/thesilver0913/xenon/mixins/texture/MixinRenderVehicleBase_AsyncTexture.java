package io.github.thesilver0913.xenon.mixins.texture;

import net.minecraft.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.texture.TextureLoader;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;
import jp.ngt.rtm.entity.vehicle.RenderVehicleBase;
import jp.ngt.rtm.modelpack.modelset.ModelSetVehicleBase;
import jp.ngt.rtm.modelpack.modelset.ModelSetVehicleBaseClient;

/** B5の2：車両のテクスチャが裏で展開中なら、そのフレームは描かない（{@link TextureLoader}） */
@Mixin(value = RenderVehicleBase.class, remap = false)
public abstract class MixinRenderVehicleBase_AsyncTexture {

    @Inject(
        method = { "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V",
            "doRender(Lnet/minecraft/entity/Entity;DDDFF)V" },
        at = @At("HEAD"),
        cancellable = true,
        require = 1)
    private void xenon$waitTextures(Entity entity, double x, double y, double z, float yaw, float partialTick,
        CallbackInfo ci) {
        if (!(entity instanceof EntityVehicleBase)) return;
        ModelSetVehicleBase<?> set = ((EntityVehicleBase<?>) entity).getModelSet();
        if (!(set instanceof ModelSetVehicleBaseClient) || set.isDummy()) return;
        if (!TextureLoader.ready(((ModelSetVehicleBaseClient<?>) set).vehicleModel)) ci.cancel();
    }
}
