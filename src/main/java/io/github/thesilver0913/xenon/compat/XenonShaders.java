package io.github.thesilver0913.xenon.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import io.github.thesilver0913.xenon.ProjectXenon;
import jp.ngt.ngtlib.util.NGTUtilClient;

/**
 * シェーダーパックを使っているかの判定。描画を変える機能は、シェーダーを使っている間は元の処理に任せる。
 * <p>
 * KaizPatchXの {@link NGTUtilClient#usingShader()} は、昔のShadersMod（ShadersModCore）が入っているかを見るだけで、
 * OptiFineのシェーダーは見分けない。ここではそれに加えて、OptiFineのシェーダーパックが読み込まれているか
 * （Shaders.shaderPackLoaded）を見る。OptiFineの版によってクラスの場所が違うので、知っている場所を順に探す。
 * Angelica（Irisの移植）のシェーダーは、Irisの公開API（IrisApi.getInstance().isShaderPackInUse()）で見る。
 * 見つからなければ（OptiFineやAngelicaがない、場所が違う）、その分は「使っていない」とする。
 */
public final class XenonShaders {

    /** OptiFineの Shaders クラスの場所（1.7.10〜1.12 の shadersmod.client、1.12以降の net.optifine.shaders） */
    private static final String[] OPTIFINE_SHADERS = { "shadersmod.client.Shaders", "net.optifine.shaders.Shaders" };

    private static volatile boolean resolved;
    private static MethodHandle optifinePackLoaded;
    /** Irisの公開API（Angelicaに入っている） */
    private static final String IRIS_API = "net.irisshaders.iris.api.v0.IrisApi";
    private static MethodHandle irisGetInstance, irisInUse;
    private static Object irisApi;

    private XenonShaders() {}

    /** シェーダーパックを使っているか（描画スレッドから毎フレーム呼ばれる） */
    public static boolean active() {
        if (NGTUtilClient.usingShader()) return true;
        if (!resolved) resolve();
        MethodHandle h = optifinePackLoaded;
        if (h != null) {
            try {
                if ((boolean) h.invokeExact()) return true;
            } catch (Throwable t) {
                optifinePackLoaded = null;
                ProjectXenon.LOG.warn("[shaders] Could not read OptiFine's shader state; treating shaders as off", t);
            }
        }
        return irisActive();
    }

    private static boolean irisActive() {
        if (irisInUse == null) return false;
        try {
            Object api = irisApi;
            if (api == null) {
                api = irisGetInstance.invoke();
                if (api == null) return false; // まだ用意されていない
                irisApi = api;
            }
            return (boolean) irisInUse.invoke(api);
        } catch (Throwable t) {
            irisInUse = null;
            ProjectXenon.LOG
                .warn("[shaders] Could not read Angelica's (Iris) shader state; treating shaders as off", t);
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
        try {
            Class<?> c = Class.forName(IRIS_API, false, XenonShaders.class.getClassLoader());
            irisGetInstance = MethodHandles.publicLookup()
                .findStatic(c, "getInstance", MethodType.methodType(c));
            irisInUse = MethodHandles.publicLookup()
                .findVirtual(c, "isShaderPackInUse", MethodType.methodType(boolean.class));
            ProjectXenon.LOG.info(
                "[shaders] Iris API found (Angelica); rendering features step aside while a shader pack is in use");
        } catch (ClassNotFoundException | NoClassDefFoundError ignored) {
            // Angelicaがない
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            irisGetInstance = irisInUse = null;
            ProjectXenon.LOG.warn("[shaders] Found the Iris API but could not read its shader state", e);
        }
        resolved = true;
    }
}
