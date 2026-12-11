package io.github.thesilver0913.xenon.mixins.signal;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import jp.ngt.rtm.electric.TileEntitySignal;
import jp.ngt.rtm.modelpack.modelset.ModelSetSignal;

/**
 * クライアントで信号機のデータを受け取ったとき、区画の作り直しを、区画に描かれる部分が変わったときだけにする。
 * 区画に描かれるのは、信号機を置いた元のブロック（向き・ブロック・土台のデータ）とモデルの選び方だけで、
 * 信号の強さや表示の中身はRTMが毎フレーム描く。元は受け取るたびに作り直していたので、
 * 信号が1tickに何度も書き換わる所（Signal Controllerなど）では、区画の作り直しが続いていた。
 * クライアントで同じモデル名を受け取ったときは、選んであるモデルを捨てない（元は毎回捨てて選び直していた）。
 */
@Mixin(value = TileEntitySignal.class, remap = false)
public abstract class MixinTileEntitySignal_RedrawOnChange {

    @Shadow
    public int blockDirection;
    @Shadow
    private String modelName;
    @Shadow
    private Block renderBlock;
    @Shadow
    private ModelSetSignal myModelSet;

    @Unique
    private boolean xenon$redrawnOnce;
    @Unique
    private int xenon$prevDirection;
    @Unique
    private Block xenon$prevBlock;
    @Unique
    private String xenon$prevModel;
    @Unique
    private String xenon$lastBase = "";

    @Inject(method = "readFromNBT", at = @At("HEAD"), remap = true)
    private void xenon$rememberBefore(NBTTagCompound nbt, CallbackInfo ci) {
        xenon$prevDirection = blockDirection;
        xenon$prevBlock = renderBlock;
        xenon$prevModel = modelName;
    }

    @WrapOperation(
        method = "readFromNBT",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/electric/TileEntitySignal;setModelName(Ljava/lang/String;)V",
            remap = false),
        remap = true)
    private void xenon$keepSameModel(TileEntitySignal self, String name, Operation<Void> original) {
        World world = ((net.minecraft.tileentity.TileEntity) (Object) this).getWorldObj();
        // サーバーでは元のまま（同じ名前でも保存と送信の印を付ける処理を通す）
        if (world != null && world.isRemote && myModelSet != null && name.equals(modelName)) return;
        original.call(self, name);
    }

    @WrapOperation(
        method = "readFromNBT",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;markBlockForUpdate(III)V", remap = true),
        remap = true)
    private void xenon$redrawOnlyOnChange(World world, int x, int y, int z, Operation<Void> original,
        @Local(argsOnly = true) NBTTagCompound nbt) {
        String base = nbt.hasKey("BaseBlockData") ? nbt.getCompoundTag("BaseBlockData")
            .toString() : "";
        if (xenon$redrawnOnce && xenon$prevDirection == blockDirection
            && xenon$prevBlock == renderBlock
            && xenon$prevModel != null
            && xenon$prevModel.equals(modelName)
            && base.equals(xenon$lastBase)) {
            return;
        }
        xenon$redrawnOnce = true;
        xenon$lastBase = base;
        original.call(world, x, y, z);
    }
}
