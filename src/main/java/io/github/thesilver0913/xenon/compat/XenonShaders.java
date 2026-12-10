package io.github.thesilver0913.xenon.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;

import io.github.thesilver0913.xenon.ProjectXenon;
import jp.ngt.ngtlib.util.NGTUtilClient;

/**
 * シェーダーパックを使っているかの判定。描画を変える機能は、シェーダーを使っている間は元の処理に任せる。
 * <p>
 * KaizPatchXの {@link NGTUtilClient#usingShader()} は、昔のShadersMod（ShadersModCore）が入っているかを見るだけで、
 * OptiFineのシェーダーは見分けない。ここではそれに加えて、OptiFineのシェーダーパックが読み込まれているか
 * （Shaders.shaderPackLoaded）を見る。OptiFineの版によってクラスの場所が違うので、知っている場所を順に探す。
 * 見つからなければ（OptiFineがない、場所が違う）、その分は「使っていない」とする。
 */
public final class XenonShaders {

    /** OptiFineの Shaders クラスの場所（1.7.10〜1.12 の shadersmod.client、1.12以降の net.optifine.shaders） */
    private static final String[] OPTIFINE_SHADERS = { "shadersmod.client.Shaders", "net.optifine.shaders.Shaders" };

    private static volatile boolean resolved;
    private static MethodHandle optifinePackLoaded;

    private XenonShaders() {}

    /** シェーダーパックを使っているか（描画スレッドから毎フレーム呼ばれる） */
    public static boolean active() {
        if (NGTUtilClient.usingShader()) return true;
        if (!resolved) resolve();
        MethodHandle h = optifinePackLoaded;
        if (h == null) return false;
        try {
            return (boolean) h.invokeExact();
        } catch (Throwable t) {
            optifinePackLoaded = null;
            ProjectXenon.LOG.warn("[shaders] Could not read OptiFine's shader state; treating shaders as off", t);
            return false;
        }
    }

    private static synchronized void resolve() {
        if (resolved) return;
        for (String name : OPTIFINE_SHADERS) {
            try {
                Class<?> c = Class.forName(name, false, XenonShaders.class.getClassLoader());
                optifinePackLoaded = MethodHandles.publicLookup()
                    .findStaticGetter(c, "shaderPackLoaded", boolean.class);
                ProjectXenon.LOG.info(
                    "[shaders] OptiFine shaders found ({}); rendering features step aside while a shader pack is loaded",
                    name);
                break;
            } catch (ClassNotFoundException | NoClassDefFoundError ignored) {
                // この場所にはない
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                ProjectXenon.LOG.warn("[shaders] Found {} but could not read its shader state", name, e);
            }
        }
        resolved = true;
    }
}
