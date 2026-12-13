package io.github.thesilver0913.xenon.mixins.tenotick;

import net.minecraft.tileentity.TileEntity;

import org.spongepowered.asm.mixin.Mixin;

import jp.ngt.rtm.block.tileentity.TileEntityEffect;

/**
 * 効果のブロック（{@code TileEntityEffect}）を、毎tick更新する一覧に入れない（{@code te_no_tick}、フォークから移した。Nishi0622さん作）。
 * <p>
 * {@code updateEntity} は {@code shouldUpdateAsAtomicBomb()} が真のときだけ働くが、1.10.4では常に偽を返すので、
 * 何もしない。伯方では3.5万個あり、何もしないのに毎tick巡回されていた。
 */
@Mixin(value = TileEntityEffect.class, remap = false)
public abstract class MixinTileEntityEffect_NoTick extends TileEntity {

    @Override
    public boolean canUpdate() {
        return false;
    }
}
