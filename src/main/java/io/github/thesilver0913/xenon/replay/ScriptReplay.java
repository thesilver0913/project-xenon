package io.github.thesilver0913.xenon.replay;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.compat.XenonShaders;
import io.github.thesilver0913.xenon.profile.RenderProfiler;
import jp.ngt.ngtlib.renderer.GLHelper;

/**
 * B1：遠くの車両の描画スクリプトを数フレームに1回だけ動かし、間のフレームは前回の描画を再生する。
 * <p>
 * 描画スクリプトの render() は、車両1両・材質1つ・描画の段1つごとに毎フレーム動き、CPUの時間の大部分を使う。
 * スクリプトが出すのは OpenGL の命令（行列の変換と、部品の表示リストの呼び出し）なので、スクリプトを動かす間の命令を
 * 表示リストに記録しておけば、次のフレームはそれを呼ぶだけで同じ絵が出る。車両の位置と向きはスクリプトの外
 * （RenderVehicleBase）で毎フレーム掛けるので、記録を再生しても車両は滑らかに動く。変わるのは、扉・パンタグラフ・
 * 車輪の回転など、スクリプトの中で動く部分の更新の間隔だけ。
 * <p>
 * 本番の車両スクリプトの多くは時刻（Date.now）で扉などを動かすので、「状態が変わらなければ使い回す」形では効かない。
 * 時刻で動くスクリプトは、フレームレートが変わっても正しく動くように書かれているので、遠くの車両だけ実行の回数を減らす。
 * 距離が settings.script_replay_distance 未満なら毎フレーム、その2倍未満なら40msに1回、それより遠ければ66msに1回。
 * 間隔はフレーム数でなく時間で決めるので、FPSが低いときでも遠くの扉などの動きが極端にぎこちなくならない。
 * <p>
 * 記録が使えないとき（初めて見た組み合わせ、記録の途中で部品の表示リストやテクスチャを新しく作る必要が出た）は、
 * 記録を捨ててそのフレームは普通に動かす。表示リストを自分で作るスクリプトや、OpenGLの状態を読むスクリプトは対象にしない。
 */
public final class ScriptReplay {

    /** 記録中は true（描画スレッドだけ） */
    public static boolean recording;
    /** 記録の途中で、記録できないことが起きた */
    public static boolean dirty;
    private static final List<ResourceLocation> TEXTURES_LOADED_WHILE_RECORDING = new ArrayList<>();

    private static int frame;
    /** このフレームの始まりの時刻 */
    private static long frameNanos;
    private static double nearSq, farSq;
    /** 遠い車両でスクリプトを動かす間隔（時間で決める。FPSが低くても動きが止まって見えないように） */
    private static final long MID_INTERVAL_NS = 40_000_000L, FAR_INTERVAL_NS = 66_000_000L;

    private static final class Entry {

        int list;
        boolean valid;
        boolean needNormal;
        int seen;
        /** 記録に入っている部品の描画の数（profile の計測用。profile が切れていれば0） */
        int parts;
        Object renderer;
    }

    /** 物ごとの状態。同じフレームの段・材質はすべて同じ判断（実行か再生か）にそろえる（扉と窓がずれないように） */
    private static final class State {

        int decidedFrame = -1;
        boolean refresh;
        long lastRefreshNanos = Long.MIN_VALUE / 2;
        int usedFrame;
        final Map<Integer, Entry> slots = new HashMap<>(4);
    }

    /** 物が消えたら sweep で表示リストごと消す（弱い参照にすると、表示リストを消せないまま消えてしまう） */
    private static final Map<Entity, State> ENTRIES = new HashMap<>();

    /** 表示リストを自分で作る、OpenGLの状態を読む、選択モードを使うスクリプトは対象にしない */
    private static final Pattern UNSAFE = Pattern.compile(
        "glNewList|glEndList|startCompile|generateGLList|glGet|glIsEnabled|glReadPixels|glRenderMode|glFeedbackBuffer"
            + "|glSelectBuffer|glGenTextures|glTexImage|TextureUtil|DynamicTexture|\\beval\\s*\\(");
    private static final Map<String, Boolean> SAFE_SCRIPTS = Collections.synchronizedMap(new HashMap<>());

    public ScriptReplay() {}

    public static void configure(int distance) {
        nearSq = (double) distance * distance;
        farSq = 4.0 * nearSq;
    }

    public static boolean isSafeScript(String path, String text) {
        if (path == null) return true; // スクリプトのない描き方
        return SAFE_SCRIPTS.computeIfAbsent(
            path,
            p -> text != null && !UNSAFE.matcher(text)
                .find());
    }

