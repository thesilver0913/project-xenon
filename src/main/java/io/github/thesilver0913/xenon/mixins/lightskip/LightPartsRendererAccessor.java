package io.github.thesilver0913.xenon.mixins.lightskip;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import jp.ngt.rtm.modelpack.modelset.ModelSetBase;
import jp.ngt.rtm.render.ModelObject;
import jp.ngt.rtm.render.PartsRenderer;

@Mixin(value = PartsRenderer.class, remap = false)
public interface LightPartsRendererAccessor {

    @Accessor("modelSet")
    ModelSetBase xenon$lightModelSet();

    @Accessor("modelObj")
    ModelObject xenon$lightModelObject();
}
