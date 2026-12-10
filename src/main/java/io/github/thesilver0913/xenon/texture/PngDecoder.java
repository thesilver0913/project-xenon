package io.github.thesilver0913.xenon.texture;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * B5：よくある形のPNGを、ImageIO と BufferedImage.getRGB を通さずに ARGB の画素の並びへ展開する。
 * <p>
 * 対象は、8ビットのRGB・RGBAと、1・2・4・8ビットのパレット（インターレースなし）。パックのPNGの99%がこれにあたる。
 * 結果は、Java 8 の ImageIO.read のあとに getRGB で取り出したものと同じになるようにしている（全パックのPNGで確かめた）。
 * <ul>
 * <li>色の補正（gAMA・iCCP・sRGB・cHRM）は ImageIO と同じく使わない</li>
 * <li>パレットの tRNS は使う。RGBの tRNS は Java 8 の ImageIO と同じく使わない</li>
 * </ul>
 * それ以外の形（グレー、16ビット、インターレース）と、壊れたファイルでは {@code null} を返す。呼び出し側は元の読み込みに戻す。
 */
public final class PngDecoder {

    /** 展開した画像 */
    public static final class Image {

        public final int width, height;
        /** 0xAARRGGBB、左上から行ごと */
        public final int[] argb;

        Image(int width, int height, int[] argb) {
            this.width = width;
            this.height = height;
            this.argb = argb;
        }
    }

    private static final long SIGNATURE = 0x89504E470D0A1A0AL;
    /** これより大きい画像は扱わない（壊れたヘッダーで大きな配列を作らないように） */
    private static final long MAX_PIXELS = 1L << 26;

    private PngDecoder() {}

    public static Image decode(InputStream in) throws IOException {
        return decode(readAll(in));
    }

