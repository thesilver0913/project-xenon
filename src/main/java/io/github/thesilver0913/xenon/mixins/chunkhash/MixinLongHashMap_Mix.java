package io.github.thesilver0913.xenon.mixins.chunkhash;

import net.minecraft.util.LongHashMap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 読み込まれたチャンクの表（{@code LongHashMap}）の振り分けを偏らなくする（{@code chunk_hash_mix}）。
 * <p>
 * 鍵はチャンクの座標（下位32ビットがx、上位32ビットがz）で、元は {@code x ^ z} で振り分けるので、xとzのXORが同じ
 * チャンクがすべて同じ行列に並ぶ。読み込まれた範囲が広がるほど行列が長くなり、表を引くたびにたどる数が増える
 * （ブロックを読むたび、エンティティを更新するたびに引かれる）。
 * <p>
 * 振り分けの計算（{@code getHashedKey}）の入口で、鍵の64ビットをよく混ぜてから元の計算に渡す（MurmurHash3の最後の混ぜ方）。
 * 鍵そのものと、表に入っているもの・引いた結果は変わらない。混ぜた値はこのメソッドの中だけで使い、表の項目には
 * 混ぜた振り分けの値が入るので、追加・検索・広げ直しのどこでも同じ振り分けになる。
 * クラスが読み込まれる前に差し替わるので、元の振り分けで作られた表がまざることはない（差し替わらなければ元のまま）。
 */
@Mixin(LongHashMap.class)
public abstract class MixinLongHashMap_Mix {

    @ModifyVariable(method = "getHashedKey", at = @At("HEAD"), argsOnly = true, require = 1)
    private static long xenon$mix(long key) {
        key ^= key >>> 33;
        key *= 0xff51afd7ed558ccdL;
        key ^= key >>> 33;
        key *= 0xc4ceb93fe5a35a99L;
        key ^= key >>> 33;
        return key;
    }
}
