package io.github.thesilver0913.xenon.server;

/**
 * サーバー側の機能のうち、動かしたまま入り切りして比べられるもの。
 * 起動時は設定の値で、負荷試験用MOD（rtmloadtest）のコマンドから切り替えられる。
 * 管理者のフォーク（rtm-multithreaded）で同じ役目をしていた切り替えに当たる。
 * 値はサーバーのスレッドだけが読むが、コマンドは別のスレッドから来ることもあるので volatile にする。
 */
public final class ServerSwitches {

    /** 列車のNBTは、追跡を始めた人にだけ送る */
    public static volatile boolean nbtToWatcherOnly = true;
    /** DataMapに同じ値を書いたときは送り直さない */
    public static volatile boolean dataMapSkipSame = true;
    /** 信号機は前のtickと違うときだけ知らせる */
    public static volatile boolean signalOnlyOnChange = true;
    /** 同じ編成の車両・台車は同じtickに位置を送る */
    public static volatile boolean alignFormationSend = true;
    /** 追跡中かどうかを、まず目印のビットで確かめる */
    public static volatile boolean trackingMaskFilter = true;
    /** サーバーが遅れているときは、車両の位置を送る間隔を詰める */
    public static volatile boolean adaptiveSend = true;

    private ServerSwitches() {}
}
