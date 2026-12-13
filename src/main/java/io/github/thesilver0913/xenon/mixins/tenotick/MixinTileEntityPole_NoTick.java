package io.github.thesilver0913.xenon.mixins.tenotick;

import net.minecraft.tileentity.TileEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import jp.ngt.rtm.block.tileentity.TileEntityOrnament;
import jp.ngt.rtm.block.tileentity.TileEntityPole;

/**
 * 電柱（{@code TileEntityPole}）を、モデル名が入っていればサーバーで毎tick更新する一覧に入れない
 * （{@code te_no_tick}、フォークから移した。Nishi0622さん作）。
 * <p>
 * 電柱の {@code updateEntity} がするのは、モデル名が空のとき（古いデータ）に名前を入れることだけ。
 * 置いた直後（ワールドがまだない）とクライアントでは一覧に入れたままにし、名前が入っていれば先に抜ける。
 */
@Mixin(value = TileEntityPole.class, remap = false)
public abstract class MixinTileEntityPole_NoTick extends TileEntity {

    @Override
    public boolean canUpdate() {
        return this.worldObj == null || this.worldObj.isRemote || xenon$modelName().isEmpty();
    }

    @Inject(method = "updateEntity", at = @At("HEAD"), cancellable = true, remap = true)
    private void xenon$skipNamed(CallbackInfo ci) {
        if (!xenon$modelName().isEmpty()) ci.cancel();
    }

    private String xenon$modelName() {
        String name = ((TileEntityOrnament) (Object) this).getModelName();
        return name == null ? "" : name;
    }
}
