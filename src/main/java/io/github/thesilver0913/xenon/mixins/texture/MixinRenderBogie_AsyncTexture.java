package io.github.thesilver0913.xenon.mixins.texture;

import net.minecraft.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.texture.TextureLoader;
import jp.ngt.rtm.entity.train.EntityBogie;
import jp.ngt.rtm.entity.train.EntityTrainBase;
import jp.ngt.rtm.entity.train.RenderBogie;
import jp.ngt.rtm.modelpack.modelset.ModelSetTrainClient;

/** B5の2：台車のテクスチャが裏で展開中なら、そのフレームは描かない（{@link TextureLoader}） */
@Mixin(value = RenderBogie.class, remap = false)
public abstract class MixinRenderBogie_AsyncTexture {

    @Inject(
        method = { "func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V",
            "doRender(Lnet/minecraft/entity/Entity;DDDFF)V" },
        at = @At("HEAD"),
        cancellable = true,
        require = 1)
    private void xenon$waitTextures(Entity entity, double x, double y, double z, float yaw, float partialTick,
        CallbackInfo ci) {
        if (!(entity instanceof EntityBogie)) return;
        EntityBogie bogie = (EntityBogie) entity;
        EntityTrainBase train = bogie.getTrain();
        if (train == null || !(train.getModelSet() instanceof ModelSetTrainClient)) return;
        ModelSetTrainClient set = (ModelSetTrainClient) train.getModelSet();
        int index = bogie.getBogieId();
        if (set.isDummy() || set.bogieModels == null || index < 0 || index >= set.bogieModels.length) return;
        if (!TextureLoader.ready(set.bogieModels[index])) ci.cancel();
    }
}
