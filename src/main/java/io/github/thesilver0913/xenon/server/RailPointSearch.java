package io.github.thesilver0913.xenon.server;

import java.util.Map;
import java.util.WeakHashMap;

import jp.ngt.rtm.rail.util.RailMap;

/**
 * 後ろの台車のレール上の位置探しを、全点を調べたときと必ず同じ点を返したまま速くする（管理者のフォークの
 * {@code NearestPointSearch} を移した。Nishi0622さん作。隣どうしの点の間隔の上限の求め方は本MODで変えた）。
 * <p>
 * 台車は1mを360点に分けたレールの点から、前の台車との距離が車両の長さに一番近い点を探す。元は前回の位置から
 * 前後 (速さ+0.25)×360 点を全部調べる（80km/hで約970点、点ごとに配列を作ってベジェ曲線を計算する）。
 * 「隣どうしの点は step より離れない」ことから、n点先の点の距離は今の点の距離から n×step 以上は変わらない。
 * 今の最良値より良くなり得ない範囲を飛ばすだけなので、結果は変わらない。
 * <p>
 * フォークは step を、KaizPatchX 1.10.4より新しい曲線の計算（曲線の長さの表）から求めていた。本MODは1.10.4の
 * 計算をそのまま使うので、レールと分割数ごとに、全部の点の隣どうしの間隔を1回だけ実際に測って、その最大を使う。
 * 点は同じレール・同じ分割数なら毎回同じなので、この最大は確かな上限になる。サーバーのスレッドだけが使う。
 */
public final class RailPointSearch {

    /** これより点が少なければ普通に全点を調べる */
    private static final int MIN_COUNT = 48;
    private static final int COARSE_PROBES = 16;
    private static final int FINE_DIVISION = 8;
    /** step の計算誤差の余裕 */
    private static final double STEP_MARGIN = 1.000001D;

    private static final Map<RailMap, double[]> STEPS = new WeakHashMap<>();

    private RailPointSearch() {}

    /**
     * indexMin〜indexMax の点 p のうち、|(fx,fy,fz) と (p.x, py, p.z) の距離の2乗 − targetSq| が最小の点を返す。
     * 同じ値なら小さい index（元の for 文と同じ）。範囲が空なら defaultIndex。
     */
    public static int search(RailMap rm, int split, int indexMin, int indexMax, double fx, double fy, double fz,
        double py, double targetSq, int defaultIndex) {
        if (indexMax < indexMin) return defaultIndex;
        double dy = fy - py;
        double dySq = dy * dy;
        int count = indexMax - indexMin + 1;
        if (count < MIN_COUNT) return scan(rm, split, indexMin, indexMax, fx, fz, dySq, targetSq, defaultIndex);
        double step = step(rm, split);
        if (!(step > 0.0D) || step == Double.POSITIVE_INFINITY)
            return scan(rm, split, indexMin, indexMax, fx, fz, dySq, targetSq, defaultIndex);

        double best = Double.MAX_VALUE;
        int bestIndex = defaultIndex;
        boolean found = false;

        // 1) 粗く調べて、だいたいの最良値を先に得る（良い値が先に分かるほど後で飛ばせる）
        int coarse = Math.max(1, count / COARSE_PROBES);
        for (int i = indexMin; i <= indexMax; i += coarse) {
            double value = Math.abs(lenSq(rm, split, i, fx, fz, dySq) - targetSq);
            if (value < best || (found && value == best && i < bestIndex)) {
                best = value;
                bestIndex = i;
                found = true;
            }
        }
        // 2) その周りを少し細かく
        int fine = Math.max(1, coarse / FINE_DIVISION);
        int from = Math.max(indexMin, bestIndex - coarse);
        int to = Math.min(indexMax, bestIndex + coarse);
        for (int i = from; i <= to; i += fine) {
            double value = Math.abs(lenSq(rm, split, i, fx, fz, dySq) - targetSq);
            if (value < best || (value == best && i < bestIndex)) {
                best = value;
                bestIndex = i;
            }
        }
        // 3) 端から順に。今の最良値より良くなり得ない範囲は飛ばす
        double stepSafe = step * STEP_MARGIN;
        int i = indexMin;
        while (true) {
            double lenSq = lenSq(rm, split, i, fx, fz, dySq);
            double value = Math.abs(lenSq - targetSq);
            if (value < best || (value == best && i < bestIndex)) {
                best = value;
                bestIndex = i;
            }
            int skip = 0;
            double distance = Math.sqrt(lenSq);
            double outer = Math.sqrt(targetSq + best);
            if (distance > outer) {
                skip = toSkip((distance - outer) / stepSafe);
            } else {
                double innerSq = targetSq - best;
                if (innerSq > 0.0D) {
                    double inner = Math.sqrt(innerSq);
                    if (distance < inner) skip = toSkip((inner - distance) / stepSafe);
                }
            }
            if (skip >= indexMax - i) break;
            i += 1 + skip;
        }
        return bestIndex;
    }

    /** 元の for 文と同じ（全点を順に調べる） */
    public static int scan(RailMap rm, int split, int indexMin, int indexMax, double fx, double fz, double dySq,
        double targetSq, int defaultIndex) {
        double best = Double.MAX_VALUE;
        int bestIndex = defaultIndex;
        for (int i = indexMin; i <= indexMax; ++i) {
            double value = Math.abs(lenSq(rm, split, i, fx, fz, dySq) - targetSq);
            if (value < best) {
                best = value;
                bestIndex = i;
            }
        }
        return bestIndex;
    }

    /** 元の {@code EntityBogie.getDistanceSq(pxz[1], py, pxz[0], fp[0], fp[1], fp[2])} と同じ式・同じ足し算の順 */
    private static double lenSq(RailMap rm, int split, int i, double fx, double fz, double dySq) {
        double[] p = rm.getRailPos(split, i);
        double dx = fx - p[1];
        double dz = fz - p[0];
        return dx * dx + dySq + dz * dz;
    }

    /** 確実に飛ばせる点の数（1点分の余裕を引く） */
    private static int toSkip(double steps) {
        if (!(steps >= 2.0D)) return 0;
        return steps >= 1.0E9D ? 1000000000 : (int) steps - 1;
    }

    /** レールと分割数ごとの、隣どうしの点の間隔の最大（初めてのときに全点を測る） */
    static double step(RailMap rm, int split) {
        double[] cached = STEPS.get(rm);
        if (cached != null && (int) cached[0] == split) return cached[1];
        double max = 0.0D;
        double[] prev = rm.getRailPos(split, 0);
        double px = prev[1], pz = prev[0];
        for (int i = 1; i <= split; i++) {
            double[] p = rm.getRailPos(split, i);
            double dx = p[1] - px, dz = p[0] - pz;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (!(d <= max)) max = d; // NaN も拾う（NaN なら飛ばさない）
            px = p[1];
            pz = p[0];
        }
        STEPS.put(rm, new double[] { split, max });
        return max;
    }
}
