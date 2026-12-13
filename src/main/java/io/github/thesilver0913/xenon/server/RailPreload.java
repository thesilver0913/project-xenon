package io.github.thesilver0913.xenon.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.IChunkLoader;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.ForgeChunkManager.Ticket;
import net.minecraftforge.event.world.WorldEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.mixins.railpreload.AccessorChunkProviderServer;
import io.github.thesilver0913.xenon.mixins.railpreload.AccessorEntityBogie;
import jp.ngt.rtm.entity.train.EntityBogie;
import jp.ngt.rtm.entity.train.EntityTrainBase;
import jp.ngt.rtm.entity.train.util.Formation;
import jp.ngt.rtm.rail.TileEntityLargeRailBase;
import jp.ngt.rtm.rail.TileEntityLargeRailCore;
import jp.ngt.rtm.rail.TileEntityLargeRailSwitchCore;
import jp.ngt.rtm.rail.util.RailMap;

/**
 * レールに沿ったチャンクの先読み（{@code rail_preload}、サーバー）。
 * <p>
 * チャンクローダーを入れて走っている編成の先頭の台車から、今のレールと、その先につながるレールをたどり、
 * 数秒先までの「レールが通るチャンク」と「レールの中心（形を持つTileEntity）のチャンク」を集める。
 * 横の列は集めない（確保されたチャンクにいるEntityは、周りのチャンクがなくても更新される）。
 * <p>
 * 集めたチャンクがまだ読み込まれていなければ、Forgeの非同期の読み込み（ディスクからの読み出しを別のスレッドで行う）を頼み、
 * 読み込まれたチャンクだけを本MODのチケットで確保する。まだ作られていないチャンク（地形の生成が要る）は、読み込みも確保もしない。
 * 列車が通り過ぎたチャンクは確保を外し、あとは自動保存のときの片付けに任せる。チケットは保存しない（サーバーを止めるときに外し、
 * 次に開いたときに残っていても捨てる）。サーバーのスレッドだけが使う。
 */
public final class RailPreload implements ForgeChunkManager.LoadingCallback {

    public static final RailPreload INSTANCE = new RailPreload();

    /** 何tickごとに集め直すか */
    private static final int INTERVAL = 10;
    /** 何秒先まで読むか */
    private static final double LOOKAHEAD_SECONDS = 10.0D;
    private static final double MIN_LOOKAHEAD = 48.0D;
    private static final double MAX_LOOKAHEAD = 640.0D;
    /** レールの上の点を調べる間隔（ブロック） */
    private static final double STEP = 4.0D;
    /** 1回にたどるレールの数の上限 */
    private static final int MAX_RAILS = 96;
    /** 1編成あたりのチャンクの上限 */
    private static final int MAX_CHUNKS_PER_FORMATION = 96;
    /** 1回に頼む非同期の読み込みの上限 */
    private static final int MAX_REQUESTS = 24;

    private final Map<World, State> states = new IdentityHashMap<>();
    private int tick;
    private boolean ticketWarned;

    private RailPreload() {}

    private static final class State {

        final WorldServer world;
        /** 確保しているチャンク → そのチケット */
        final Map<Long, Ticket> forced = new HashMap<>();
        final List<Ticket> tickets = new ArrayList<>();
        /** 非同期の読み込みを頼んで、まだ届いていないチャンク */
        final Set<Long> pending = new HashSet<>();

        State(WorldServer world) {
            this.world = world;
        }
    }

