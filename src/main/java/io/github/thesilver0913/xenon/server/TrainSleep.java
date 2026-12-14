package io.github.thesilver0913.xenon.server;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.mixins.trainsleep.AccessorEntityTrainBase;
import jp.ngt.rtm.entity.train.EntityTrainBase;
import jp.ngt.rtm.entity.train.util.Formation;
import jp.ngt.rtm.entity.train.util.FormationEntry;

/**
 * H2：止まっていて、誰も動かしていない編成の毎tickの更新を省く（{@code train_sleep}、サーバー）。
 * <p>
 * 止めた編成でも、車両ごとに毎tick、速さの計算、台車の位置合わせ、サーバー側の描画スクリプト、当たり判定、チャンクの確保、
 * ATSが動く。伯方の車両のスクリプトは、運転台の近くのプレイヤーを探すために、ワールドの全Entityを車両ごとに調べるので、
 * 車両が増えるほど（座席も1両に約27個ある）重くなる。
 * <p>
 * 次の状態が {@link #QUIET_TICKS} 続いた編成を「休止」にする：全車両の速さが0、運転している人がいない、
 * 近く（{@code settings.train_sleep_distance}）にプレイヤーがいない、走っている車両が48ブロックの内にいない、ノッチと車両の状態（扉・灯火・チャンクローダーなど
 * DataWatcherの値）と編成の組み方が変わらない。休止中は車両の更新を省くが、{@link #HEARTBEAT_TICKS}に1回は
 * 普通に更新する（スクリプトがゆっくり何かをする場合も、1秒以内には追いつく）。
 * <p>
 * どれかが変われば、その tick から普通に更新する。外から（IFTTT・ATSAssist・WebCTC・GUI）ノッチや状態を変えたとき、
 * 連結したとき、乗ったとき、プレイヤーや走っている列車が近づいたとき、ぶつかって速さが付いたときがこれにあたる。
 * 位置・速さ・状態の値は変えないので、ほかのMODからは今までどおりに見える。セーブデータには何も書かない。
 */
public final class TrainSleep {

    /** この tick 数だけ静かな状態が続いたら休止にする */
    public static final int QUIET_TICKS = 100;
    /** 休止中も、この tick 数に1回は普通に更新する */
    public static final int HEARTBEAT_TICKS = 20;

    private static double distanceSq = 64.0 * 64.0;
    /** 走っている車両からこの距離の内にある編成は休ませない（ぶつかったときの処理を1tickも遅らせないため） */
    private static final double MOVING_NEAR_SQ = 48.0 * 48.0;

    /** 前の tick と今の tick に更新した、走っている車両（ワールドごとではなく全体。距離を測る前にワールドをそろえる） */
    private static List<EntityTrainBase> movingPrev = new ArrayList<>(), movingNow = new ArrayList<>();
    private static long movingTick = Long.MIN_VALUE;

    private static final class State {

        long evalTick = Long.MIN_VALUE;
        int signature;
        int quiet;
        boolean sleeping;
        int sinceFull;
        boolean skip;
    }

    /** 編成ごとの状態。編成がなくなれば消える（判断のための値だけで、保存はしない） */
    private static final Map<Formation, State> STATES = new WeakHashMap<>();

    private TrainSleep() {}

    public static void configure(int distance) {
        distanceSq = (double) distance * distance;
    }

    /** この車両の今の tick の更新を省くか（サーバーのスレッドだけから呼ばれる） */
    public static boolean skipUpdate(EntityTrainBase train) {
        World world = train.worldObj;
        if (world == null || world.isRemote) return false;
        Formation formation = train.getFormation();
        if (formation == null) return false;
        long now = world.getTotalWorldTime();
        if (now != movingTick) {
            List<EntityTrainBase> t = movingPrev;
            movingPrev = movingNow;
            movingNow = t;
            movingNow.clear();
            // 1 tick より前のものは使わない
            if (now != movingTick + 1) movingPrev.clear();
            movingTick = now;
        }
        State st = STATES.get(formation);
        if (st == null) STATES.put(formation, st = new State());
        if (st.evalTick != now) {
            st.evalTick = now;
            evaluate(formation, world, st);
        }
        if (!st.skip && train.getSpeed() != 0.0F) movingNow.add(train);
        return st.skip;
    }

    private static void evaluate(Formation formation, World world, State st) {
        int sig = quietSignature(formation, world);
        if (sig == 0 || sig != st.signature) {
            // 動いている、人がいる、何かが変わった
            st.signature = sig;
            st.quiet = 0;
            st.skip = false;
            if (st.sleeping) {
                st.sleeping = false;
                ProjectXenon.LOG.debug("[train_sleep] Formation {} woke up", formation.id);
            }
            return;
        }
        if (st.quiet < QUIET_TICKS) {
            st.quiet++;
            st.skip = false;
            return;
        }
        if (!st.sleeping) {
            st.sleeping = true;
            st.sinceFull = 0;
            ProjectXenon.LOG.debug("[train_sleep] Formation {} is resting", formation.id);
        }
        if (++st.sinceFull >= HEARTBEAT_TICKS) {
            st.sinceFull = 0;
            st.skip = false;
        } else {
            st.skip = true;
        }
    }

    private static boolean movingNear(EntityTrainBase t, List<EntityTrainBase> moving) {
        for (int i = 0, n = moving.size(); i < n; i++) {
            EntityTrainBase m = moving.get(i);
            if (m.worldObj == t.worldObj && m.getFormation() != t.getFormation()
                && m.getDistanceSqToEntity(t) < MOVING_NEAR_SQ) return true;
        }
        return false;
    }

    /**
     * 編成が静かなら、その状態（ノッチ・車両の状態・組み方）から作った値を返す。静かでなければ0。
     * 静かな状態の値が0になることもあるが、そのときは休止にしないだけで害はない。
     */
    private static int quietSignature(Formation formation, World world) {
        FormationEntry[] entries = formation.entries;
        if (entries == null || entries.length == 0) return 0;
        @SuppressWarnings("unchecked")
        List<EntityPlayer> players = world.playerEntities;
        int h = entries.length;
        for (FormationEntry entry : entries) {
            if (entry == null) return 0;
            EntityTrainBase t = entry.train;
            if (t == null || t.isDead || t.worldObj != world) return 0;
            if (t.getSpeed() != 0.0F) return 0;
            if (t.riddenByEntity != null) return 0;
            for (EntityPlayer p : players) {
                if (t.getDistanceSqToEntity(p) < distanceSq) return 0;
            }
            if (movingNear(t, movingPrev) || movingNear(t, movingNow)) return 0;
            byte[] states = ((AccessorEntityTrainBase) t).xenon$getByteArray();
            h = h * 31 + System.identityHashCode(t);
            h = h * 31 + entry.entryId;
            h = h * 31 + entry.dir;
            h = h * 31 + t.getNotch();
            h = h * 31 + (states == null ? 0 : Arrays.hashCode(states));
        }
        return h;
    }
}
