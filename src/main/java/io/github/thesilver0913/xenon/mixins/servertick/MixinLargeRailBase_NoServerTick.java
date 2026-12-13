package io.github.thesilver0913.xenon.mixins.servertick;

import net.minecraft.tileentity.TileEntity;

import org.spongepowered.asm.mixin.Mixin;

import jp.ngt.rtm.rail.TileEntityLargeRailBase;

/**
 * 大型レールの土台（中心以外のブロック）を、サーバーのtickの巡回から外す（管理者のフォークから移した。Nishi0622さん作）。
 * <p>
 * 土台はサーバーでは毎tickすることがない（{@code updateEntity} はクライアントでだけ働く）。長い路線ではレールの
 * ブロックの数だけ土台があり、何もしなくても1つずつ呼ばれて負荷になる。クライアントでは今までどおり巡回する。
 * レールの中心（{@code TileEntityLargeRailCore} とその仲間）は {@link MixinLargeRailCore_KeepTick} で今までどおり巡回する。
 */
@Mixin(value = TileEntityLargeRailBase.class, remap = false)
public abstract class MixinLargeRailBase_NoServerTick extends TileEntity {

    @Override
    public boolean canUpdate() {
        return this.worldObj == null || this.worldObj.isRemote;
    }
}
