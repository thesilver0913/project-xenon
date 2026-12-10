package io.github.thesilver0913.xenon.mixins.tickprofile;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

/**
 * H1：RTMのTileEntityの毎tickの更新の時間を、測っている間だけ数える（{@link io.github.thesilver0913.xenon.profile.TickProfiler}）。
 * <p>
 * 対象は毎tickの更新を持つRTMのクラスすべて。開発環境ではMCPの名前、本番ではsrgの名前なので両方を書く（どちらか一方だけが当たる）。
 * サブクラスの更新から親クラスの更新を呼ぶと入れ子になるが、受け止め・計測の側で扱う。
 */
@Mixin(
    targets = { "jp.ngt.rtm.rail.TileEntityTurnTableCore", "jp.ngt.rtm.rail.TileEntityMarker",
        "jp.ngt.rtm.rail.TileEntityLargeRailSwitchCore", "jp.ngt.rtm.rail.TileEntityLargeRailSlopeCore",
        "jp.ngt.rtm.rail.TileEntityLargeRailCore", "jp.ngt.rtm.rail.TileEntityLargeRailBase",
        "jp.ngt.rtm.electric.TileEntityConnector", "jp.ngt.rtm.electric.TileEntityElectricalWiring",
        "jp.ngt.rtm.electric.TileEntitySignal", "jp.ngt.rtm.electric.TileEntityConnectorBase",
        "jp.ngt.rtm.electric.TileEntitySignalConverter", "jp.ngt.rtm.electric.TileEntityDummyEW",
        "jp.ngt.rtm.block.tileentity.TileEntityTurnstile", "jp.ngt.rtm.block.tileentity.TileEntityTrainWorkBench",
        "jp.ngt.rtm.block.tileentity.TileEntitySignBoard", "jp.ngt.rtm.block.tileentity.TileEntityTurnplateParts",
        "jp.ngt.rtm.block.tileentity.TileEntityPole", "jp.ngt.rtm.block.tileentity.TileEntityTurnplate",
        "jp.ngt.rtm.block.tileentity.TileEntitySlot", "jp.ngt.rtm.block.tileentity.TileEntityMachineBase",
        "jp.ngt.rtm.block.tileentity.TileEntityRailroadSign", "jp.ngt.rtm.block.tileentity.TileEntityEffect",
        "jp.ngt.rtm.block.tileentity.TileEntityMirror", "jp.ngt.rtm.block.tileentity.TileEntityFlag",
        "jp.ngt.rtm.block.tileentity.TileEntityCrossingGate", "jp.ngt.rtm.block.tileentity.TileEntityConverter",
        "jp.ngt.rtm.block.tileentity.TileEntityMovingMachine", "jp.ngt.rtm.block.tileentity.TileEntityConverterCore" },
    remap = false)
public abstract class MixinRtmTileEntity_TickProfile {

    @WrapMethod(method = { "func_145845_h", "updateEntity" })
    private void xenon$wrapUpdate(Operation<Void> original) {
        net.minecraft.tileentity.TileEntity self = (net.minecraft.tileentity.TileEntity) (Object) this;
        if (!io.github.thesilver0913.xenon.profile.TickProfiler.active || self.getWorldObj() == null
            || self.getWorldObj().isRemote) {
            original.call();
            return;
        }
        long start = io.github.thesilver0913.xenon.profile.TickProfiler.enter();
        try {
            original.call();
        } finally {
            io.github.thesilver0913.xenon.profile.TickProfiler.exit(self, start);
        }
    }
}
