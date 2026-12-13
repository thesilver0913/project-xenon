package io.github.thesilver0913.xenon.translucent;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.config.XenonConfig;
import io.github.thesilver0913.xenon.texture.PngDecoder;
import jp.ngt.ngtlib.renderer.model.Face;
import jp.ngt.ngtlib.renderer.model.TextureCoordinate;

/**
 * B4：車両の半透明の段で、不透明な画素にしか触れない面を省く。
 * <p>
 * KaizPatchXは車両の半透明の段で、glAlphaFunc(GL_LESS, 1.0) を設定して AlphaBlend の材質の部品をすべて描き直す。
 * テクスチャ座標が覆う範囲の画素がすべて透明度255の面は、この段ではアルファテストで全画素が捨てられ、色も奥行きも書かない。
 * だから省いても1画素も変わらない。ここでは、面のテクスチャ座標の範囲（外側に1画素の余裕を持たせた四角）に
 * 透明度255未満の画素が1つでもあるかを調べ、ある面だけを半透明の段用の表示リストに入れる。
 * <p>
 * 設定 translucent_skip_clear が true（既定）のときは、透明度0の画素は数えない（透明度1〜254の画素だけを数える）。
 * 透明度0の画素は色を変えないが、元の描き方ではアルファテストを通って奥行きを書くので、後ろの半透明の物を隠すことがある。
 * 省くとその奥行きを書かなくなり、隠れていた物が見えるようになる（画素の色そのものは変わらない）。
 * テクスチャの部品のすき間を透明にしているパック（HC13000など）では、車体の大半の面のテクスチャ座標の範囲がすき間にかかり、
 * 半透明の段で描き直されていた。JTO（Minecraft 26.x への移植）で同じ判定に変えたところ、4両の前で48→60fpsになった。
 * false のときは透明度0の画素も数え、元の描き方と1画素も変わらないようにする。
 * <p>
 * SwanSongのシェーダーを使っている間（設定 translucent_skip_shaders で選んだときだけ働く）は、
 * 設定にかかわらず透明度0の画素も数える（{@link #mask(ResourceLocation, boolean)} の strict）。
 * 数えないと、部品のすき間に当たる場所に白い点がはっきり出る（Beddium＋SwanSong＋BSLで確かめた）。
 */
public final class TranslucentFaces {

    /** 車両の半透明の段（RenderVehicleBase の renderBody(…, 1, …)）を描いている間だけ true。描画スレッドだけで使う */
    public static boolean translucentPass;
    /** TextureManager.bindTexture で最後に付けたテクスチャ（それを通さない付け方をするスクリプトは ScriptAlphaSafety で外す） */
    public static ResourceLocation boundTexture;
    /** 表示リストを作る間だけ設定する、面の振り分け */
    public static Mask compileFilter;

    private static final Map<ResourceLocation, Mask> MASKS = new ConcurrentHashMap<>();
    /** 設定にかかわらず透明度0の画素も数える表（SwanSongのシェーダーを使っている間） */
    private static final Map<ResourceLocation, Mask> STRICT_MASKS = new ConcurrentHashMap<>();
    /** B3（light_skip）：透明度が0より大きい画素を数える表 */
    private static final Map<ResourceLocation, Mask> LIGHT_MASKS = new ConcurrentHashMap<>();
    private static final Mask NONE = new Mask(0, 0, 0, null, 1, 0, 0, null);

    private TranslucentFaces() {}

    /**
     * テクスチャの透明度の地図。読めなければ null（そのときは省かない）。
     *
     * @param strict true なら、設定にかかわらず透明度0の画素も数える
     */
    public static Mask mask(ResourceLocation texture, boolean strict) {
        boolean clear = clearSkipped();
        Mask m = strict && clear ? STRICT_MASKS.computeIfAbsent(texture, t -> load(t, 0))
            : MASKS.computeIfAbsent(texture, t -> load(t, clear ? 1 : 0));
        return m == NONE ? null : m;
    }

    /**
     * B3（light_skip）：発光用のテクスチャの「透明度が0より大きい画素」の地図。読めなければ null（そのときは省かない）。
     * 発光の段では、透明度0の画素はアルファテストで捨てられ、色も奥行きも書かない。
     */
    public static Mask lightMask(ResourceLocation texture) {
        Mask m = LIGHT_MASKS.computeIfAbsent(texture, t -> load(t, 1, 255));
        return m == NONE ? null : m;
    }

