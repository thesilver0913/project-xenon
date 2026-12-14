package io.github.thesilver0913.xenon.profile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import io.github.thesilver0913.xenon.ProjectXenon;

/**
 * H1：サーバーの1tickの内訳を測る（{@code /xenon profile}）。
 * <p>
 * RTMのエンティティ（車両・台車・設置物など）とTileEntity（レール・信号・架線・設置物など）の毎tickの更新を、
 * 種類（クラス）ごとに集計する。入れ子の呼び出し（サブクラスの更新から親クラスの更新を呼ぶなど）は、いちばん外側だけを数える。
 * 車両の位置の送信と、列車の中の重そうな処理（編成の移動・チャンクの確保・台車の当たり判定）は、別に「内訳」として数える。
 * <p>
 * 測っていない間の手間は、静的なフラグを1回読むだけ。集計はサーバーのスレッドだけで行う（クライアントの世界の更新は数えない）。
 */
public final class TickProfiler {

    /** 測っている間だけ true（サーバーのスレッドで書き、各所で読む） */
    public static volatile boolean active;

    private static final class Stat {

        long calls, nanos, maxNanos;
        String maxWhere;
    }

    private static final Map<String, Stat> OBJECTS = new HashMap<>();
    private static final Map<String, Stat> SECTIONS = new HashMap<>();
    private static int depth;
    private static long endAt;
    private static ICommandSender requester;
    private static long tickStart, ticks, tickNanos, tickMax, wallStart;

    public TickProfiler() {}

    // ---- コマンドから ----

    public static synchronized void start(int seconds, ICommandSender sender) {
        OBJECTS.clear();
        SECTIONS.clear();
        ticks = tickNanos = tickMax = 0;
        tickStart = 0;
        requester = sender;
        wallStart = System.nanoTime();
        endAt = wallStart + seconds * 1_000_000_000L;
        active = true;
        ProjectXenon.LOG.info("[tick_profile] Started for {} s", seconds);
    }

    public static synchronized void stop() {
        if (active) finish();
    }

    // ---- Mixinから（サーバーのスレッド） ----

    /** 更新の入口。いちばん外側なら開始時刻、入れ子なら0 */
    public static long enter() {
        return depth++ == 0 ? System.nanoTime() : 0L;
    }

    public static void exit(Object object, long start) {
        depth--;
        if (start == 0L || !active) return;
        long dt = System.nanoTime() - start;
        add(
            OBJECTS,
            object.getClass()
                .getSimpleName(),
            dt,
            object);
    }

    /** 内訳（入れ子でも数える） */
    public static void section(String name, long start) {
        if (!active) return;
        add(SECTIONS, name, System.nanoTime() - start, null);
    }

    /** 内訳を、1tick分まとめて足す（時間は合計、回数は calls） */
    public static void sectionTotal(String name, long nanos, long calls) {
        if (!active) return;
        add(SECTIONS, name, nanos, null, calls);
    }

    private static void add(Map<String, Stat> map, String key, long dt, Object where) {
        add(map, key, dt, where, 1);
    }

    private static void add(Map<String, Stat> map, String key, long dt, Object where, long calls) {
        Stat s = map.get(key);
        if (s == null) map.put(key, s = new Stat());
        s.calls += calls;
        s.nanos += dt;
        if (dt > s.maxNanos) {
            s.maxNanos = dt;
            s.maxWhere = where == null ? null : describe(where);
        }
    }

    private static String describe(Object o) {
        if (o instanceof TileEntity) {
            TileEntity te = (TileEntity) o;
            int dim = te.getWorldObj() == null ? 0 : te.getWorldObj().provider.dimensionId;
            return "dim " + dim + " " + te.xCoord + "," + te.yCoord + "," + te.zCoord;
        }
        if (o instanceof Entity) {
            Entity e = (Entity) o;
            return "dim " + e.dimension
                + " "
                + (int) Math.floor(e.posX)
                + ","
                + (int) Math.floor(e.posY)
                + ","
                + (int) Math.floor(e.posZ);
        }
        return null;
    }

    // ---- tickの区切り ----

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (!active) return;
        long now = System.nanoTime();
        if (event.phase == TickEvent.Phase.START) {
            tickStart = now;
            return;
        }
        if (tickStart != 0) {
            long dt = now - tickStart;
            ticks++;
            tickNanos += dt;
            if (dt > tickMax) tickMax = dt;
        }
        if (now >= endAt) {
            synchronized (TickProfiler.class) {
                if (active) finish();
            }
        }
    }

    private static void finish() {
        active = false;
        depth = 0;
        double seconds = (System.nanoTime() - wallStart) / 1e9;
        long n = Math.max(ticks, 1);
        long rtm = 0;
        for (Stat s : OBJECTS.values()) rtm += s.nanos;
        Stat tracker = SECTIONS.get("VehicleTrackerEntry.sendLocationToAllClients");
        if (tracker != null) rtm += tracker.nanos;

        List<String> lines = new ArrayList<>();
        lines.add(
            String.format(
                "[tick_profile] %d ticks in %.1f s (%.1f TPS). Server tick: avg %.2f ms, max %.1f ms. RTM: avg %.2f ms/tick (%.0f%% of tick time)",
                ticks,
                seconds,
                ticks / Math.max(seconds, 1e-9),
                tickNanos / 1e6 / n,
                tickMax / 1e6,
                rtm / 1e6 / n,
                tickNanos == 0 ? 0.0 : 100.0 * rtm / tickNanos));
        lines.add("[tick_profile] By type (ms/tick, objects/tick, slowest single update and where):");
        addTable(lines, OBJECTS, n, true);
        lines.add("[tick_profile] Inside the updates above (ms/tick, calls/tick, slowest single call):");
        addTable(lines, SECTIONS, n, false);
        for (String l : lines) ProjectXenon.LOG.info(l);

        ICommandSender to = requester;
        requester = null;
        if (to != null) {
            try {
                int shown = 0;
                for (String l : lines) {
                    to.addChatMessage(new ChatComponentText(l.replace("[tick_profile] ", "")));
                    if (++shown >= 14) {
                        to.addChatMessage(new ChatComponentText("(the full report is in the server log)"));
                        break;
                    }
                }
            } catch (RuntimeException ignored) {
                // 送り手がもういない（ログアウトなど）
            }
        }
    }

    private static void addTable(List<String> lines, Map<String, Stat> map, long ticks, boolean withWhere) {
        List<Map.Entry<String, Stat>> list = new ArrayList<>(map.entrySet());
        list.sort((a, b) -> Long.compare(b.getValue().nanos, a.getValue().nanos));
        if (list.isEmpty()) lines.add("[tick_profile]   (nothing)");
        int i = 0;
        for (Map.Entry<String, Stat> e : list) {
            if (i++ >= 20) {
                lines.add("[tick_profile]   … " + (list.size() - 20) + " more");
                break;
            }
            Stat s = e.getValue();
            lines.add(
                String.format(
                    "[tick_profile]   %-40s %7.3f ms  %7.1f  max %.2f ms%s",
                    e.getKey(),
                    s.nanos / 1e6 / ticks,
                    (double) s.calls / ticks,
                    s.maxNanos / 1e6,
                    withWhere && s.maxWhere != null ? " (" + s.maxWhere + ")" : ""));
        }
    }
}