    @Override
    public void ticketsLoaded(List<Ticket> tickets, World world) {
        // 前の起動のチケットが保存されて残っていたら捨てる（先読みは起動ごとにやり直す）
        for (Ticket t : tickets) ForgeChunkManager.releaseTicket(t);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (++this.tick % INTERVAL != 0) return;
        net.minecraft.server.MinecraftServer server = net.minecraft.server.MinecraftServer.getServer();
        if (server == null || server.worldServers == null) return;
        for (WorldServer w : server.worldServers) {
            if (w != null) this.update(w);
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload e) {
        State st = this.states.remove(e.world);
        if (st != null) releaseAll(st);
    }

    /** サーバーを止めるとき。チケットを外して、保存されないようにする */
    public void releaseAll() {
        for (State st : this.states.values()) releaseAll(st);
        this.states.clear();
    }

    private static void releaseAll(State st) {
        for (Ticket t : st.tickets) ForgeChunkManager.releaseTicket(t);
        st.tickets.clear();
        st.forced.clear();
        st.pending.clear();
    }

    private void update(WorldServer w) {
        Set<Long> wanted = new HashSet<>();
        int[] requests = { 0 };
        State st = this.states.get(w);
        for (Object o : w.loadedEntityList) {
            if (!(o instanceof EntityTrainBase)) continue;
            EntityTrainBase train = (EntityTrainBase) o;
            if (train.isDead || Math.abs(train.getSpeed()) < 1.0E-3F || !train.isChunkLoaderEnable()) continue;
            Formation formation = train.getFormation();
            if (formation != null && formation.size() > 1 && !formation.isFrontCar(train)) continue;
            if (st == null) {
                st = new State(w);
                this.states.put(w, st);
            }
            collect(st, train, wanted, requests);
        }
        if (st == null) return;
        // 要らなくなったチャンクの確保を外す
        for (Iterator<Map.Entry<Long, Ticket>> it = st.forced.entrySet()
            .iterator(); it.hasNext();) {
            Map.Entry<Long, Ticket> en = it.next();
            if (wanted.contains(en.getKey())) continue;
            ForgeChunkManager.unforceChunk(en.getValue(), pair(en.getKey()));
            it.remove();
        }
        // 読み込まれているものを確保する
        for (Long key : wanted) {
            if (st.forced.containsKey(key)) continue;
            ChunkCoordIntPair p = pair(key);
            if (!w.theChunkProviderServer.chunkExists(p.chunkXPos, p.chunkZPos)) continue;
            Ticket t = this.ticketFor(st);
            if (t == null) break;
            ForgeChunkManager.forceChunk(t, p);
            st.forced.put(key, t);
        }
    }

    private Ticket ticketFor(State st) {
        for (Ticket t : st.tickets) {
            if (t.getChunkList()
                .size() < t.getMaxChunkListDepth()) return t;
        }
        Ticket t = ForgeChunkManager.requestTicket(ProjectXenon.instance, st.world, ForgeChunkManager.Type.NORMAL);
        if (t == null) {
            if (!this.ticketWarned) {
                this.ticketWarned = true;
                ProjectXenon.LOG.warn(
                    "[rail_preload] no more chunk loading tickets for projectxenon; preloading fewer chunks. "
                        + "Raise the limit in config/forgeChunkLoading.cfg if needed.");
            }
            return null;
        }
        st.tickets.add(t);
        return t;
    }

    /** 1編成ぶん。先頭の台車から先のレールをたどって、チャンクを wanted に足す */
    private static void collect(State st, EntityTrainBase train, Set<Long> wanted, int[] requests) {
        EntityBogie bogie = train.getBogie(train.getTrainDirection());
        if (bogie == null) return;
        AccessorEntityBogie acc = (AccessorEntityBogie) bogie;
        RailMap rm = acc.xenon$getCurrentRailMap();
        int split = acc.xenon$getSplit();
        int index = acc.xenon$getPrevPosIndex();
        if (rm == null || split <= 0 || index < 0 || index > split) return;
        double budget = Math.abs(train.getSpeed()) * 20.0D * LOOKAHEAD_SECONDS;
        budget = Math.max(MIN_LOOKAHEAD, Math.min(MAX_LOOKAHEAD, budget));

        // 今のレールの上で、どちらへ進んでいるか（台車の進む向きと、レールの点の並びの向きを比べる）
        double yaw = Math.toRadians(bogie.movingYaw);
        double mx = Math.sin(yaw), mz = Math.cos(yaw);
        int ahead = Math.max(1, (int) (split / Math.max(1.0D, rm.getLength())));
        int j = Math.min(split, index + ahead), i0 = Math.max(0, j - ahead);
        double[] a = rm.getRailPos(split, i0), b = rm.getRailPos(split, j);
        boolean towardEnd = (b[1] - a[1]) * mx + (b[0] - a[0]) * mz >= 0.0D;

        Walk walk = new Walk(st, wanted, requests);
        TileEntityLargeRailCore here = acc.xenon$getCurrentRailObj();
        if (here != null) walk.visitedCores.add(key3(here.xCoord, here.yCoord, here.zCoord));
        double length = rm.getLength();
        double rest = length * (towardEnd ? (split - index) : index) / split;
        int steps = Math.max(1, (int) Math.ceil(rest / STEP));
        for (int s = 0; s <= steps; s++) {
            int k = towardEnd ? index + (split - index) * s / steps : index - index * s / steps;
            double[] p = rm.getRailPos(split, k);
            walk.add(p[1], p[0]);
        }
        walk.queueEnd(rm, split, towardEnd, budget - rest);
        walk.run();
    }

    /** レールをたどる1回ぶん */
    private static final class Walk {

        final State st;
        final Set<Long> wanted;
        final int[] requests;
        final Set<Long> visitedCores = new HashSet<>();
        final List<double[]> queue = new ArrayList<>(); // {x, y, z, tx, tz, budget}
        int chunks;

        Walk(State st, Set<Long> wanted, int[] requests) {
            this.st = st;
            this.wanted = wanted;
            this.requests = requests;
        }

        void add(double x, double z) {
            if (this.chunks >= MAX_CHUNKS_PER_FORMATION) return;
            if (this.wanted.add(key(MathHelper.floor_double(x) >> 4, MathHelper.floor_double(z) >> 4))) ++this.chunks;
        }

        /** レールの端（towardEnd なら終わりの側）から先を、残り budget だけ調べる予約 */
        void queueEnd(RailMap rm, int split, boolean towardEnd, double budget) {
            if (budget <= 0.0D) return;
            int back = Math.max(1, (int) (split / Math.max(1.0D, rm.getLength())));
            int e = towardEnd ? split : 0;
            int f = towardEnd ? Math.max(0, split - back) : Math.min(split, back);
            double[] pe = rm.getRailPos(split, e), pf = rm.getRailPos(split, f);
            double tx = pe[1] - pf[1], tz = pe[0] - pf[0];
            double len = Math.sqrt(tx * tx + tz * tz);
            if (len < 1.0E-6D) return;
            this.queue.add(new double[] { pe[1], rm.getRailHeight(split, e), pe[0], tx / len, tz / len, budget });
        }

        void run() {
            World w = this.st.world;
            int rails = 0;
            while (!this.queue.isEmpty() && rails < MAX_RAILS && this.chunks < MAX_CHUNKS_PER_FORMATION) {
                double[] q = this.queue.remove(0);
                double px = q[0] + q[3] * 0.75D, py = q[1], pz = q[2] + q[4] * 0.75D;
                int bx = MathHelper.floor_double(px), bz = MathHelper.floor_double(pz);
                if (!this.ensureLoaded(bx >> 4, bz >> 4)) continue;
                TileEntityLargeRailBase base = null;
                int by = MathHelper.floor_double(py);
                for (int dy = 0; dy >= -2 && base == null; dy--) {
                    TileEntity te = w.getTileEntity(bx, by + dy, bz);
                    if (te instanceof TileEntityLargeRailBase) base = (TileEntityLargeRailBase) te;
                }
                if (base == null) continue; // 線路の終わり
                TileEntityLargeRailCore core;
                if (base instanceof TileEntityLargeRailCore) {
                    core = (TileEntityLargeRailCore) base;
                } else {
                    int[] sp = base.getStartPoint();
                    if (sp == null) continue;
                    this.add(sp[0] + 0.5D, sp[2] + 0.5D);
                    if (!this.ensureLoaded(sp[0] >> 4, sp[2] >> 4)) continue;
                    TileEntity te = w.getTileEntity(sp[0], sp[1], sp[2]);
                    if (!(te instanceof TileEntityLargeRailCore)) continue;
                    core = (TileEntityLargeRailCore) te;
                }
                if (!this.visitedCores.add(key3(core.xCoord, core.yCoord, core.zCoord))) continue;
                ++rails;
                this.add(core.xCoord + 0.5D, core.zCoord + 0.5D);
                RailMap[] maps;
                try {
                    maps = core instanceof TileEntityLargeRailSwitchCore
                        ? ((TileEntityLargeRailSwitchCore) core).getAllRailMaps()
                        : new RailMap[] { core.getRailMap(null) };
                } catch (RuntimeException ex) {
                    continue;
                }
                if (maps == null) continue;
                for (RailMap m : maps) {
                    if (m != null) this.follow(m, px, pz, q[5]);
                }
            }
        }

        /** probe の近くの端から、レールの反対の端までの点を足す */
        void follow(RailMap m, double px, double pz, double budget) {
            double length = m.getLength();
            int n = Math.max(1, (int) Math.ceil(length / STEP));
            double[] s = m.getRailPos(n, 0), e = m.getRailPos(n, n);
            double ds = sq(s[1] - px) + sq(s[0] - pz), de = sq(e[1] - px) + sq(e[0] - pz);
            if (Math.min(ds, de) > 9.0D) return; // ここではつながっていない
            boolean fromStart = ds <= de;
            double used = Math.min(length, budget);
            int last = (int) Math.ceil(n * used / Math.max(1.0E-6D, length));
            for (int i = 0; i <= last; i++) {
                double[] p = m.getRailPos(n, fromStart ? i : n - i);
                this.add(p[1], p[0]);
            }
            if (budget > length) {
                // getRailPos の分割は台車と同じでなくてよい（端の点と向きを知りたいだけ）
                this.queueEnd(m, n, fromStart, budget - length);
            }
        }

        /** 読み込まれていれば true。なければ、ディスクにあるときだけ非同期の読み込みを頼む */
        boolean ensureLoaded(int cx, int cz) {
            WorldServer w = this.st.world;
            if (w.theChunkProviderServer.chunkExists(cx, cz)) return true;
            long key = key(cx, cz);
            this.wanted.add(key);
            if (this.st.pending.contains(key) || this.requests[0] >= MAX_REQUESTS) return false;
            IChunkLoader loader = ((AccessorChunkProviderServer) w.theChunkProviderServer)
                .xenon$getCurrentChunkLoader();
            if (!(loader instanceof AnvilChunkLoader) || !((AnvilChunkLoader) loader).chunkExists(w, cx, cz)) {
                return false;
            }
            ++this.requests[0];
            this.st.pending.add(key);
            final Set<Long> pending = this.st.pending;
            w.theChunkProviderServer.loadChunk(cx, cz, () -> pending.remove(key));
            return false;
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    private static long key(int cx, int cz) {
        return ChunkCoordIntPair.chunkXZ2Int(cx, cz);
    }

    private static long key3(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) << 38 | ((long) y & 0xFFFL) << 26 | ((long) z & 0x3FFFFFFL);
    }

    private static ChunkCoordIntPair pair(long key) {
        return new ChunkCoordIntPair((int) (key & 0xFFFFFFFFL), (int) (key >>> 32));
    }
}
