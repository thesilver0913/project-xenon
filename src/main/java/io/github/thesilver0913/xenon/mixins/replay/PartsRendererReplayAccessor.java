package io.github.thesilver0913.xenon.mixins.replay;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import jp.ngt.rtm.render.ModelObject;
import jp.ngt.rtm.render.PartsRenderer;

@Mixin(value = PartsRenderer.class, remap = false)
public interface PartsRendererReplayAccessor {

    @Accessor("modelObj")
    ModelObject xenon$replayModelObject();
}