    /** 設定で透明度0の画素を数えないか */
    private static boolean clearSkipped() {
        return XenonConfig.get()
            .translucentSkipClear();
    }

    /** B5の裏の展開の結果から、まだない表を作っておく（裏のスレッドから呼ばれる） */
    public static void offer(ResourceLocation texture, int w, int h, int[] argb) {
        if (!MASKS.containsKey(texture)) MASKS.putIfAbsent(texture, build(w, h, argb, clearSkipped() ? 1 : 0, 254));
    }

    private static Mask load(ResourceLocation texture, int minAlpha) {
        return load(texture, minAlpha, 254);
    }

    /** 透明度が minAlpha 以上 maxAlpha 以下の画素を数える表を読む */
    private static Mask load(ResourceLocation texture, int minAlpha, int maxAlpha) {
        try (InputStream in = Minecraft.getMinecraft()
            .getResourceManager()
            .getResource(texture)
            .getInputStream()) {
            byte[] bytes = PngDecoder.readAll(in);
            PngDecoder.Image fast = PngDecoder.decode(bytes);
            if (fast != null) return build(fast.width, fast.height, fast.argb, minAlpha, maxAlpha);
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null) return NONE;
            int w = image.getWidth(), h = image.getHeight();
            int[] argb = new int[w * h];
            image.getRGB(0, 0, w, h, argb, 0, w);
            return build(w, h, argb, minAlpha, maxAlpha);
        } catch (Exception e) {
            ProjectXenon.LOG.debug("[translucent_skip] Could not read texture {}: {}", texture, e.toString());
            return NONE;
        }
    }

    /** 粗い表のマスの数の上限（粗い表は64KBまで） */
    private static final int MAX_CELLS = 1 << 14;

    /** 粗い表の1マスにまとめる画素の幅（2の累乗）。マスの数が {@link #MAX_CELLS} 以下になる最小の幅 */
    static int cellSize(int w, int h) {
        int c = 1;
        while ((long) ((w + c - 1) / c) * ((h + c - 1) / c) > MAX_CELLS) c <<= 1;
        return c;
    }

    /**
     * 表を作る。画素ごとの「透明度255未満か」を1ビットで持つ表（正確な判定用）と、
     * それをマスにまとめた粗い表の累積（半透明の画素がない広い範囲をすぐに見分ける用）の2段にする。
     * 画素ごとに数を持つ表（4バイト）と比べて、大きさは約32分の1。
     */
    private static Mask build(int w, int h, int[] argb, int minAlpha, int maxAlpha) {
        int words = (w + 63) >>> 6;
        long[] bits = new long[words * h];
        int c = cellSize(w, h);
        int cw = (w + c - 1) / c, ch = (h + c - 1) / c;
        boolean[] cell = new boolean[cw * ch];
        for (int y = 0; y < h; y++) {
            int row = y * words, crow = (y / c) * cw;
            for (int x = 0; x < w; x++) {
                int alpha = argb[y * w + x] >>> 24;
                if (alpha >= minAlpha && alpha <= maxAlpha) {
                    bits[row + (x >>> 6)] |= 1L << (x & 63);
                    cell[crow + x / c] = true;
                }
            }
        }
        int[] sum = new int[(cw + 1) * (ch + 1)];
        for (int y = 0; y < ch; y++) {
            int acc = 0;
            for (int x = 0; x < cw; x++) {
                if (cell[y * cw + x]) acc++;
                sum[(y + 1) * (cw + 1) + x + 1] = sum[y * (cw + 1) + x + 1] + acc;
            }
        }
        return new Mask(w, h, words, bits, c, cw, ch, sum);
    }

    /** 面を半透明の段用の表示リストに入れるか */
    public static boolean keep(Face face, Mask mask) {
        if (mask.total() == 0) return false; // 半透明の画素が1つもないテクスチャ
        TextureCoordinate[] uv = face.textureCoordinates;
        float minU, maxU, minV, maxV;
        if (uv == null || uv.length == 0) {
            minU = maxU = minV = maxV = 0.0F; // 元の描き方ではテクスチャ座標(0,0)で描かれる
        } else {
            minU = maxU = uv[0].getU();
            minV = maxV = uv[0].getV();
            for (int i = 1; i < uv.length; i++) {
                float u = uv[i].getU(), v = uv[i].getV();
                if (u < minU) minU = u;
                if (u > maxU) maxU = u;
                if (v < minV) minV = v;
                if (v > maxV) maxV = v;
            }
        }
        if (!(Float.isFinite(minU) && Float.isFinite(maxU) && Float.isFinite(minV) && Float.isFinite(maxV)))
            return true;
        // Minecraftのテクスチャは繰り返し（GL_REPEAT）。v=0がPNGの上の行
        long x0 = (long) Math.floor(minU * mask.w) - 1, x1 = (long) Math.floor(maxU * mask.w) + 1;
        long y0 = (long) Math.floor(minV * mask.h) - 1, y1 = (long) Math.floor(maxV * mask.h) + 1;
        if (x1 - x0 + 1 >= mask.w || y1 - y0 + 1 >= mask.h) return true; // テクスチャ全体を覆う
        return mask.anyWrapped(x0, y0, x1, y1);
    }

    public static final class Mask {

        /** テクスチャの画素の幅と高さ */
        final int w, h;
        /** 画素ごとのビット（1行に words 個の long） */
        private final int words;
        private final long[] bits;
        /** 粗い表：1マスの画素の幅、マスの数（横・縦）、半透明ありのマスの数の累積 */
        private final int cell, cw, ch;
        private final int[] sum;

        Mask(int w, int h, int words, long[] bits, int cell, int cw, int ch, int[] sum) {
            this.w = w;
            this.h = h;
            this.words = words;
            this.bits = bits;
            this.cell = cell;
            this.cw = cw;
            this.ch = ch;
            this.sum = sum;
        }

        int total() {
            return sum[ch * (cw + 1) + cw];
        }

        /** 画素の四角（0 ≤ x0 ≤ x1 < w、0 ≤ y0 ≤ y1 < h）の中に、透明度255未満の画素があるか */
        private boolean any(int x0, int y0, int x1, int y1) {
            // まず粗い表で、四角に重なるマスに半透明の画素が1つもなければ「ない」
            int a = x0 / cell, b = x1 / cell, c = y0 / cell, d = y1 / cell;
            int W = cw + 1;
            if (sum[(d + 1) * W + b + 1] - sum[c * W + b + 1] - sum[(d + 1) * W + a] + sum[c * W + a] == 0)
                return false;
            // 次に画素ごとのビットを、行ごとに64画素ずつ調べる（見つかったらそこで終わる）
            int w0 = x0 >>> 6, w1 = x1 >>> 6;
            long first = -1L << (x0 & 63), last = -1L >>> (63 - (x1 & 63));
            for (int y = y0; y <= y1; y++) {
                int row = y * words;
                if (w0 == w1) {
                    if ((bits[row + w0] & first & last) != 0) return true;
                    continue;
                }
                if ((bits[row + w0] & first) != 0 || (bits[row + w1] & last) != 0) return true;
                for (int i = w0 + 1; i < w1; i++) if (bits[row + i] != 0) return true;
            }
            return false;
        }

        /** テクスチャの端で折り返す画素の四角の中に、透明度255未満の画素があるか（幅と高さはテクスチャより小さいこと） */
        boolean anyWrapped(long x0, long y0, long x1, long y1) {
            int ax = (int) Math.floorMod(x0, (long) w), bx = (int) Math.floorMod(x1, (long) w);
            int ay = (int) Math.floorMod(y0, (long) h), by = (int) Math.floorMod(y1, (long) h);
            int[][] xs = ax <= bx ? new int[][] { { ax, bx } } : new int[][] { { ax, w - 1 }, { 0, bx } };
            int[][] ys = ay <= by ? new int[][] { { ay, by } } : new int[][] { { ay, h - 1 }, { 0, by } };
            for (int[] xr : xs) for (int[] yr : ys) if (any(xr[0], yr[0], xr[1], yr[1])) return true;
            return false;
        }

        /** 表の大きさ（バイト） */
        long bytes() {
            return bits.length * 8L + sum.length * 4L;
        }
    }
}
