package io.github.thesilver0913.xenon.mixins.telist;

import java.util.List;

import net.minecraft.client.renderer.RenderGlobal;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.render.SkipEmptyRemoveList;

/**
 * 画面に描く装置（TileEntity）の一覧を、消す物がないときの removeAll で何もしない一覧に入れ替える。
 * 区画を作り直すたびに、その区画から消えた装置を一覧から消す処理が呼ばれ、消す物がなくても一覧を頭から全部たどる。
 * RTMの装置が数千ある所では、作り直し1回ごとに数千回の比較になる。一覧の中身と並びは変えない。
 * 区画の描き係は作られるときに一覧を受け取って持ち続けるので、一覧を作った直後（RenderGlobalのコンストラクタの最後）に入れ替える。
 */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobal_FastTileEntityList {

    @Shadow
    public List tileEntities;

    @SuppressWarnings("unchecked")
    @Inject(method = "<init>", at = @At("RETURN"))
    private void xenon$wrapTileEntityList(CallbackInfo ci) {
        if (!(tileEntities instanceof SkipEmptyRemoveList)) tileEntities = new SkipEmptyRemoveList(tileEntities);
    }
}