    public static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream(Math.max(in.available(), 8192));
        byte[] buf = new byte[65536];
        int r;
        while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
        return bo.toByteArray();
    }

    /** 対象外の形か壊れていれば null */
    public static Image decode(byte[] b) {
        try {
            return decode0(b);
        } catch (RuntimeException | DataFormatException e) {
            return null;
        }
    }

    private static Image decode0(byte[] b) throws DataFormatException {
        if (b.length < 33 || readLong(b, 0) != SIGNATURE) return null;
        int p = 8;
        int width = 0, height = 0, depth = 0, colorType = -1;
        int[] palette = null;
        byte[] paletteAlpha = null;
        Inflater inf = new Inflater();
        byte[] raw = null;
        int rawPos = 0;
        try {
            while (p + 8 <= b.length) {
                int len = readInt(b, p);
                int type = readInt(b, p + 4);
                int data = p + 8;
                if (len < 0 || data + len > b.length) return null;
                switch (type) {
                    case 0x49484452: { // IHDR
                        width = readInt(b, data);
                        height = readInt(b, data + 4);
                        depth = b[data + 8] & 0xFF;
                        colorType = b[data + 9] & 0xFF;
                        int compression = b[data + 10], filter = b[data + 11], interlace = b[data + 12];
                        if (width <= 0 || height <= 0 || (long) width * height > MAX_PIXELS) return null;
                        if (compression != 0 || filter != 0 || interlace != 0) return null;
                        boolean ok = (colorType == 2 || colorType == 6) && depth == 8
                            || colorType == 3 && (depth == 1 || depth == 2 || depth == 4 || depth == 8);
                        if (!ok) return null;
                        raw = new byte[(rowBytes(width, colorType, depth) + 1) * height];
                        break;
                    }
                    case 0x504C5445: { // PLTE
                        int n = len / 3;
                        palette = new int[n];
                        for (int i = 0; i < n; i++) {
                            int o = data + i * 3;
                            palette[i] = (b[o] & 0xFF) << 16 | (b[o + 1] & 0xFF) << 8 | (b[o + 2] & 0xFF);
                        }
                        break;
                    }
                    case 0x74524E53: // tRNS
                        if (colorType == 3) {
                            paletteAlpha = new byte[len];
                            System.arraycopy(b, data, paletteAlpha, 0, len);
                        }
                        break;
                    case 0x49444154: // IDAT
                        if (raw == null) return null;
                        inf.setInput(b, data, len);
                        while (!inf.needsInput() && rawPos < raw.length) {
                            int n = inf.inflate(raw, rawPos, raw.length - rawPos);
                            rawPos += n;
                            if (n == 0 && (inf.finished() || inf.needsDictionary())) break;
                        }
                        break;
                    case 0x49454E44: // IEND
                        p = b.length;
                        continue;
                    default:
                        break;
                }
                p = data + len + 4; // CRCは確かめない（ImageIOも確かめない）
            }
        } finally {
            inf.end();
        }
        if (raw == null || rawPos < raw.length) return null;
        if (colorType == 3 && palette == null) return null;
        return new Image(width, height, toArgb(raw, width, height, colorType, depth, palette, paletteAlpha));
    }

    private static int rowBytes(int width, int colorType, int depth) {
        switch (colorType) {
            case 2:
                return width * 3;
            case 6:
                return width * 4;
            default:
                return (width * depth + 7) >> 3;
        }
    }

    private static int[] toArgb(byte[] raw, int w, int h, int colorType, int depth, int[] palette, byte[] palAlpha) {
        int bpp = colorType == 2 ? 3 : colorType == 6 ? 4 : 1; // フィルタで使う、左の画素までのバイト数
        int stride = rowBytes(w, colorType, depth);
        int[] out = new int[w * h];
        int[] pal = null;
        if (colorType == 3) {
            // ImageIO はパレットの大きさに足りない番号を黒（不透明）として扱う
            int size = 1 << depth;
            pal = new int[Math.max(size, palette.length)];
            for (int i = 0; i < pal.length; i++) {
                int rgb = i < palette.length ? palette[i] : 0;
                int a = palAlpha != null && i < palAlpha.length ? palAlpha[i] & 0xFF : 0xFF;
                pal[i] = a << 24 | rgb;
            }
        }
        byte[] prev = new byte[stride];
        byte[] cur = new byte[stride];
        int o = 0;
        for (int y = 0; y < h; y++) {
            int ft = raw[o++] & 0xFF;
            System.arraycopy(raw, o, cur, 0, stride);
            o += stride;
            unfilter(ft, cur, prev, bpp, stride);
            int row = y * w;
            if (colorType == 6) {
                for (int x = 0, i = 0; x < w; x++, i += 4) {
                    out[row + x] = (cur[i + 3] & 0xFF) << 24 | (cur[i] & 0xFF) << 16
                        | (cur[i + 1] & 0xFF) << 8
                        | (cur[i + 2] & 0xFF);
                }
            } else if (colorType == 2) {
                for (int x = 0, i = 0; x < w; x++, i += 3) {
                    out[row + x] = 0xFF000000 | (cur[i] & 0xFF) << 16 | (cur[i + 1] & 0xFF) << 8 | (cur[i + 2] & 0xFF);
                }
            } else if (depth == 8) {
                for (int x = 0; x < w; x++) out[row + x] = pal[cur[x] & 0xFF];
            } else {
                int mask = (1 << depth) - 1, perByte = 8 / depth;
                for (int x = 0; x < w; x++) {
                    int v = cur[x / perByte] & 0xFF;
                    int shift = 8 - depth * (x % perByte + 1);
                    out[row + x] = pal[(v >> shift) & mask];
                }
            }
            byte[] t = prev;
            prev = cur;
            cur = t;
        }
        return out;
    }

    private static void unfilter(int ft, byte[] cur, byte[] prev, int bpp, int n) {
        switch (ft) {
            case 0:
                return;
            case 1:
                for (int i = bpp; i < n; i++) cur[i] += cur[i - bpp];
                return;
            case 2:
                for (int i = 0; i < n; i++) cur[i] += prev[i];
                return;
            case 3:
                for (int i = 0; i < bpp; i++) cur[i] += (prev[i] & 0xFF) >> 1;
                for (int i = bpp; i < n; i++) cur[i] += ((cur[i - bpp] & 0xFF) + (prev[i] & 0xFF)) >> 1;
                return;
            case 4:
                for (int i = 0; i < bpp; i++) cur[i] += prev[i];
                for (int i = bpp; i < n; i++) {
                    int a = cur[i - bpp] & 0xFF, bb = prev[i] & 0xFF, c = prev[i - bpp] & 0xFF;
                    int pp = a + bb - c, pa = Math.abs(pp - a), pb = Math.abs(pp - bb), pc = Math.abs(pp - c);
                    cur[i] += pa <= pb && pa <= pc ? a : pb <= pc ? bb : c;
                }
                return;
            default:
                throw new IllegalArgumentException("bad filter " + ft);
        }
    }

    private static int readInt(byte[] b, int p) {
        return (b[p] & 0xFF) << 24 | (b[p + 1] & 0xFF) << 16 | (b[p + 2] & 0xFF) << 8 | (b[p + 3] & 0xFF);
    }

    private static long readLong(byte[] b, int p) {
        return (long) readInt(b, p) << 32 | (readInt(b, p + 4) & 0xFFFFFFFFL);
    }
}
