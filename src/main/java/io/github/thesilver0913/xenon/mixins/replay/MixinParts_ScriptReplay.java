package io.github.thesilver0913.xenon.mixins.replay;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.replay.ScriptReplay;
import jp.ngt.rtm.render.Parts;
import jp.ngt.rtm.render.PartsRenderer;

/**
 * B1：記録の途中で、部品の表示リストをまだ作っていない（作るには表示リストの記録を止める必要がある）ときは、
 * 記録を使えないことにする。記録は捨てられ、そのフレームは普通に描かれる（そこで表示リストが作られる）。
 */
@Mixin(value = Parts.class, remap = false)
public abstract class MixinParts_ScriptReplay {

    @Inject(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/ngtlib/renderer/GLHelper;generateGLList()Ljp/ngt/ngtlib/renderer/DisplayList;"),
        cancellable = true,
        require = 1)
    private void xenon$checkRecordable(PartsRenderer<?, ?> renderer, CallbackInfo ci) {
        if (ScriptReplay.recording) {
            ScriptReplay.dirty = true;
            ci.cancel();
        }
    }
}
