package io.github.thesilver0913.xenon.mixins.culling;

import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.EntityLivingBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.culling.VehicleCulling;

/** エンティティを描く間だけ、そのとき使っている視錐台を覚える（OptiFineの影の描画など、別の視点から呼ばれるときはその視錐台になる） */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobal_VehicleCulling {

    @Inject(method = "renderEntities", at = @At("HEAD"))
    private void xenon$rememberCamera(EntityLivingBase viewer, ICamera camera, float partialTick, CallbackInfo ci) {
        VehicleCulling.camera = camera;
    }

    @Inject(method = "renderEntities", at = @At("RETURN"))
    private void xenon$forgetCamera(EntityLivingBase viewer, ICamera camera, float partialTick, CallbackInfo ci) {
        VehicleCulling.camera = null;
    }
}
