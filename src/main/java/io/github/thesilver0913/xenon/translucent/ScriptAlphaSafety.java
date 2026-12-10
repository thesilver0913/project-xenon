package io.github.thesilver0913.xenon.translucent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * B4：描画スクリプトが、半透明の段で画素の透明度やテクスチャ座標を変えうるかを、本文の名前から判断する（A9bと同じ考え方）。
 * <p>
 * 面の振り分けは「テクスチャの透明度255の画素は、半透明の段のアルファテスト（GL_LESS 1.0）で捨てられる」ことに頼っている。
 * スクリプトが色の透明度を1未満にする、アルファテストを切る・変える、テクスチャの行列やテクスチャの合成のしかたを変える、
 * などをすると、この前提が崩れる。そういう名前が本文にあれば、そのモデルは対象から外す（安全側）。
 * 色を不透明の白（glColor4f(1, 1, 1, 1)）にする呼び出しだけは前提を崩さないので許す。
 * <p>
 * 付いているテクスチャは TextureManager.bindTexture を見て覚えるので、それを通さずにテクスチャを付ける名前
 * （glBindTexture など）も外す。TextureUtil は late mixin では差し替えられない（先に読み込まれている）ため。
 */
public final class ScriptAlphaSafety {

    private static final Pattern WHITE_OPAQUE = Pattern.compile(
        "glColor4[fd]\\s*\\(\\s*1(?:\\.0*)?[fFdD]?\\s*,\\s*1(?:\\.0*)?[fFdD]?\\s*,\\s*1(?:\\.0*)?[fFdD]?\\s*,\\s*1(?:\\.0*)?[fFdD]?\\s*\\)");

    private static final Pattern UNSAFE = Pattern.compile(
        "glColor4|glColorMask|glColorMaterial|glMaterial|glAlphaFunc|GL_ALPHA_TEST|\\b3008\\b|glTexEnv|glTexGen|glMatrixMode"
            + "|GL_TEXTURE_MATRIX|glActiveTexture|setActiveTexture|glBlendColor|AlphaBlend|glBindTexture|TextureUtil|getGlTextureId"
            + "|DynamicTexture|\\beval\\s*\\(");

    private static final Map<String, Boolean> CACHE = new ConcurrentHashMap<>();

    private ScriptAlphaSafety() {}

    public static boolean isSafe(String scriptText) {
        if (scriptText == null) return false;
        return !UNSAFE.matcher(
            WHITE_OPAQUE.matcher(scriptText)
                .replaceAll(""))
            .find();
    }

    /** スクリプトのない（既定の描き方の）モデルは安全。読めないスクリプトは安全でないとする */
    public static boolean isSafe(String rendererPath, Function<String, String> loader) {
        if (rendererPath == null || rendererPath.isEmpty()) return true;
        return CACHE.computeIfAbsent(rendererPath, p -> {
            try {
                return isSafe(loader.apply(p));
            } catch (RuntimeException e) {
                return false;
            }
        });
    }
}
