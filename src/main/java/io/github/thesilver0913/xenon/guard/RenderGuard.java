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
import jp.ngt.ngtlib.renderer.NGTTessellator;

/**
 * C1：描画スクリプト（render・onRightClickなど）で例外が出ても、ゲームを落とさない。
 * <p>
 * 元のRTMは、描画スクリプトの例外をRuntimeExceptionにしてそのまま投げるので、クラッシュレポート
 * 「Rendering entity」などでゲームが落ちる。ここでは例外を受け止めてそのモデルの描画をしばらく止め、
 * 3回続けて失敗したら止めたままにする。ログにはモデルごとに最初の1回だけ詳しく出し、チャットでも1回知らせる。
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
        long suspendedUntil;
        boolean disabled;
    }

    /** 描画は描画スレッドだけで行われるが、念のため同期する */
    private static final Map<Object, State> STATES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Set<String> CHAT_SENT = Collections.synchronizedSet(new HashSet<>());
    static final ConcurrentLinkedQueue<String> CHAT_QUEUE = new ConcurrentLinkedQueue<>();

    private static volatile boolean glFixPending;
    private static int baseModelviewDepth = -1;
    private static int baseProjectionDepth = -1;
    private static int baseAttribDepth = -1;

    private RenderGuard() {}

    /** このレンダラーのスクリプトを今は呼ばないほうがよいか */
    public static boolean isSuspended(Object renderer) {
        if (STATES.isEmpty()) return false;
        State s = STATES.get(renderer);
        if (s == null) return false;
        return s.disabled || System.nanoTime() < s.suspendedUntil;
    }

    /** スクリプトの例外を受け止めたときに呼ぶ */
    public static void onError(Object renderer, String modelName, String func, RuntimeException e) {
        // 描きかけのTessellatorを閉じる（そのままだと次の描画で「Already tesselating!」になって落ちる）
        closeTessellators();
        if ("render".equals(func)) glFixPending = true;

        State s;
        synchronized (STATES) {
            s = STATES.computeIfAbsent(renderer, k -> new State());
        }
        s.failures++;
        if (s.failures >= MAX_FAILURES) {
            s.disabled = true;
        } else {
            s.suspendedUntil = System.nanoTime() + SUSPEND_NANOS;
        }

        if (s.failures == 1) {
            ProjectXenon.LOG.error(
                "[render_guard] Script function '{}' of model {} failed; its rendering is paused for 10 s. Cause: {}",
                func,
                modelName,
                LoadGuard.rootMessage(e),
                e);
        } else if (s.disabled) {
            ProjectXenon.LOG.error(
                "[render_guard] Script function '{}' of model {} failed {} times; it stays stopped until restart. Cause: {}",
                func,
                modelName,
                s.failures,
                LoadGuard.rootMessage(e));
        } else {
            ProjectXenon.LOG.warn(
                "[render_guard] Script function '{}' of model {} failed again ({}). Cause: {}",
                func,
                modelName,
                s.failures,
                LoadGuard.rootMessage(e));
        }
        if (CHAT_SENT.add(modelName)) CHAT_QUEUE.add(modelName);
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
            ProjectXenon.LOG.info("[render_guard] Restored {} OpenGL stack level(s) left by a failed script", popped);
        }
    }
}
