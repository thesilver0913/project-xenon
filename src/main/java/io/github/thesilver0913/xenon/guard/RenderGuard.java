package io.github.thesilver0913.xenon.guard;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.replay.ScriptReplay;
import jp.ngt.ngtlib.renderer.NGTTessellator;

/**
 * C1：描画スクリプト（render・onRightClickなど）で例外が出ても、ゲームを落とさない。
 * <p>
 * 元のRTMは、描画スクリプトやレールの描画の例外をRuntimeExceptionにしてそのまま投げるので、クラッシュレポート
 * 「Rendering entity」などでゲームが落ちる。ここでは例外を受け止めて、失敗した物（車両1両やレール1本。
 * 物がないGUIの描画ではレンダラー）の描画をしばらく止め、3回失敗したら止めたままにする。
 * レンダラーはモデルごとに1つで、同じモデルの物すべてで共有されるので、物ごとに止めないと、
 * 壊れたレール1本のために同じ種類のレールがすべて消えてしまう。
 * ログはモデルごとに最初の1回だけ詳しく出し、そのあとは1行ずつ、モデルごとに最大10行まで。チャットはモデルごとに1回。
 * <p>
 * スクリプトが途中で止まると、OpenGLの行列や属性のスタック、描きかけのTessellatorが残ることがある。
 * Tessellatorはその場で閉じ、スタックはそのフレームの終わりに、エラーのないフレームで測った深さまで戻す
 * （毎回の描画でOpenGLに深さを問い合わせると、ドライバーによっては待ちが発生して重くなるため、問い合わせはエラーのあったフレームだけ）。
 */
public final class RenderGuard {

    /** 最初の失敗のあと、描画を止めておく時間 */
    private static final long SUSPEND_NANOS = TimeUnit.SECONDS.toNanos(10);
    /** この回数失敗したら止めたままにする */
    private static final int MAX_FAILURES = 3;

    private static final class State {

        int failures;
        /** 更新する側と別のスレッド（シングルプレイのサーバーとクライアント）から読まれるので volatile */
        volatile long suspendedUntil;
        volatile boolean disabled;
    }

    /** 描画は描画スレッドだけで行われるが、念のため同期する */
    /** 一度でも失敗が記録されたか（表に入れたあとで立てるので、これが立っていれば表を引くと必ず見つかる） */
    private static volatile boolean anyFailure;
    private static final Map<Object, State> STATES = Collections.synchronizedMap(new WeakHashMap<>());
    /** モデルごとの1行のログの上限 */
    private static final int MAX_LOG_LINES = 10;
    private static final Map<String, Integer> LOG_LINES = Collections.synchronizedMap(new java.util.HashMap<>());
    private static final Set<String> CHAT_SENT = Collections.synchronizedSet(new HashSet<>());
    static final ConcurrentLinkedQueue<String> CHAT_QUEUE = new ConcurrentLinkedQueue<>();

    private static volatile boolean glFixPending;
    private static int baseModelviewDepth = -1;
    private static int baseProjectionDepth = -1;
    private static int baseAttribDepth = -1;

    private RenderGuard() {}

    /** この物（またはレンダラー）の描画を今は止めておくか */
    public static boolean isSuspended(Object key) {
        // 止めた物が1つもない間（ほとんどの時間）は、ロックのある表を引かずに済ませる（物の数だけ毎回呼ばれる）
        if (key == null || !anyFailure) return false;
        State s = STATES.get(key);
        if (s == null) return false;
        return s.disabled || System.nanoTime() < s.suspendedUntil;
    }

