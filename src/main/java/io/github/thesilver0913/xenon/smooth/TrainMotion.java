package io.github.thesilver0913.xenon.smooth;

import net.minecraft.util.MathHelper;

/** クライアントの1両ぶんの、サーバーから届いた位置。新しい順に数点だけ覚える。 */
public final class TrainMotion {

    private static final int KEEP = 6;
    /** これより遅いときは、間隔のずれがもともと小さいので合わせない（時速約29km） */
    private static final double MIN_SPEED = 0.4D;
    private static final int MAX_TICKS = 9;

    /** 届いた位置。[0]がいちばん新しい */
    final double[] x = new double[KEEP];
    final double[] y = new double[KEEP];
    final double[] z = new double[KEEP];
    private final float[] yaw = new float[KEEP];
    private final float[] pitch = new float[KEEP];
    int count;
    /** 最後に届いた速さ（1tickに進む長さ） */
    double speed;
    /** まだ寄せ始めていない位置がある */
    boolean waiting;
    /** その位置が届いたクライアントのtick */
    long since;
    /** 最後に編成で調べたクライアントのtick */
    long checked = Long.MIN_VALUE;

    /** {@link #back} の結果 */
    double toX, toY, toZ;
    float toYaw, toPitch;

    void receive(double px, double py, double pz, float pyaw, float ppitch, long tick) {
        for (int i = Math.min(this.count, KEEP - 1); i > 0; i--) {
            this.x[i] = this.x[i - 1];
            this.y[i] = this.y[i - 1];
            this.z[i] = this.z[i - 1];
            this.yaw[i] = this.yaw[i - 1];
            this.pitch[i] = this.pitch[i - 1];
        }
        this.x[0] = px;
        this.y[0] = py;
        this.z[0] = pz;
        this.yaw[0] = pyaw;
        this.pitch[0] = ppitch;
        if (this.count < KEEP) this.count++;
        if (!this.waiting) {
            this.waiting = true;
            this.since = tick;
        }
    }

    public void receiveSpeed(float pspeed) {
        this.speed = Math.abs(pspeed);
    }

    /** いちばん新しい位置から、通ってきた道を length だけ戻った所を出す。道が足りなければ、覚えている端まで */
    void back(double length) {
        int i = 0;
        double t = 0.0D;
        while (length > 0.0D && i + 1 < this.count) {
            double dx = this.x[i + 1] - this.x[i];
            double dy = this.y[i + 1] - this.y[i];
            double dz = this.z[i + 1] - this.z[i];
            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d > length) {
                t = length / d;
                break;
            }
            length -= d;
            i++;
        }
        int j = Math.min(i + 1, this.count - 1);
        this.toX = this.x[i] + (this.x[j] - this.x[i]) * t;
        this.toY = this.y[i] + (this.y[j] - this.y[i]) * t;
        this.toZ = this.z[i] + (this.z[j] - this.z[i]) * t;
        this.toYaw = this.yaw[i] + MathHelper.wrapAngleTo180_float(this.yaw[j] - this.yaw[i]) * (float) t;
        this.toPitch = this.pitch[i] + MathHelper.wrapAngleTo180_float(this.pitch[j] - this.pitch[i]) * (float) t;
    }

    /**
     * 隣の車両の位置が、この車両の位置より何tick先のものかを、連結の間隔から出す。間隔は標準の長さで一定なので、
     * そこからのずれは、速さ×tick数になる。
     */
    static int ticksAhead(TrainMotion car, TrainMotion next, double coupled) {
        double v = Math.min(car.speed, next.speed);
        if (v < MIN_SPEED) return 0;
        double dx = next.x[0] - car.x[0];
        double dy = next.y[0] - car.y[0];
        double dz = next.z[0] - car.z[0];
        // 隣が進む向きの前にいるか
        TrainMotion moved = car.count > 1 ? car : next;
        if (moved.count < 2) return 0;
        double front = dx * (moved.x[0] - moved.x[1]) + dz * (moved.z[0] - moved.z[1]);
        if (front == 0.0D) return 0;
        long ticks = Math.round((Math.sqrt(dx * dx + dy * dy + dz * dz) - coupled) / v);
        // 離れすぎているのは、届いた時刻の違いではない
        if (Math.abs(ticks) > MAX_TICKS) return 0;
        return (int) (front > 0.0D ? ticks : -ticks);
    }
}
