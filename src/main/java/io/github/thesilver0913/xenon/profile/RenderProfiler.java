package io.github.thesilver0913.xenon.profile;

import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import net.minecraft.client.Minecraft;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import io.github.thesilver0913.xenon.ProjectXenon;

/**
 * 描画の重さを測る（段階2の計測用、クライアントだけ）。
 * 1フレームの長さと、RTMの車両・レールの描画にかかった時間を、10秒ごとにログへ出す。
 * 部品の描画の回数、描いた形式の数、車両の描画にGPUがかけた時間も出す（B2を決めるための計測）。
 * Mixinから呼ばれるカウンターは描画スレッドだけで触るので、同期はしない。
 */
public final class RenderProfiler {

    private static final long INTERVAL_NANOS = 10_000_000_000L;
    private static final int MAX_FRAMES = 4096;

    // Mixinから足し込む値（描画スレッドだけ）
    private static long vehicleNanos;
    private static int vehicleCount;
    private static long vehicleStart;
    /** 車両の描画時間を段ごとに：0は通常の段、1は半透明の段（MinecraftForgeClient.getRenderPass()） */
    private static final long[] vehiclePassNanos = new long[2];
    private static int scriptRenderCalls;
    private static int pickPasses;
    private static long railNanos;
    private static int railCount;
    private static long railStart;
    /** 部品の描画（Parts.render）の回数。B1の記録の中で数えたものも含む（記録から再生した分は replayedPartDraws） */
    public static int partDraws;
    private static int partListCalls;
    private static long partListNanos;
    private static int replays;
    private static int replayedPartDraws;
    /** このフレームに描いた形式（描画スクリプトのレンダラー）。形式ごとにまとめたときの命令の数の見積もりに使う */
    private static final Set<Object> FRAME_MODELS = Collections.newSetFromMap(new IdentityHashMap<>());
    private static int modelTypesSum;

    private final long[] frameNanos = new long[MAX_FRAMES];
    private int frames;
    private long lastFrameStart;
    private long intervalStart;

    public static void vehicleBegin() {
        GpuTimer.begin();
        vehicleStart = System.nanoTime();
    }

    public static void vehicleEnd() {
        long t = System.nanoTime() - vehicleStart;
        GpuTimer.end();
        vehicleNanos += t;
        vehicleCount++;
        vehiclePassNanos[net.minecraftforge.client.MinecraftForgeClient.getRenderPass() == 1 ? 1 : 0] += t;
    }

    public static void scriptRender(Object renderer, boolean pick) {
        scriptRenderCalls++;
        if (pick) pickPasses++;
        else FRAME_MODELS.add(renderer);
    }

    /** 部品の表示リストを1回呼んだ（nanos はその呼び出しにかかったCPUの時間） */
    public static void partList(long nanos) {
        partListCalls++;
        partListNanos += nanos;
    }

    /** B1の記録を1回再生した（parts はその記録に入っている部品の描画の数） */
    public static void replay(int parts) {
        replays++;
        replayedPartDraws += parts;
    }

    public static void railBegin() {
        railStart = System.nanoTime();
    }

    public static void railEnd() {
        railNanos += System.nanoTime() - railStart;
        railCount++;
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        long now = System.nanoTime();
        if (Minecraft.getMinecraft().theWorld == null) {
            // タイトル画面などでは測らない
            reset(now);
            lastFrameStart = 0;
            return;
        }
        if (lastFrameStart != 0 && frames < MAX_FRAMES) {
            frameNanos[frames++] = now - lastFrameStart;
        }
        modelTypesSum += FRAME_MODELS.size();
        FRAME_MODELS.clear();
        GpuTimer.collect();
        lastFrameStart = now;
        if (intervalStart == 0) {
            reset(now);
        } else if (now - intervalStart >= INTERVAL_NANOS && frames > 0) {
            report(now);
            reset(now);
        }
    }

    private void report(long now) {
        long[] sorted = Arrays.copyOf(frameNanos, frames);
        Arrays.sort(sorted);
        long sum = 0;
        for (long v : sorted) sum += v;
        double avgMs = sum / 1e6 / frames;
        double p99Ms = sorted[Math.min(frames - 1, (int) Math.ceil(frames * 0.99) - 1)] / 1e6;
        double maxMs = sorted[frames - 1] / 1e6;
        double seconds = (now - intervalStart) / 1e9;
        ProjectXenon.LOG.info(
            String.format(
                "[profile] frames: fps=%.1f, avg=%.2f ms, p99=%.2f ms, max=%.2f ms (%d frames / %.1f s)",
                frames / seconds,
                avgMs,
                p99Ms,
                maxMs,
                frames,
                seconds));
        ProjectXenon.LOG.info(
            String.format(
                "[profile] rtm per frame: vehicles=%.1f (%.2f ms: normal pass %.2f ms, translucent pass %.2f ms), "
                    + "script render calls=%.1f (pick passes %.1f), rails=%.1f (%.2f ms)",
                vehicleCount / (double) frames,
                vehicleNanos / 1e6 / frames,
                vehiclePassNanos[0] / 1e6 / frames,
                vehiclePassNanos[1] / 1e6 / frames,
                scriptRenderCalls / (double) frames,
                pickPasses / (double) frames,
                railCount / (double) frames,
                railNanos / 1e6 / frames));
        ProjectXenon.LOG.info(
            String.format(
                "[profile] rtm draws per frame: model types=%.1f, part draws=%.1f (list calls %.1f, %.2f ms cpu), "
                    + "replays=%.1f (part draws inside %.1f), vehicle gpu=%s",
                modelTypesSum / (double) frames,
                partDraws / (double) frames,
                partListCalls / (double) frames,
                partListNanos / 1e6 / frames,
                replays / (double) frames,
                replayedPartDraws / (double) frames,
                !GpuTimer.available() ? "unsupported"
                    : GpuTimer.measured == 0 ? "n/a"
                        : String.format(
                            "%.2f ms (%d measured, %d skipped)",
                            GpuTimer.gpuNanos / 1e6 / frames,
                            GpuTimer.measured,
                            GpuTimer.skipped)));
        ChunkUpdateProfiler.report(frames, seconds);
    }

    private void reset(long now) {
        frames = 0;
        intervalStart = now;
        vehicleNanos = 0;
        vehicleCount = 0;
        vehiclePassNanos[0] = 0;
        vehiclePassNanos[1] = 0;
        scriptRenderCalls = 0;
        pickPasses = 0;
        railNanos = 0;
        railCount = 0;
        partDraws = 0;
        partListCalls = 0;
        partListNanos = 0;
        replays = 0;
        replayedPartDraws = 0;
        modelTypesSum = 0;
        GpuTimer.gpuNanos = 0;
        GpuTimer.measured = 0;
        GpuTimer.skipped = 0;
        ChunkUpdateProfiler.reset();
    }
}
