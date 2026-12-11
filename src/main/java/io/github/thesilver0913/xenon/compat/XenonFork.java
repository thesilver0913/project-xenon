package io.github.thesilver0913.xenon.compat;

import net.minecraft.launchwrapper.Launch;

/**
 * 伯方サーバーの管理者が作ったKaizPatchXの軽量化フォーク（rtm-multithreaded）が入っているかを見分ける。
 * フォークは本MODの一部の機能と同じことを本体の中で行うので、入っているときは本MODの側の機能を止める
 * （docs/spec.md「管理者のフォークとの連携」）。フォークにしかないクラスがあるかで判断する。
 */
public final class XenonFork {

    private static final String[] MARKERS = { "jp/kaiz/kaizpatch/client/TileEntityListFix.class",
        "jp/ngt/ngtlib/io/ZipListingCache.class" };

    private static Boolean present;

    private XenonFork() {}

    public static synchronized boolean isPresent() {
        if (present == null) {
            boolean found = false;
            for (String marker : MARKERS) {
                if (Launch.classLoader.getResource(marker) != null) {
                    found = true;
                    break;
                }
            }
            present = found;
        }
        return present;
    }
}
