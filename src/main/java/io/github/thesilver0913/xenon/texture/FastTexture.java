package io.github.thesilver0913.xenon.texture;

import java.io.IOException;
import java.io.InputStream;
import java.nio.IntBuffer;

import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.data.TextureMetadataSection;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.compat.XenonShaders;

/**
 * B5：RTMのテクスチャを、ImageIO と getRGB を通さずに読み込む（{@link PngDecoder}）。
 * <p>
 * 元の {@link SimpleTexture#loadTexture} と同じ手順（テクスチャの確保、.mcmeta のぼかし・繰り返しの設定、転送）を行う。
 * 対象外の形のPNGは元の読み込みに任せる。裏のスレッドで展開済みの画像を渡されたときは、それを1回だけ使う
 * （リソースの再読み込みのときは、ファイルから読み直す）。
 */
public class FastTexture extends SimpleTexture {

    /** 一度に転送する画素の数（元の TextureUtil と同じ） */
    private static final int CHUNK = 4194304;
    private static IntBuffer buffer;

    private final ResourceLocation location;
    private PngDecoder.Image decoded;

    public FastTexture(ResourceLocation location, PngDecoder.Image decoded) {
        super(location);
        this.location = location;
        this.decoded = decoded;
    }

    /** 裏の展開のあと、分けて転送し終えたもの。最初の loadTexture では何もしない */
    private boolean preUploaded;

    @Override
    public void loadTexture(IResourceManager manager) throws IOException {
        if (this.preUploaded) {
            this.preUploaded = false;
            return;
        }
        PngDecoder.Image image = this.decoded;
        this.decoded = null;
        if (XenonShaders.active()) {
            // シェーダーを使っている間は元の読み込み（OptiFineはそこで法線・光沢のテクスチャも読む）。
            // シェーダーパックを入れたあとのリソースの再読み込みでも、ここを通って元の読み込みに切り替わる
            super.loadTexture(manager);
            return;
        }
        IResource resource = manager.getResource(this.location);
        if (image == null) {
            try (InputStream in = resource.getInputStream()) {
                image = PngDecoder.decode(in);
            }
            if (image == null) { // 対象外の形
                super.loadTexture(manager);
                return;
            }
        }
        boolean[] flags = readFlags(resource, this.location);
        this.deleteGlTexture();
        allocate(this.getGlTextureId(), image.width, image.height, flags[0], flags[1]);
        uploadRows(image, 0, image.height);
    }

    /** 裏の展開から分けて転送するとき：確保と設定だけ行う（このテクスチャが結び付いた状態になる） */
    void beginUpload(int width, int height, boolean blur, boolean clamp) {
        this.deleteGlTexture();
        allocate(this.getGlTextureId(), width, height, blur, clamp);
    }

    /** 分けて転送するとき：続きの行を転送する */
    void continueUpload(PngDecoder.Image image, int y, int rows) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.getGlTextureId());
        uploadRows(image, y, rows);
    }

    void markUploaded() {
        this.preUploaded = true;
    }

    /** .mcmeta の [ぼかし, 繰り返さない]（元の SimpleTexture と同じ読み方） */
    static boolean[] readFlags(IResource resource, ResourceLocation location) {
        boolean blur = false, clamp = false;
        if (resource.hasMetadata()) {
            try {
                TextureMetadataSection meta = (TextureMetadataSection) resource.getMetadata("texture");
                if (meta != null) {
                    blur = meta.getTextureBlur();
                    clamp = meta.getTextureClamp();
                }
            } catch (RuntimeException e) {
                ProjectXenon.LOG.warn("Failed reading metadata of: " + location, e);
            }
        }
        return new boolean[] { blur, clamp };
    }

    /** TextureUtil.uploadTextureImageAllocate と同じ確保と設定 */
    private static void allocate(int id, int w, int h, boolean blur, boolean clamp) {
        TextureUtil.allocateTexture(id, w, h); // 確保して、このテクスチャを結び付けた状態になる
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, blur ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, blur ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        int wrap = clamp ? GL11.GL_CLAMP : GL11.GL_REPEAT;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap);
    }

    /** 結び付いているテクスチャへ、行 y から rows 行を転送する */
    private static void uploadRows(PngDecoder.Image image, int y0, int rowCount) {
        int w = image.width;
        if (buffer == null) buffer = GLAllocation.createDirectIntBuffer(CHUNK);
        int rows = Math.max(1, CHUNK / w);
        for (int y = y0, end = y0 + rowCount; y < end; y += rows) {
            int n = Math.min(rows, end - y);
            buffer.clear();
            buffer.put(image.argb, y * w, n * w);
            buffer.flip();
            GL11.glTexSubImage2D(
                GL11.GL_TEXTURE_2D,
                0,
                0,
                y,
                w,
                n,
                GL12.GL_BGRA,
                GL12.GL_UNSIGNED_INT_8_8_8_8_REV,
                buffer);
        }
    }
}
