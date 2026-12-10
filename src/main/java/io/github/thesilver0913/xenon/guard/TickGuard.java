package io.github.thesilver0913.xenon.guard;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;

import io.github.thesilver0913.xenon.ProjectXenon;

/**
 * C1：RTMのエンティティ（車両・台車・設置物など）やTileEntity（レール・信号・架線など）の毎tickの更新で例外が出ても、
 * サーバー（シングルプレイではゲーム）を落とさない。
 * <p>
 * 元は例外がそのまま上がり、クラッシュレポート「Ticking entity」「Ticking block entity」でサーバーが止まる。
 * ここでは例外を受け止め、失敗した物の更新を10秒止める。3回失敗したら、再起動まで止めたままにする。
 * 物そのものは消さず、セーブデータもそのまま残る（Forgeの removeErroringEntities のように消すことはしない）。
 * 止めた物は動かないだけで、壊す・設定し直すなどはできる。
 * <p>
 * ログは種類（クラス）ごとに最初の1回だけ詳しく、そのあとは1行ずつ、種類ごとに最大10行まで。
 * サーバーでは、種類ごとに1回、オンラインのOPにチャットで知らせる。
 */
public final class TickGuard {

    private static final long SUSPEND_NANOS = TimeUnit.SECONDS.toNanos(10);
    private static final int MAX_FAILURES = 3;
    private static final int MAX_LOG_LINES = 10;

    private static final class State {

        int failures;
        /** 更新する側と別のスレッド（シングルプレイのサーバーとクライアント）から読まれるので volatile */
        volatile long suspendedUntil;
        volatile boolean disabled;
    }

    /** サーバーのスレッドとクライアントのスレッドの両方から使うので同期する */
    /** 一度でも失敗が記録されたか（表に入れたあとで立てるので、これが立っていれば表を引くと必ず見つかる） */
    private static volatile boolean anyFailure;
    private static final Map<Object, State> STATES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<String, Integer> LOG_LINES = Collections.synchronizedMap(new HashMap<>());
    private static final Set<String> REPORTED = Collections.synchronizedSet(new HashSet<>());

    private TickGuard() {}

    public static boolean isSuspended(Object key) {
        // 止めた物が1つもない間（ほとんどの時間）は、ロックのある表を引かずに済ませる（物の数だけ毎回呼ばれる）
        if (!anyFailure) return false;
        State s = STATES.get(key);
        if (s == null) return false;
        return s.disabled || System.nanoTime() < s.suspendedUntil;
    }

    public static void onError(Object key, Throwable e) {
        State s;
        synchronized (STATES) {
            s = STATES.computeIfAbsent(key, k -> new State());
        }
        anyFailure = true;
        s.failures++;
        if (s.failures >= MAX_FAILURES) {
            s.disabled = true;
        } else {
            s.suspendedUntil = System.nanoTime() + SUSPEND_NANOS;
        }
        World world = worldOf(key);
        String side = world != null && world.isRemote ? "client" : "server";
        String type = key.getClass()
            .getSimpleName();
        String where = where(key);
        if (REPORTED.add(side + ":" + type)) {
            ProjectXenon.LOG.error(
                "[tick_guard] Update of {} at {} failed on the {}; it is paused for 10 s and stopped after {} failures "
                    + "(the object itself is kept). Cause: {}",
                type,
                where,
                side,
                MAX_FAILURES,
                LoadGuard.rootMessage(e),
                e);
            if (world != null && !world.isRemote) notifyOps(type, where);
            return;
        }
        int lines = LOG_LINES.merge(side + ":" + type, 1, Integer::sum);
        if (lines <= MAX_LOG_LINES) {
            ProjectXenon.LOG.warn(
                "[tick_guard] Update of {} at {} failed on the {} ({}{}). Cause: {}{}",
                type,
                where,
                side,
                s.failures,
                s.disabled ? ", stopped until restart" : "",
                LoadGuard.rootMessage(e),
                lines == MAX_LOG_LINES ? " (further failures of this type are not logged)" : "");
        }
    }

    private static World worldOf(Object key) {
        if (key instanceof TileEntity) return ((TileEntity) key).getWorldObj();
        if (key instanceof Entity) return ((Entity) key).worldObj;
        return null;
    }

    private static String where(Object key) {
        if (key instanceof TileEntity) {
            TileEntity te = (TileEntity) key;
            World w = te.getWorldObj();
            return "dim " + (w == null ? "?" : String.valueOf(w.provider.dimensionId))
                + " "
                + te.xCoord
                + ","
                + te.yCoord
                + ","
                + te.zCoord;
        }
        if (key instanceof Entity) {
            Entity e = (Entity) key;
            return "dim " + e.dimension
                + " "
                + (int) Math.floor(e.posX)
                + ","
                + (int) Math.floor(e.posY)
                + ","
                + (int) Math.floor(e.posZ);
        }
        return "?";
    }

    /** オンラインのOP（権限レベル2以上）に1行で知らせる。サーバーへの書き込みだけで、本MODがクライアントになくても読める英語 */
    private static void notifyOps(String type, String where) {
        try {
            MinecraftServer server = MinecraftServer.getServer();
            if (server == null || server.getConfigurationManager() == null) return;
            ChatComponentText msg = new ChatComponentText(
                "[Project Xenon] An RTM " + type
                    + " at "
                    + where
                    + " threw an error while updating. It was paused instead of crashing the server; see the server log.");
            @SuppressWarnings("unchecked")
            List<EntityPlayerMP> players = server.getConfigurationManager().playerEntityList;
            for (EntityPlayerMP p : players) {
                if (p.canCommandSenderUseCommand(2, "xenon")) p.addChatMessage(msg);
            }
        } catch (RuntimeException ignored) {
            // 知らせられなくてもログには残っている
        }
    }
}
