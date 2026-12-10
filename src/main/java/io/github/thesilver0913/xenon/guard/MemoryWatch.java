package io.github.thesilver0913.xenon.guard;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import io.github.thesilver0913.xenon.ProjectXenon;

/**
 * メモリの見張り：GCのあとでも古い世代（長く残るオブジェクトの置き場）が一定以上埋まっていたら、ログとチャットで知らせる。
 * <p>
 * JVMは、古い世代を片付けるGCのたびに「片付けたあとの使用量」がしきい値を越えたかを数えている（collection usage threshold）。
 * その回数を5秒ごとに見るだけなので、負担はほとんどない。ゲームの挙動は変えない。
 * （JVMの通知の仕組みはMinecraftの中では届かないことがあったので使わない）
 */
public final class MemoryWatch {

    private static final long POLL_MILLIS = 5000;
    private static final long CHAT_INTERVAL_NANOS = TimeUnit.MINUTES.toNanos(10);

    private static volatile String pendingWarning;

    private MemoryWatch() {}

    /** 見張りを始める。percent は古い世代の最大量に対する割合 */
    public static void start(int percent) {
        List<MemoryPoolMXBean> pools = new ArrayList<>();
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            if (pool.getType() != MemoryType.HEAP || !pool.isCollectionUsageThresholdSupported()) continue;
            // 若い世代（Eden・Survivor）はGCのたびに空になるので見ない。古い世代だけを見る
            if (!pool.getName()
                .contains("Old Gen")
                && !pool.getName()
                    .contains("Tenured"))
                continue;
            pool.setCollectionUsageThreshold(maxOf(pool.getUsage()) / 100 * percent);
            pools.add(pool);
        }
        if (pools.isEmpty()) {
            ProjectXenon.LOG
                .info("[memory_guard] No old-generation heap pool supports watching; memory_guard is inactive");
            return;
        }
        Thread thread = new Thread(() -> watch(pools), "Project Xenon memory watch");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
        ProjectXenon.LOG.info(
            "[memory_guard] Watching the heap: warn when the old generation is above {}% after garbage collection",
            percent);
    }

    private static void watch(List<MemoryPoolMXBean> pools) {
        long[] seen = new long[pools.size()];
        long lastChat = 0;
        boolean chatted = false;
        while (true) {
            try {
                Thread.sleep(POLL_MILLIS);
            } catch (InterruptedException e) {
                return;
            }
            for (int i = 0; i < pools.size(); i++) {
                MemoryPoolMXBean pool = pools.get(i);
                long count = pool.getCollectionUsageThresholdCount();
                if (count == seen[i]) continue;
                seen[i] = count;
                MemoryUsage after = pool.getCollectionUsage();
                if (after == null) continue;
                long max = maxOf(after);
                String numbers = (after.getUsed() >> 20) + " / " + (max >> 20) + " MB";
                ProjectXenon.LOG.warn(
                    "[memory_guard] Heap is still {} ({}%) full after garbage collection ({}). "
                        + "The game may freeze or show the out-of-memory screen; saving and restarting is recommended.",
                    numbers,
                    Math.round(100.0 * after.getUsed() / max),
                    pool.getName());
                long now = System.nanoTime();
                if (!chatted || now - lastChat >= CHAT_INTERVAL_NANOS) {
                    chatted = true;
                    lastChat = now;
                    pendingWarning = numbers;
                }
            }
        }
    }

    private static long maxOf(MemoryUsage usage) {
        return usage.getMax() > 0 ? usage.getMax()
            : Runtime.getRuntime()
                .maxMemory();
    }

    /** チャットに出す知らせがあれば返して消す（クライアントのティックから呼ぶ） */
    static String takePendingWarning() {
        String w = pendingWarning;
        if (w != null) pendingWarning = null;
        return w;
    }
}
