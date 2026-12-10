package io.github.thesilver0913.xenon.mixins.renderguard;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import io.github.thesilver0913.xenon.guard.RenderGuard;
import jp.ngt.rtm.render.PartsRenderer;

/**
 * C1：描画スクリプトの関数（render・onRightClick・onRightDrag）の呼び出しはすべて execScriptFunc を通るので、
 * ここで例外を受け止める。準備（init）は別の道を通り、load_guard が受け持つ。
 */
@Mixin(value = PartsRenderer.class, remap = false)
public abstract class MixinPartsRenderer_RenderGuard {

    @WrapMethod(method = "execScriptFunc")
    private void xenon$guardScript(String func, Object[] args, Operation<Void> original) {
        // 止める単位は描画する物（render(t, …)・onRightClick(t, …) の最初の引数）。GUIの描画のように物がなければレンダラー
        Object key = args != null && args.length > 0 && args[0] != null ? args[0] : this;
        if (RenderGuard.isSuspended(key)) return;
        try {
            original.call(func, args);
        } catch (RuntimeException e) {
            String name;
            try {
                name = ((PartsRenderer<?, ?>) (Object) this).getModelName();
            } catch (RuntimeException e2) {
                name = "(unknown)";
            }
            RenderGuard.onError(key, name, func, "render".equals(func), e);
        }
    }
}