    /** 記録の途中でテクスチャが初めて読み込まれる（その読み込みが表示リストに入ってしまう） */
    public static void textureLoadedWhileRecording(ResourceLocation texture) {
        dirty = true;
        TEXTURES_LOADED_WHILE_RECORDING.add(texture);
    }

    /**
     * スクリプトの render を、記録の再生・記録・普通の実行のどれかで行う。
     *
     * @param key      描く物（車両・台車）
     * @param slot     描画の段と材質の組
     * @param renderer 描いているレンダラー（モデルが変わったら記録を作り直す）
     */
    public static void render(Entity key, int slot, Object renderer, Operation<Void> original, String func,
        Object[] args) {
        // 外側で表示リストを作っている途中なら、その中に入れ子で記録はできない
        if (recording || GLHelper.isCompiling() || XenonShaders.active()) {
            original.call(func, args);
            return;
        }
        State st = ENTRIES.get(key);
        if (st == null) ENTRIES.put(key, st = new State());
        st.usedFrame = frame;
        if (st.decidedFrame != frame) {
            st.decidedFrame = frame;
            long interval = interval(key);
            st.refresh = interval == 0 || frameNanos - st.lastRefreshNanos >= interval;
            if (st.refresh) st.lastRefreshNanos = frameNanos;
        }
        Entry e = st.slots.get(slot);
        if (e == null) st.slots.put(slot, e = new Entry());
        if (e.renderer != renderer) {
            e.renderer = renderer;
            e.valid = false;
            e.seen = 0;
        }
        if (!st.refresh && e.valid) {
            GL11.glCallList(e.list);
            RenderProfiler.replay(e.parts);
            return;
        }
        if (interval(key) == 0 || e.seen < 1 || e.needNormal) {
            // 近い車両、初めて見た組み合わせ（部品の表示リストがまだない）、前回記録できなかったもの：普通に動かす
            e.needNormal = false;
            e.seen++;
            e.valid = false;
            original.call(func, args);
            return;
        }

        if (e.list == 0) e.list = GL11.glGenLists(1);
        if (e.list == 0) { // 表示リストを作れない（メモリ不足など）
            original.call(func, args);
            return;
        }
        recording = true;
        dirty = false;
        boolean ok = false;
        int partsBefore = RenderProfiler.partDraws;
        GL11.glNewList(e.list, GL11.GL_COMPILE);
        try {
            original.call(func, args);
            ok = true;
        } finally {
            GL11.glEndList();
            recording = false;
            if (!ok) e.valid = false;
        }
        if (dirty) {
            e.valid = false;
            e.needNormal = true;
            discardTextures();
            original.call(func, args); // このフレームは普通に描く
            return;
        }
        e.valid = true;
        e.parts = RenderProfiler.partDraws - partsBefore;
        GL11.glCallList(e.list);
    }

    /** スクリプトを動かす間隔（0は毎フレーム） */
    private static long interval(Entity e) {
        double dx = e.posX - RenderManager.renderPosX, dy = e.posY - RenderManager.renderPosY,
            dz = e.posZ - RenderManager.renderPosZ;
        double d = dx * dx + dy * dy + dz * dz;
        return d < nearSq ? 0 : d < farSq ? MID_INTERVAL_NS : FAR_INTERVAL_NS;
    }

    /** 記録の途中で読み込まれたテクスチャは中身が表示リストに入って壊れているので、捨てて次に読み直させる */
    private static void discardTextures() {
        if (TEXTURES_LOADED_WHILE_RECORDING.isEmpty()) return;
        for (ResourceLocation t : TEXTURES_LOADED_WHILE_RECORDING) {
            Minecraft.getMinecraft()
                .getTextureManager()
                .deleteTexture(t);
        }
        TEXTURES_LOADED_WHILE_RECORDING.clear();
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        frame++;
        frameNanos = System.nanoTime();
        if ((frame & 1023) == 0) sweep(false);
    }

    /** ワールドを閉じたら、記録をすべて消す（前のワールドの車両を持ち続けないように） */
    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world != null && event.world.isRemote && !ENTRIES.isEmpty()) sweep(true);
    }

    /** しばらく描いていない物の記録を消す（表示リストは描画スレッドで消す必要がある） */
    private static void sweep(boolean all) {
        int removed = 0;
        for (java.util.Iterator<Map.Entry<Entity, State>> it = ENTRIES.entrySet()
            .iterator(); it.hasNext();) {
            Map.Entry<Entity, State> me = it.next();
            State st = me.getValue();
            if (all || me.getKey().isDead || frame - st.usedFrame > 2048) {
                for (Entry e : st.slots.values()) {
                    if (e.list != 0) GL11.glDeleteLists(e.list, 1);
                    removed++;
                }
                it.remove();
            }
        }
        if (removed > 0) ProjectXenon.LOG.debug("[script_replay] Freed {} recorded render list(s)", removed);
    }
}
