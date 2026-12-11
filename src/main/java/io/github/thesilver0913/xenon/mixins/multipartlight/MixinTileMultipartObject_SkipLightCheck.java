package io.github.thesilver0913.xenon.mixins.multipartlight;

import net.minecraft.block.Block;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/**
 * ForgeMultipart（ProjectRedなどの土台）は、クライアントで部品のデータ（handleDescPacket）を受け取り、
 * 部品の組み合わせに合う形の装置を作り直すとき、World.setBlock で同じブロックを置き直す。
 * ブロックは変わらないので置き直しは何もしないが、World.setBlock は必ず明るさを計算し直す（func_147451_t）。
 * このときはまだ新しい装置も部品も入っていないので、光る部品（ランタンなど）の光がないものとして計算され、
 * 周りの明るさを消して回る。明かりの多い場所ではログインの直後に何十万回も明るさが変わり、何十秒も止まる。
 * クライアントで、すでに同じブロック（メタデータ0）が置かれているときは、置き直しを飛ばす。
 * 明るさはサーバーから届いたチャンクのデータのままになる（サーバーは部品の光を入れて計算している）。
 */
@Pseudo
@Mixin(targets = "codechicken.multipart.TileMultipart$", remap = false)
public abstract class MixinTileMultipartObject_SkipLightCheck {

    @WrapOperation(
        method = "handleDescPacket",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;setBlock(IIILnet/minecraft/block/Block;)Z",
            remap = true),
        require = 0)
    private boolean xenon$skipSameBlock(World world, int x, int y, int z, Block block, Operation<Boolean> original) {
        if (world.isRemote && world.getBlock(x, y, z) == block && world.getBlockMetadata(x, y, z) == 0) {
            // 置き直しても何も変わらない（World.setBlock が false を返す）場合。明るさの計算だけを省く
            return false;
        }
        return original.call(world, x, y, z, block);
    }
}
