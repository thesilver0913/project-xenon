package io.github.thesilver0913.xenon.server;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.MinecraftServer;

import jp.ngt.rtm.entity.train.util.Formation;

/**
 * 編成ごとに、車両の位置を送るtickを決める（管理者のフォークから移した。Nishi0622さん作）。
 * <p>
 * 元は車両ごとに「追跡を始めてから何tick目か」で決めていたので、同じ編成でも車両によって送るtickがずれていた。
 * クライアントは届いた位置へ3tickかけて寄せるだけなので、サーバーのtickが遅れると、送るtickのずれた隣どうしの車両が
 * 交互に進んで見えて、連結面で食い込んだり離れたりする。同じ編成の車両と台車は同じtickに送り、編成ごとにtickをずらす。
 * <p>
 * サーバーのtickが遅れているときは、次の位置が届くまでに150ms（3tick）を超えそうなら、早めに送る（編成ごとに止まって見えないように）。
 * 状態は保存しない。サーバーのスレッドだけが使う。
 */
public final class FormationSendTiming {

    private static final double SLACK_MS = 2.0D;

    private static final class State {

        int decisionTick = Integer.MIN_VALUE;
        boolean sendNow;
        boolean initialized;
        int lastSendTick;
        long lastSendNanos;
    }

    private static final Map<Formation, State> STATES = new WeakHashMap<>();
    private static int clockTick = Integer.MIN_VALUE;
    private static long clockNanos;
    /** サーバーの1tickの長さ（ms）。直近のtickをならした値 */
    private static double tickMillis = 50.0D;

    private FormationSendTiming() {}

    /** 台車：編成でそろえた決まった間隔 */
    public static boolean fixedTick(Formation formation, int frequency) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return false;
        return (server.getTickCounter() + (formation.id & 0xFFFFL)) % frequency == 0;
    }

    /** 車両：編成でそろえ、サーバーが遅れていれば早めに送る */
    public static boolean trainTick(Formation formation, int frequency) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return false;
        int tick = server.getTickCounter();
        if (!ServerSwitches.adaptiveSend) return (tick + (formation.id & 0xFFFFL)) % frequency == 0;
        if (tick != clockTick) {
            long now = System.nanoTime();
            if (clockTick != Integer.MIN_VALUE) {
                double dt = Math.min(500.0D, (now - clockNanos) * 1.0E-6D);
                tickMillis += (dt - tickMillis) * 0.1D;
            }
            clockTick = tick;
            clockNanos = now;
        }
        State st = STATES.get(formation);
        if (st == null) {
            st = new State();
            STATES.put(formation, st);
        }
        if (st.decisionTick != tick) {
            st.decisionTick = tick;
            boolean send;
            if (!st.initialized) {
                st.initialized = true;
                st.lastSendTick = tick - (int) ((formation.id & 0xFFFFL) % frequency);
                st.lastSendNanos = clockNanos;
                send = false;
            } else {
                double elapsed = (clockNanos - st.lastSendNanos) * 1.0E-6D;
                send = tick - st.lastSendTick >= frequency || elapsed + tickMillis > frequency * 50.0D + SLACK_MS;
            }
            if (send) {
                st.lastSendTick = tick;
                st.lastSendNanos = clockNanos;
            }
            st.sendNow = send;
        }
        return st.sendNow;
    }
}
