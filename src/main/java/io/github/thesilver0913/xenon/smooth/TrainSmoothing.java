package io.github.thesilver0913.xenon.smooth;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import jp.ngt.rtm.entity.train.EntityTrainBase;
import jp.ngt.rtm.entity.train.util.Formation;
import jp.ngt.rtm.entity.train.util.FormationEntry;

/**
 * 高速で走る編成の、連結面のめり込みと離れを抑える（クライアントだけ）。
 * <p>
 * 元は車両ごとに、位置が届いたらすぐ3tickかけて寄せる。1両のパケットだけ遅れて届くか、サーバーが車両ごとに違うtickに
 * 送っていると、車両どうしが違う時刻の位置へ寄るので、1tickに進む長さ（時速130kmで約1.8ブロック）の何倍かずれる。
 * <p>
 * もう1つの原因は、車両のデータ（NBT）の送り直し。だれかの視界に入るたびに送られ、受け取った車両は、走っていてもデータの
 * 位置へ瞬間移動する。隣の車両は動かないので、1両だけ数ブロックずれる。{@link #keepPosition} で位置を保つ。
 * <p>
 * ここでは、編成の全車両の位置が届くまで（長くて2tick）待ってから、同じtickに寄せ始める。届いた位置の時刻が車両ごとに
 * 違うぶんは、連結の間隔から出して、進んでいる車両の寄せ先を通ってきた道の上で戻す。寄せ方そのものは元のまま。
 */
public final class TrainSmoothing {

    public static final TrainSmoothing INSTANCE = new TrainSmoothing();

    private static final int MAX_WAIT = 2;

    private static long clientTick;

    private TrainSmoothing() {}

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) clientTick++;
    }

    /** 位置が届いた。寄せ始めるのは {@link #update} */
    public static void receive(EntityTrainBase train, double x, double y, double z, float yaw, float pitch) {
        motion(train).receive(x, y, z, yaw, pitch, clientTick);
    }

    /**
     * すでに位置のパケットで動いている列車なら、read が位置と向きを書き換えても元に戻す。通信のスレッドから呼ばれるので、
     * 動かしている途中とぶつからないよう、ゲームのスレッドで読む。
     */
    public static void keepPosition(Entity entity, Runnable read) {
        if (!(entity instanceof EntityTrainBase) || !entity.worldObj.isRemote
            || motion((EntityTrainBase) entity).count == 0) {
            read.run();
            return;
        }
        // func_152344_a = ゲームのスレッドで実行する（今がそのスレッドなら、その場で）
        Minecraft.getMinecraft()
            .func_152344_a(() -> readKeepingPosition((EntityTrainBase) entity, read));
    }

    private static void readKeepingPosition(EntityTrainBase train, Runnable read) {
        double x = train.posX, y = train.posY, z = train.posZ;
        double prevX = train.prevPosX, prevY = train.prevPosY, prevZ = train.prevPosZ;
        double lastX = train.lastTickPosX, lastY = train.lastTickPosY, lastZ = train.lastTickPosZ;
        float yaw = train.rotationYaw, pitch = train.rotationPitch, roll = train.rotationRoll;
        float prevYaw = train.prevRotationYaw, prevPitch = train.prevRotationPitch, prevRoll = train.prevRotationRoll;
        read.run();
        train.setPosition(x, y, z);
        train.prevPosX = prevX;
        train.prevPosY = prevY;
        train.prevPosZ = prevZ;
        train.lastTickPosX = lastX;
        train.lastTickPosY = lastY;
        train.lastTickPosZ = lastZ;
        train.rotationYaw = yaw;
        train.rotationPitch = pitch;
        train.rotationRoll = roll;
        train.prevRotationYaw = prevYaw;
        train.prevRotationPitch = prevPitch;
        train.prevRotationRoll = prevRoll;
    }

    /** 車両が動く直前に呼ぶ。編成の位置がそろっていれば、全車両をまとめて寄せ始める */
    public static void update(EntityTrainBase train) {
        if (motion(train).checked == clientTick) return;
        Formation formation = train.getFormation();
        FormationEntry[] entries = formation == null ? null : formation.entries;
        int size = entries == null ? 0 : entries.length;
        EntityTrainBase[] cars = new EntityTrainBase[Math.max(size, 1)];
        boolean self = false;
        for (int i = 0; i < size; i++) {
            EntityTrainBase car = entries[i] == null ? null : entries[i].train;
            if (car == null || car.isDead || car.worldObj != train.worldObj) continue;
            motion(car).checked = clientTick;
            if (car == train) self = true;
            if (motion(car).count > 0) cars[i] = car;
        }
        if (!self) {
            // 編成のデータがまだ届いていない車両は、1両だけで動かす
            motion(train).checked = clientTick;
            cars = new EntityTrainBase[] { motion(train).count > 0 ? train : null };
        }
        if (ready(cars)) start(cars);
    }

    private static boolean ready(EntityTrainBase[] cars) {
        boolean any = false;
        boolean all = true;
        for (EntityTrainBase car : cars) {
            if (car == null) continue;
            TrainMotion motion = motion(car);
            if (!motion.waiting) {
                all = false;
            } else {
                any = true;
                if (clientTick - motion.since >= MAX_WAIT) return true;
            }
        }
        return any && all;
    }

    private static void start(EntityTrainBase[] cars) {
        int[] ahead = new int[cars.length];
        int from = 0;
        while (from < cars.length) {
            if (cars[from] == null) {
                from++;
                continue;
            }
            // 続けて見えている車両の中で、いちばん古い位置に合わせる
            int to = from + 1;
            int oldest = 0;
            for (; to < cars.length && cars[to] != null; to++) {
                ahead[to] = ahead[to - 1] + TrainMotion.ticksAhead(
                    motion(cars[to - 1]),
                    motion(cars[to]),
                    cars[to - 1].getDefaultDistanceToConnectedTrain(cars[to]));
                oldest = Math.min(oldest, ahead[to]);
            }
            for (int i = from; i < to; i++) {
                TrainMotion motion = motion(cars[i]);
                motion.waiting = false;
                motion.back((ahead[i] - oldest) * motion.speed);
                ((SmoothTrain) cars[i]).xenon$moveTo(motion.toX, motion.toY, motion.toZ, motion.toYaw, motion.toPitch);
            }
            from = to;
        }
    }

    private static TrainMotion motion(EntityTrainBase train) {
        return ((SmoothTrain) train).xenon$motion();
    }
}
