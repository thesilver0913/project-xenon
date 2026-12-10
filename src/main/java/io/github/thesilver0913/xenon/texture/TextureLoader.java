package io.github.thesilver0913.xenon.texture;

import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.translucent.TranslucentFaces;
import jp.ngt.ngtlib.renderer.model.TextureSet;
import jp.ngt.ngtlib.util.NGTUtilClient;
import jp.ngt.rtm.render.ModelObject;

/**
 * B5の2：車両と台車のテクスチャを裏のスレッドで展開し、描画スレッドでは転送だけ行う。
 * <p>
 * 初めて描く車両のテクスチャがまだなければ、展開を裏で始めて、その車両はそのフレームでは描かない。
 * 展開が終わったら、描画スレッドで転送する（1フレームの転送の時間に上限を設け、まとめて転送して引っかからないようにする）。
 * 展開できない形のPNGや読めないファイルは、描画のときに元の手順（{@link FastTexture} の同期の読み込み）に任せる。
 * B4（translucent_skip）が使う半透明の画素の表も、同じ展開の結果から裏で作る。
 */
public final class TextureLoader {

    /** 1フレームで転送に使ってよい時間 */
    private static final long UPLOAD_BUDGET_NS = 4_000_000L;

    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Xenon texture decoder #" + COUNTER.incrementAndGet());
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });
    /** 描画スレッドだけが触る */
    private static final Map<ResourceLocation, Job> JOBS = new HashMap<>();
    /** 1回に転送する画素の数の目安（大きなテクスチャは何フレームかに分けて転送する） */
    private static final int STEP_PIXELS = 1 << 18;

    private static final class Decoded {

        final PngDecoder.Image image;
        final boolean blur, clamp;

        Decoded(PngDecoder.Image image, boolean blur, boolean clamp) {
            this.image = image;
            this.blur = blur;
            this.clamp = clamp;
        }
    }

    private static final class Job {

        final Future<Decoded> future;
        Decoded decoded;
        FastTexture texture;
        int nextRow;

        Job(Future<Decoded> future) {
            this.future = future;
        }
    }

    /** 裏で展開できなかったもの（描画のときに同期で読む。展開をやり直さない） */
    private static final Set<ResourceLocation> SYNC = new HashSet<>();
    private static long uploadedNs;

    public TextureLoader() {}

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) uploadedNs = 0;
    }

    /**
     * このモデルのテクスチャがすべて使える状態か。まだなら展開を始めるか、終わった分を転送する。
     *
     * @return false ならこのフレームは描かない
     */
    public static boolean ready(ModelObject model) {
        if (model == null || model.textures == null || NGTUtilClient.usingShader()) return true;
        TextureManager tm = Minecraft.getMinecraft()
            .getTextureManager();
        boolean ready = true;
        for (TextureSet set : model.textures) {
            if (set == null) continue;
            if (set.material != null) ready &= ready(tm, set.material.texture);
            if (set.subTextures != null) for (ResourceLocation r : set.subTextures) ready &= ready(tm, r);
        }
        return ready;
    }

    private static boolean ready(TextureManager tm, ResourceLocation texture) {
        if (texture == null || tm.getTexture(texture) != null || SYNC.contains(texture)) return true;
        Job job = JOBS.get(texture);
        if (job == null) {
            JOBS.put(texture, new Job(EXECUTOR.submit(() -> decode(texture))));
            return false;
        }
        if (!job.future.isDone() || uploadedNs >= UPLOAD_BUDGET_NS) return false; // 残りは次のフレームで
        long t0 = System.nanoTime();
        try {
            if (job.texture == null) {
                try {
                    job.decoded = job.future.get();
                } catch (Exception e) {
                    job.decoded = null;
                }
                if (job.decoded == null) {
                    JOBS.remove(texture);
                    SYNC.add(texture);
                    return true; // 描画のときに同期で読む（読めなければ元の手順で「見つからない」テクスチャになる）
                }
                PngDecoder.Image image = job.decoded.image;
                job.texture = new FastTexture(texture, null);
                job.texture.beginUpload(image.width, image.height, job.decoded.blur, job.decoded.clamp);
            }
            PngDecoder.Image image = job.decoded.image;
            int step = Math.max(1, STEP_PIXELS / image.width);
            while (job.nextRow < image.height) {
                int n = Math.min(step, image.height - job.nextRow);
                job.texture.continueUpload(image, job.nextRow, n);
                job.nextRow += n;
                if (System.nanoTime() - t0 + uploadedNs >= UPLOAD_BUDGET_NS) break;
            }
            if (job.nextRow < image.height) return false;
            JOBS.remove(texture);
            job.texture.markUploaded();
            tm.loadTexture(texture, job.texture);
            return true;
        } finally {
            uploadedNs += System.nanoTime() - t0;
        }
    }

    private static Decoded decode(ResourceLocation texture) {
        try {
            IResource resource = Minecraft.getMinecraft()
                .getResourceManager()
                .getResource(texture);
            PngDecoder.Image image;
            try (InputStream in = resource.getInputStream()) {
                image = PngDecoder.decode(in);
            }
            if (image == null) return null;
            TranslucentFaces.offer(texture, image.width, image.height, image.argb);
            boolean[] flags = FastTexture.readFlags(resource, texture);
            return new Decoded(image, flags[0], flags[1]);
        } catch (Exception e) {
            ProjectXenon.LOG.debug("[async_texture] Could not decode {}: {}", texture, e.toString());
            return null;
        }
    }
}
