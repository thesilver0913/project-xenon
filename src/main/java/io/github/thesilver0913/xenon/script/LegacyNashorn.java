package io.github.thesilver0913.xenon.script;

import io.github.thesilver0913.xenon.ProjectXenon;

/**
 * 古いJava 8のNashornかどうか。公式ランチャーに付いてくるJava 1.8.0_51 では、
 * 複数スレッドで同時にスクリプトを動かすと固まることがある（管理者のフォークで確かめられた）。
 * どの版で直ったかは分からないので、1.8.0 の100未満の版を古いものとして扱い、パックの読み込み中はスクリプトを1本ずつ動かす。
 * -Dxenon.legacyNashorn=true/false で決め打ちできる。
 */
public final class LegacyNashorn {

    public static final Object LOCK = new Object();
    public static final boolean ACTIVE = detect();

    /** パックの読み込み中か（ModelPackLoadThread.loadModelFromConfig の間） */
    private static volatile boolean packLoading;

    private LegacyNashorn() {}

    /** スクリプトを1本ずつ動かすか。古いNashornで、パックの読み込み中だけ（ゲーム中は描画のスレッドだけが動かすので要らない） */
    public static boolean serialize() {
        return ACTIVE && packLoading;
    }

    public static void setPackLoading(boolean loading) {
        packLoading = loading;
    }

    private static boolean detect() {
        String forced = System.getProperty("xenon.legacyNashorn");
        if (forced != null) return Boolean.parseBoolean(forced);
        String v = System.getProperty("java.version", "");
        boolean legacy = false;
        if (v.startsWith("1.8.0_")) {
            String u = v.substring("1.8.0_".length());
            int end = 0;
            while (end < u.length() && Character.isDigit(u.charAt(end))) end++;
            try {
                legacy = end > 0 && Integer.parseInt(u.substring(0, end)) < 100;
            } catch (NumberFormatException e) {
                legacy = false;
            }
        }
        if (legacy) ProjectXenon.LOG.info("[script] Java {}: running RTM scripts one at a time (old Nashorn)", v);
        return legacy;
    }
}
