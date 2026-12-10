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
 * 透明度0の画素も「255未満」に含める。元の描き方ではその画素もアルファテストを通って奥行きを書くので、省くと変わりうるため。
 */
public final class TranslucentFaces {

    /** 車両の半透明の段（RenderVehicleBase の renderBody(…, 1, …)）を描いている間だけ true。描画スレッドだけで使う */
    public static boolean translucentPass;
    /** TextureManager.bindTexture で最後に付けたテクスチャ（それを通さない付け方をするスクリプトは ScriptAlphaSafety で外す） */
    public static ResourceLocation boundTexture;
    /** 表示リストを作る間だけ設定する、面の振り分け */
    public static Mask compileFilter;

    private static final Map<ResourceLocation, Mask> MASKS = new ConcurrentHashMap<>();
    private static final Mask NONE = new Mask(0, 0, null);

    private TranslucentFaces() {}

    /** テクスチャの透明度の地図。読めなければ null（そのときは省かない） */
    public static Mask mask(ResourceLocation texture) {
        Mask m = MASKS.computeIfAbsent(texture, TranslucentFaces::load);
        return m == NONE ? null : m;
    }

    /** B5の裏の展開の結果から、まだない表を作っておく（裏のスレッドから呼ばれる） */
    public static void offer(ResourceLocation texture, int w, int h, int[] argb) {
        if (!MASKS.containsKey(texture)) MASKS.putIfAbsent(texture, build(w, h, argb));
    }

    private static Mask load(ResourceLocation texture) {
        try (InputStream in = Minecraft.getMinecraft()
            .getResourceManager()
            .getResource(texture)
            .getInputStream()) {
            byte[] bytes = PngDecoder.readAll(in);
            PngDecoder.Image fast = PngDecoder.decode(bytes);
            if (fast != null) return build(fast.width, fast.height, fast.argb);
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null) return NONE;
            int w = image.getWidth(), h = image.getHeight();
            int[] argb = new int[w * h];
            image.getRGB(0, 0, w, h, argb, 0, w);
            return build(w, h, argb);
        } catch (Exception e) {
            ProjectXenon.LOG.debug("[translucent_skip] Could not read texture {}: {}", texture, e.toString());
            return NONE;
        }
    }

    private static Mask build(int w, int h, int[] argb) {
        // 透明度255未満の画素の数の累積（左上からの四角の合計を1回で求めるため）
        int[] sum = new int[(w + 1) * (h + 1)];
        for (int y = 0; y < h; y++) {
            int acc = 0;
            for (int x = 0; x < w; x++) {
                if ((argb[y * w + x] >>> 24) < 255) acc++;
                sum[(y + 1) * (w + 1) + x + 1] = sum[y * (w + 1) + x + 1] + acc;
            }
        }
        return new Mask(w, h, sum);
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
        return mask.countWrapped(x0, y0, x1, y1) > 0;
    }

    public static final class Mask {

        final int w, h;
        private final int[] sum;

        Mask(int w, int h, int[] sum) {
            this.w = w;
            this.h = h;
            this.sum = sum;
        }

        int total() {
            return sum[h * (w + 1) + w];
        }

        /** 0 ≤ x0 ≤ x1 < w、0 ≤ y0 ≤ y1 < h の四角の中の数 */
        private int count(int x0, int y0, int x1, int y1) {
            int W = w + 1;
            return sum[(y1 + 1) * W + x1 + 1] - sum[y0 * W + x1 + 1] - sum[(y1 + 1) * W + x0] + sum[y0 * W + x0];
        }

        /** テクスチャの端で折り返す四角の中の数（幅と高さはテクスチャより小さいこと） */
        int countWrapped(long x0, long y0, long x1, long y1) {
            int ax = (int) Math.floorMod(x0, (long) w), bx = (int) Math.floorMod(x1, (long) w);
            int ay = (int) Math.floorMod(y0, (long) h), by = (int) Math.floorMod(y1, (long) h);
            int n = 0;
            int[][] xs = ax <= bx ? new int[][] { { ax, bx } } : new int[][] { { ax, w - 1 }, { 0, bx } };
            int[][] ys = ay <= by ? new int[][] { { ay, by } } : new int[][] { { ay, h - 1 }, { 0, by } };
            for (int[] xr : xs) for (int[] yr : ys) n += count(xr[0], yr[0], xr[1], yr[1]);
            return n;
        }
    }
}
