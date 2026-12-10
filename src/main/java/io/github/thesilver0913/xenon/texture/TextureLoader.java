package io.github.thesilver0913.xenon.texture;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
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
import io.github.thesilver0913.xenon.compat.XenonShaders;
import io.github.thesilver0913.xenon.translucent.TranslucentFaces;
import jp.ngt.ngtlib.renderer.model.TextureSet;
import jp.ngt.rtm.render.ModelObject;

/**
 * B5の2：車両と台車のテクスチャを裏のスレッドで展開し、描画スレッドでは転送だけ行う。
 * <p>
 * 初めて描く車両のテクスチャがまだなければ、展開を裏で始めて、その車両はテクスチャがそろうまで描かない。
 * 転送はフレームの始めにまとめて進める（車両が描かれなくなっても途中のまま残らないように）。1フレームの転送の時間に
 * 上限を設け、大きなテクスチャは何フレームかに分けて転送する。転送が終わってから TextureManager に登録する。
 * 展開の途中で別の経路から同じテクスチャが読み込まれたら、こちらの作業は捨てる。
 * 展開できない形のPNGや読めないファイルは、描画のときに元の手順（{@link FastTexture} の同期の読み込み）に任せる。
 * 半透明の材質のテクスチャは、B4（translucent_skip）が使う半透明の画素の表も、同じ展開の結果から裏で作る。
 */
public final class TextureLoader {

    /** 1フレームで転送に使ってよい時間 */
    private static final long UPLOAD_BUDGET_NS = 4_000_000L;
    /** 1回に転送する画素の数の目安 */
    private static final int STEP_PIXELS = 1 << 18;

    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Xenon texture decoder #" + COUNTER.incrementAndGet());
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });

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

        /** 途中まで転送したテクスチャを捨てる */
        void discard() {
            if (texture != null) texture.deleteGlTexture();
            texture = null;
            decoded = null;
            future.cancel(false);
        }
    }

    /** 描画スレッドだけが触る。頼まれた順に転送する */
    private static final Map<ResourceLocation, Job> JOBS = new LinkedHashMap<>();
    /** 裏で展開できなかったもの（描画のときに同期で読む。展開をやり直さない） */
    private static final Set<ResourceLocation> SYNC = new HashSet<>();

    public TextureLoader() {}

    /** フレームの始めに、展開が終わったものを転送する */
    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || JOBS.isEmpty()) return;
        TextureManager tm = Minecraft.getMinecraft()
            .getTextureManager();
        boolean shaders = XenonShaders.active();
        long t0 = System.nanoTime();
        for (Iterator<Map.Entry<ResourceLocation, Job>> it = JOBS.entrySet()
            .iterator(); it.hasNext();) {
            Map.Entry<ResourceLocation, Job> e = it.next();
            Job job = e.getValue();
            if (shaders || tm.getTexture(e.getKey()) != null) {
                // シェーダーを使い始めた（元の読み込みに任せる）か、別の経路ですでに読み込まれた
                job.discard();
                it.remove();
                continue;
            }
            if (System.nanoTime() - t0 >= UPLOAD_BUDGET_NS || !job.future.isDone()) continue;
            if (pump(tm, e.getKey(), job, t0)) it.remove();
        }
    }

    /** 転送を進める。終わった（または諦めた）ら true */
    private static boolean pump(TextureManager tm, ResourceLocation texture, Job job, long t0) {
        if (job.texture == null) {
            try {
                job.decoded = job.future.get();
            } catch (Exception ex) {
                job.decoded = null;
            }
            if (job.decoded == null) {
                SYNC.add(texture);
                return true;
            }
            PngDecoder.Image image = job.decoded.image;
            job.texture = new FastTexture(texture, null);
            job.texture.beginUpload(image.width, image.height, job.decoded.blur, job.decoded.clamp);
        }
        PngDecoder.Image image = job.decoded.image;
        int step = Math.max(1, STEP_PIXELS / image.width);
        while (job.nextRow < image.height && System.nanoTime() - t0 < UPLOAD_BUDGET_NS) {
            int n = Math.min(step, image.height - job.nextRow);
            job.texture.continueUpload(image, job.nextRow, n);
            job.nextRow += n;
        }
        if (job.nextRow < image.height) return false;
        job.texture.markUploaded();
        tm.loadTexture(texture, job.texture);
        job.decoded = null;
        return true;
    }

    /**
     * このモデルのテクスチャがすべて使える状態か。まだなら裏の展開を頼む。
     *
     * @return false ならこのフレームは描かない
     */
    public static boolean ready(ModelObject model) {
        if (model == null || model.textures == null || XenonShaders.active()) return true;
        TextureManager tm = Minecraft.getMinecraft()
            .getTextureManager();
        boolean ready = true;
        for (TextureSet set : model.textures) {
            if (set == null) continue;
            if (set.material != null) ready &= ready(tm, set.material.texture, set.doAlphaBlend);
            if (set.subTextures != null) for (ResourceLocation r : set.subTextures) ready &= ready(tm, r, false);
        }
        return ready;
    }

    private static boolean ready(TextureManager tm, ResourceLocation texture, boolean alphaBlend) {
        if (texture == null || tm.getTexture(texture) != null || SYNC.contains(texture)) return true;
        if (!JOBS.containsKey(texture)) JOBS.put(texture, new Job(EXECUTOR.submit(() -> decode(texture, alphaBlend))));
        return false;
    }

    private static Decoded decode(ResourceLocation texture, boolean alphaBlend) {
        try {
            IResource resource = Minecraft.getMinecraft()
                .getResourceManager()
                .getResource(texture);
            PngDecoder.Image image;
            try (InputStream in = resource.getInputStream()) {
                image = PngDecoder.decode(in);
            }
            if (image == null) return null;
            if (alphaBlend) TranslucentFaces.offer(texture, image.width, image.height, image.argb);
            boolean[] flags = FastTexture.readFlags(resource, texture);
            return new Decoded(image, flags[0], flags[1]);
        } catch (Exception e) {
            ProjectXenon.LOG.debug("[async_texture] Could not decode {}: {}", texture, e.toString());
            return null;
        }
    }
}
