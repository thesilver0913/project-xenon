package io.github.thesilver0913.xenon.mixins.replay;

import net.minecraft.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import io.github.thesilver0913.xenon.replay.ReplayModel;
import io.github.thesilver0913.xenon.replay.ScriptReplay;
import jp.ngt.rtm.entity.train.EntityBogie;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;
import jp.ngt.rtm.render.ModelObject;
import jp.ngt.rtm.render.PartsRenderer;

/**
 * B1：車両と台車の描画スクリプトの render を、遠いときは記録の再生で済ませる（{@link ScriptReplay}）。
 * マウスで触れる部品を探す選択用の描画（段255）と、車両・台車以外の物（レール・信号・設置物）は対象にしない。
 */
@Mixin(value = PartsRenderer.class, remap = false)
public abstract class MixinPartsRenderer_ScriptReplay {

    @WrapMethod(method = "execScriptFunc")
    private void xenon$replay(String func, Object[] args, Operation<Void> original) {
        if (!"render".equals(func) || args == null
            || args.length < 3
            || !(args[1] instanceof Integer)
            || !(args[0] instanceof EntityVehicleBase || args[0] instanceof EntityBogie)) {
            original.call(func, args);
            return;
        }
        int pass = (Integer) args[1];
        PartsRenderer<?, ?> self = (PartsRenderer<?, ?>) (Object) this;
        ModelObject model = ((PartsRendererReplayAccessor) self).xenon$replayModelObject();
        if (pass < 0 || pass > 254 || model == null || !((ReplayModel) model).xenon$replaySafe()) {
            original.call(func, args);
            return;
        }
        ScriptReplay.render((Entity) args[0], (pass << 8) | (self.currentMatId & 0xFF), self, original, func, args);
    }
}