    /**
     * 描画の例外を受け止めたときに呼ぶ。
     *
     * @param key     止める単位（車両・レールなどの物。なければレンダラー）
     * @param what    失敗した処理の名前（ログ用）
     * @param drawing 描画の途中だったか（OpenGLの後始末が要るか）
     */
    public static void onError(Object key, String modelName, String what, boolean drawing, RuntimeException e) {
        // B1の記録の途中なら、途中までの記録は使わない
        if (ScriptReplay.recording) ScriptReplay.dirty = true;
        if (drawing) {
            // 描きかけのTessellatorを閉じる（そのままだと次の描画で「Already tesselating!」になって落ちる）
            closeTessellators();
            glFixPending = true;
        }

        State s;
        synchronized (STATES) {
            s = STATES.computeIfAbsent(key, k -> new State());
        }
        anyFailure = true;
        s.failures++;
        if (s.failures >= MAX_FAILURES) {
            s.disabled = true;
        } else {
            s.suspendedUntil = System.nanoTime() + SUSPEND_NANOS;
        }

        String target = describe(key);
        boolean firstForModel = CHAT_SENT.add(modelName);
        if (firstForModel) {
            CHAT_QUEUE.add(modelName);
            ProjectXenon.LOG.error(
                "[render_guard] '{}' of model {} failed for {}; its rendering is paused for 10 s "
                    + "and stopped after {} failures. Cause: {}",
                what,
                modelName,
                target,
                MAX_FAILURES,
                LoadGuard.rootMessage(e),
                e);
            return;
        }
        int lines = LOG_LINES.merge(modelName, 1, Integer::sum);
        if (lines <= MAX_LOG_LINES) {
            ProjectXenon.LOG.warn(
                "[render_guard] '{}' of model {} failed for {} ({}{}). Cause: {}{}",
                what,
                modelName,
                target,
                s.failures,
                s.disabled ? ", stopped until restart" : "",
                LoadGuard.rootMessage(e),
                lines == MAX_LOG_LINES ? " (further failures of this model are not logged)" : "");
        }
    }

    /** ログ用の物の説明（種類と座標） */
    private static String describe(Object key) {
        if (key instanceof net.minecraft.tileentity.TileEntity) {
            net.minecraft.tileentity.TileEntity te = (net.minecraft.tileentity.TileEntity) key;
            return te.getClass()
                .getSimpleName() + " at "
                + te.xCoord
                + ","
                + te.yCoord
                + ","
                + te.zCoord;
        }
        if (key instanceof net.minecraft.entity.Entity) {
            net.minecraft.entity.Entity en = (net.minecraft.entity.Entity) key;
            return en.getClass()
                .getSimpleName() + " at "
                + (int) Math.floor(en.posX)
                + ","
                + (int) Math.floor(en.posY)
                + ","
                + (int) Math.floor(en.posZ);
        }
        return "GUI";
    }

    private static void closeTessellators() {
        try {
            NGTTessellator.instance.draw();
        } catch (RuntimeException ignored) {
            // 描きかけでなければ「Not tesselating!」が出るだけ
        }
        try {
            Tessellator.instance.draw();
        } catch (RuntimeException ignored) {}
    }

    /**
     * フレームの終わりに呼ぶ。エラーのないフレームでスタックの深さを1回だけ測っておき、
     * エラーのあったフレームでは、その深さまで戻す。
     */
    public static void onFrameEnd() {
        if (!glFixPending) {
            if (baseModelviewDepth < 0) {
                baseModelviewDepth = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
                baseProjectionDepth = GL11.glGetInteger(GL11.GL_PROJECTION_STACK_DEPTH);
                baseAttribDepth = GL11.glGetInteger(GL11.GL_ATTRIB_STACK_DEPTH);
            }
            return;
        }
        glFixPending = false;
        if (baseModelviewDepth < 0) return; // まだ測れていない
        int popped = 0;
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        for (int d = GL11.glGetInteger(GL11.GL_PROJECTION_STACK_DEPTH); d > baseProjectionDepth; d--, popped++)
            GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        for (int d = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH); d > baseModelviewDepth; d--, popped++)
            GL11.glPopMatrix();
        for (int d = GL11.glGetInteger(GL11.GL_ATTRIB_STACK_DEPTH); d > baseAttribDepth; d--, popped++)
            GL11.glPopAttrib();
        if (popped > 0) {
            ProjectXenon.LOG.info("[render_guard] Restored {} OpenGL stack level(s) left by a failed render", popped);
        }
    }
}
