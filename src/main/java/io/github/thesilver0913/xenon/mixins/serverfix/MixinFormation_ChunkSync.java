package io.github.thesilver0913.xenon.mixins.serverfix;

import java.util.Arrays;

import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import jp.ngt.rtm.entity.train.EntityTrainBase;
import jp.ngt.rtm.entity.train.util.Formation;
import jp.ngt.rtm.entity.train.util.FormationEntry;

/**
 * 編成の車両と台車の、所属するチャンクのずれを直す（管理者のフォークから移した。Nishi0622さん作）。
 * <p>
 * 車両と台車は先頭車の更新（{@code Formation.updateTrainMovement}）の中で動かされるので、自分の更新が来るまで
 * 所属チャンクが前の位置のままになる。その間に保存されると、座標と保存先のチャンクが食い違い、
 * Cauldron系（Mohistなど）のサーバーは読み込み時にそのEntityを消す（再起動で列車が消える）。
 * 動かし終えたところで、バニラが各Entityの更新の後にする所属チャンクの付け替えを、同じように行う。
 * <p>
 * あわせて、保存のあとで編成が短くなっていたとき（他の車両が消えたときなど）に、読み込みで範囲外の番号が来ても
 * 落とさず、編成を伸ばして受け入れる。
 */
@Mixin(value = Formation.class, remap = false)
public abstract class MixinFormation_ChunkSync {

    @Shadow
    public FormationEntry[] entries;

    @Inject(method = "updateTrainMovement()V", at = @At("TAIL"))
    private void xenon$syncChunks(CallbackInfo ci) {
        for (FormationEntry entry : this.entries) {
            if (entry == null) continue;
            EntityTrainBase train = entry.train;
            if (train == null || train.worldObj == null || train.worldObj.isRemote) continue;
            xenon$syncChunk(train);
            if (train.existBogies()) {
                xenon$syncChunk(train.getBogie(0));
                xenon$syncChunk(train.getBogie(1));
            }
        }
    }

    @Unique
    private static void xenon$syncChunk(Entity entity) {
        if (entity == null || entity.isDead) return;
        World world = entity.worldObj;
        // まだワールドに追加されていないEntityは触らない
        if (world == null || !entity.addedToChunk) return;
        int cx = MathHelper.floor_double(entity.posX / 16.0D);
        int cy = MathHelper.floor_double(entity.posY / 16.0D);
        int cz = MathHelper.floor_double(entity.posZ / 16.0D);
        if (entity.chunkCoordX == cx && entity.chunkCoordY == cy && entity.chunkCoordZ == cz) return;
        // チャンクごとアンロードされた車両も編成には残っている。ワールドにいないものをチャンクに入れると複製になる
        if (world.getEntityByID(entity.getEntityId()) != entity) return;
        if (world.getChunkProvider()
            .chunkExists(entity.chunkCoordX, entity.chunkCoordZ)) {
            world.getChunkFromChunkCoords(entity.chunkCoordX, entity.chunkCoordZ)
                .removeEntityAtIndex(entity, entity.chunkCoordY);
        }
        if (world.getChunkProvider()
            .chunkExists(cx, cz)) {
            entity.addedToChunk = true;
            world.getChunkFromChunkCoords(cx, cz)
                .addEntity(entity);
        } else {
            entity.addedToChunk = false;
        }
    }

    @Inject(method = "setEntry(Ljp/ngt/rtm/entity/train/util/FormationEntry;I)V", at = @At("HEAD"), cancellable = true)
    private void xenon$acceptOutOfRange(FormationEntry entry, int index, CallbackInfo ci) {
        if (index < 0) {
            ci.cancel();
        } else if (index >= this.entries.length) {
            this.entries = Arrays.copyOf(this.entries, index + 1);
        }
    }
}
