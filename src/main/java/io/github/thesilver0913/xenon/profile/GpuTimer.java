package io.github.thesilver0913.xenon.profile;

import java.nio.IntBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ARBTimerQuery;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GLContext;

/**
 * 車両の描画にGPUがかけた時間を、タイムスタンプのクエリ（OpenGL 3.3 か ARB_timer_query）で測る（B2を決めるための計測）。
 * <p>
 * 車両1両ごとに描画の前後でGPUの時刻を記録し、数フレームあとに結果が出たものから足し込む。結果を待たないので、
 * 描画を止めない。GPUが対応していなければ何もしない。描画スレッドだけで使う。
 */
final class GpuTimer {

    /** 使うクエリの数の上限（開始と終了で2つずつ使う） */
    private static final int MAX_QUERIES = 8192;

    private static int support = -1; // -1：まだ調べていない、0：使えない、1：GL33、2：ARB
    private static final int[] free = new int[MAX_QUERIES];
    private static int freeCount;
    private static int created;
    /** 結果待ちの組（開始, 終了）を出した順に並べた輪 */
    private static final int[] pending = new int[MAX_QUERIES];
    private static int pendingHead, pendingSize;
    private static int currentStart;

    static long gpuNanos;
    static int measured;
    static int skipped;

    private GpuTimer() {}

    static boolean available() {
        if (support < 0) {
            ContextCapabilities caps = GLContext.getCapabilities();
            support = caps.OpenGL33 ? 1 : caps.GL_ARB_timer_query ? 2 : 0;
        }
        return support > 0;
    }

    static void begin() {
        currentStart = 0;
        if (!available()) return;
        int start = take(), end = take();
        if (start == 0 || end == 0) {
            if (start != 0) free[freeCount++] = start;
            if (end != 0) free[freeCount++] = end;
            skipped++;
            return;
        }
        stamp(start);
        currentStart = start;
        // 終了用は end() で使う。輪には (開始, 終了) の順に入れる
        pending[(pendingHead + pendingSize) % MAX_QUERIES] = start;
        pending[(pendingHead + pendingSize + 1) % MAX_QUERIES] = end;
        pendingSize += 2;
    }

    static void end() {
        if (currentStart == 0) return;
        int end = pending[(pendingHead + pendingSize - 1) % MAX_QUERIES];
        stamp(end);
        currentStart = 0;
    }

    /** 結果が出たものから足し込む。GPUは順に処理するので、出ていないものが見つかったらそこで止める */
    static void collect() {
        if (support <= 0) return;
        while (pendingSize >= 2) {
            int start = pending[pendingHead], end = pending[(pendingHead + 1) % MAX_QUERIES];
            if (GL15.glGetQueryObjecti(end, GL15.GL_QUERY_RESULT_AVAILABLE) == 0) break;
            long t0 = result(start), t1 = result(end);
            if (t1 > t0) {
                gpuNanos += t1 - t0;
                measured++;
            }
            free[freeCount++] = start;
            free[freeCount++] = end;
            pendingHead = (pendingHead + 2) % MAX_QUERIES;
            pendingSize -= 2;
        }
    }

    private static int take() {
        if (freeCount > 0) return free[--freeCount];
        if (created >= MAX_QUERIES) return 0;
        IntBuffer ids = BufferUtils.createIntBuffer(64);
        GL15.glGenQueries(ids);
        int n = Math.min(64, MAX_QUERIES - created);
        for (int i = 0; i < n; i++) free[freeCount++] = ids.get(i);
        created += n;
        return free[--freeCount];
    }

    private static void stamp(int id) {
        if (support == 1) GL33.glQueryCounter(id, GL33.GL_TIMESTAMP);
        else ARBTimerQuery.glQueryCounter(id, ARBTimerQuery.GL_TIMESTAMP);
    }

    private static long result(int id) {
        return support == 1 ? GL33.glGetQueryObjecti64(id, GL15.GL_QUERY_RESULT)
            : ARBTimerQuery.glGetQueryObjecti64(id, GL15.GL_QUERY_RESULT);
    }
}
