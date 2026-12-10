package io.github.thesilver0913.xenon.mixins.translucent;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import jp.ngt.rtm.modelpack.modelset.ModelSetBase;
import jp.ngt.rtm.render.ModelObject;
import jp.ngt.rtm.render.PartsRenderer;

@Mixin(value = PartsRenderer.class, remap = false)
public interface PartsRendererAccessor {

    @Accessor("modelSet")
    ModelSetBase xenon$getModelSet();

    @Accessor("modelObj")
    ModelObject xenon$getModelObject();
}
