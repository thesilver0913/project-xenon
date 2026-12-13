package io.github.thesilver0913.xenon.mixins.railorder;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import jp.kaiz.kaizpatch.rtm.rail.util.RailMapSection;
import jp.ngt.rtm.rail.BlockMarker;
import jp.ngt.rtm.rail.util.RailProperty;

/**
 * チャンクにまたがるレールを置くとき、区間の中心を置いてから土台を置く（{@code fix_rail_section_order}）。
 * <p>
 * KaizPatchX 1.10.4は、チャンクにまたがるレールをチャンクごとの区間に分け、全部の区間の土台を置いてから、
 * 区間の中心を置く。区間の中心の位置に別の区間の土台がもう置かれていると、中心を置くときにその土台が壊れ、
 * レールがまとめて消える（チャンクの境目との位置関係によって起きる）。KaizPatchXの未リリースの版では、
 * 中心を先に置くように直されている。本MODでは、土台を置く呼び出しをいったん覚えておき、
 * 中心を置き終えたところ（終点の印を消す前）でまとめて行う。途中で失敗して戻るときも、覚えた分は元どおり行う。
 */
@Mixin(value = BlockMarker.class, remap = false)
public abstract class MixinBlockMarker_SectionOrder {

    @Unique
    private static final ThreadLocal<Deque<List<Runnable>>> xenon$pending = ThreadLocal.withInitial(ArrayDeque::new);

    @Inject(method = "createSectionedRail", at = @At("HEAD"))
    private static void xenon$begin(CallbackInfoReturnable<Boolean> cir) {
        xenon$pending.get()
            .push(new ArrayList<>());
    }

    @WrapOperation(
        method = "createSectionedRail",
        at = @At(
            value = "INVOKE",
            target = "Ljp/kaiz/kaizpatch/rtm/rail/util/RailMapSection;setRail(Lnet/minecraft/world/World;Lnet/minecraft/block/Block;IIILjp/ngt/rtm/rail/util/RailProperty;)V"))
    private static void xenon$defer(RailMapSection map, World world, Block block, int x, int y, int z,
        RailProperty prop, Operation<Void> original) {
        List<Runnable> list = xenon$pending.get()
            .peek();
        if (list == null) {
            original.call(map, world, block, x, y, z, prop);
            return;
        }
        list.add(() -> original.call(map, world, block, x, y, z, prop));
    }

    /** 中心を置き終えたところ（終点の印を調べる前） */
    @Inject(
        method = "createSectionedRail",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBlock(III)Lnet/minecraft/block/Block;"),
        remap = true)
    private static void xenon$placeBases(CallbackInfoReturnable<Boolean> cir) {
        xenon$flush();
    }

    @Inject(method = "createSectionedRail", at = @At("RETURN"))
    private static void xenon$end(CallbackInfoReturnable<Boolean> cir) {
        xenon$flush();
        xenon$pending.get()
            .pop();
    }

    @Unique
    private static void xenon$flush() {
        List<Runnable> list = xenon$pending.get()
            .peek();
        if (list == null || list.isEmpty()) return;
        List<Runnable> run = new ArrayList<>(list);
        list.clear();
        for (Runnable r : run) r.run();
    }
}
