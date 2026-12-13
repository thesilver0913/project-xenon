package io.github.thesilver0913.xenon.server;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;

import net.minecraft.world.ChunkCoordIntPair;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.ForgeChunkManager.Ticket;

import com.google.common.collect.ImmutableCollection;

/**
 * チャンクローダーの強制読み込みを、結果が変わらないときは呼ばない（管理者のフォークから移した。Nishi0622さん作）。
 * <p>
 * RTMの列車と無線の信号変換器は、毎tick、周りのチャンクと自分のチャンクを {@code ForgeChunkManager.forceChunk} に渡す。
 * forceChunk は登録済みのチャンクでも、呼ぶたびにワールド全体の強制読み込みの表を作り直すので、
 * チャンクローダーの数だけ毎tick重い。同じ順で呼んだ結果を先に計算し、今のチケットの中身と同じなら何もしない。
 */
public final class ChunkForcing {

    private ChunkForcing() {}

    /**
     * 列車の1両ぶん。{@code chunk_loader_narrow} がオンなら、周りのチャンクは確保せず、自分のチャンクだけを確保する。
     * <p>
     * KaizPatchXは周り (2r+1)² 個を順に確保するが、チケットの深さも r なので、残るのは周りのうち順番で最後になった
     * r-1 個と自分のチャンクだけ（どれが残るかは {@code HashSet} の並び次第）。その横のチャンクは、確保されたあと
     * サーバーのスレッドで読み込まれる。また、保存から読み込み直したチケットは、Forgeが深さを読まない
     * （{@code ForgeChunkManager} で該当の行がコメントになっている）ので、深さがMODの上限（既定25）になり、
     * サーバーを開き直したあとは1両ごとに周りの25個がそのまま確保され続ける。
     * 自分のチャンクだけを確保し、通ってきたチャンクと合わせて r 個まで残す（足りなければ古い順に外す）。
     */
    public static void forceTrain(Ticket ticket, Collection<ChunkCoordIntPair> chunks, ChunkCoordIntPair myChunk,
        int radius) {
        if (!NARROW) {
            force(ticket, chunks, myChunk);
            return;
        }
        if (ticket == null) return;
        ImmutableCollection<ChunkCoordIntPair> list = ticket.getChunkList();
        int keep = Math.max(1, radius);
        if (list.contains(myChunk) && list.size() <= keep) return;
        if (!list.contains(myChunk)) ForgeChunkManager.forceChunk(ticket, myChunk);
        // 古い順に外して、設定の数（r 個）にする。読み込み直したチケットは深さが r に設定されていないので、ここで合わせる
        Iterator<ChunkCoordIntPair> it = new ArrayList<>(ticket.getChunkList()).iterator();
        int extra = ticket.getChunkList()
            .size() - keep;
        while (extra > 0 && it.hasNext()) {
            ChunkCoordIntPair c = it.next();
            if (c.equals(myChunk)) continue;
            ForgeChunkManager.unforceChunk(ticket, c);
            --extra;
        }
    }

    private static final boolean NARROW = io.github.thesilver0913.xenon.config.XenonConfig.get()
        .isEnabled(io.github.thesilver0913.xenon.config.Feature.CHUNK_LOADER_NARROW);

    /** chunks を順に、最後に myChunk を強制読み込みにする（元の処理と同じ順）。結果が今と同じなら呼ばない */
    public static void force(Ticket ticket, Collection<ChunkCoordIntPair> chunks, ChunkCoordIntPair myChunk) {
        if (ticket == null) return;
        if (upToDate(ticket.getChunkList(), ticket.getChunkListDepth(), chunks, myChunk)) return;
        for (ChunkCoordIntPair chunk : chunks) ForgeChunkManager.forceChunk(ticket, chunk);
        ForgeChunkManager.forceChunk(ticket, myChunk);
    }

    /**
     * forceChunk を同じ順で呼んだ結果が、今のチケットの中身（登録順）と同じなら true。
     * チケットの中身は登録順に並び、上限 depth を超えると古い順に外される。
     */
    public static boolean upToDate(Collection<ChunkCoordIntPair> current, int depth,
        Collection<ChunkCoordIntPair> chunks, ChunkCoordIntPair myChunk) {
        if (!current.contains(myChunk)) return false;
        LinkedHashSet<ChunkCoordIntPair> result = new LinkedHashSet<>(current);
        for (ChunkCoordIntPair chunk : chunks) add(result, chunk, depth);
        add(result, myChunk, depth);
        if (result.size() != current.size()) return false;
        Iterator<ChunkCoordIntPair> a = current.iterator();
        Iterator<ChunkCoordIntPair> b = result.iterator();
        while (a.hasNext()) {
            if (!a.next()
                .equals(b.next())) return false;
        }
        return true;
    }

    private static void add(LinkedHashSet<ChunkCoordIntPair> set, ChunkCoordIntPair chunk, int depth) {
        if (set.add(chunk) && depth > 0 && set.size() > depth) {
            Iterator<ChunkCoordIntPair> it = set.iterator();
            it.next();
            it.remove();
        }
    }
}
