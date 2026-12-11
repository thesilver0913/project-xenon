package io.github.thesilver0913.xenon.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.config.XenonConfig;
import jp.ngt.ngtlib.util.NGTUtilClient;

/**
 * シェーダーパックを使っているかの判定。描画を変える機能は、シェーダーを使っている間は元の処理に任せる。
 * <p>
 * KaizPatchXの {@link NGTUtilClient#usingShader()} は、昔のShadersMod（ShadersModCore）が入っているかを見るだけで、
 * OptiFineのシェーダーは見分けない。ここではそれに加えて、OptiFineのシェーダーパックが読み込まれているか
 * （Shaders.shaderPackLoaded）を見る。OptiFineの版によってクラスの場所が違うので、知っている場所を順に探す。
 * Angelica（Irisの移植）のシェーダーは、Irisの公開API（IrisApi.getInstance().isShaderPackInUse()）で見る。
 * SwanSong（Beddiumと組み合わせるシェーダーMOD）は、公開API（ShaderStateInfo.isInitialized()）で見る。
 * 見つからなければ（OptiFine・Angelica・SwanSongがない、場所が違う）、その分は「使っていない」とする。
 * <p>
 * SwanSongは、いま影（太陽から見た奥行き）を描いているか（ShaderStateInfo.shadowPassActive()）も教えてくれる。
 * 車両の間引きは、影を描いている間はSwanSongの影の範囲の判定を使う（{@link #cullingAllowed()}、{@link #shadowPass()}）。
 * 半透明の段の描き直しを減らす機能は、設定で選んだときだけSwanSongのシェーダーでも働かせる（{@link #translucentSkipAllowed()}）。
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
    /** SwanSongの公開API */
    private static final String SWANSONG_API = "com.ventooth.swansong.api.ShaderStateInfo";
    private static MethodHandle swanSongLoaded, swanSongShadowPass;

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
        if (irisActive()) return true;
        return swanSongActive();
    }

    /**
     * 車両の間引き（視錐台の外の車両を描かない）をしてよいか。
     * シェーダーを使っていなければよい。SwanSongのシェーダーでもよい（影を描いている間は、
     * {@link #shadowPass()} を見て、SwanSongが渡す影の範囲の判定で省く）。
     * OptiFineとAngelicaのシェーダーでは、影の段で渡される視錐台を確かめていないので止める。
     */
    public static boolean cullingAllowed() {
        if (otherShadersActive()) return false;
        return !swanSongActive() || swanSongShadowPass != null;
    }

    /**
     * 半透明の段の描き直しを減らす機能（translucent_skip）を使ってよいか。
     * シェーダーを使っていなければよい。SwanSongのシェーダーでは、設定 translucent_skip_shaders が true のときだけよい
     * （そのときは透明度0の画素も数える判定にする）。シェーダーの下では、半透明の段でシェーダーパックが車体を描き直すことで
     * 普通の段の細かいざらつきが隠れていたため、省いた面だけ屋根の縁などにうっすら白い点が出る。
     * OptiFineとAngelicaのシェーダーでは確かめていないので止める。
     */
    public static boolean translucentSkipAllowed() {
        if (otherShadersActive()) return false;
        return !swanSongActive() || XenonConfig.get()
            .translucentSkipShaders();
    }

    /** OptiFine・Angelica・昔のShadersModのシェーダーを使っているか（SwanSongは含めない） */
    private static boolean otherShadersActive() {
        if (NGTUtilClient.usingShader()) return true;
        if (!resolved) resolve();
        MethodHandle h = optifinePackLoaded;
        if (h != null) {
            try {
                if ((boolean) h.invokeExact()) return true;
            } catch (Throwable t) {
                return true; // active() が次に呼ばれたときに記録して読まなくなる
            }
        }
        return irisActive();
    }

    /**
     * いまSwanSongのシェーダーが影（太陽から見た奥行き）を描いているか。
     * 読めなければ true（呼ぶ側は、影の段として慎重に扱う）。
     */
    public static boolean shadowPass() {
        if (!swanSongActive()) return false;
        MethodHandle s = swanSongShadowPass;
        if (s == null) return true;
        try {
            return (boolean) s.invokeExact();
        } catch (Throwable t) {
            swanSongShadowPass = null;
            ProjectXenon.LOG.warn("[shaders] Could not read SwanSong's shadow pass state; not culling vehicles", t);
            return true;
        }
    }

    /** SwanSongのシェーダーパックが読み込まれているか */
    public static boolean swanSongActive() {
        if (!resolved) resolve();
        MethodHandle h = swanSongLoaded;
        if (h == null) return false;
        try {
            return (boolean) h.invokeExact();
        } catch (Throwable t) {
            swanSongLoaded = null;
            ProjectXenon.LOG.warn("[shaders] Could not read SwanSong's shader state; treating shaders as off", t);
            return false;
        }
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
        try {
            Class<?> c = Class.forName(SWANSONG_API, false, XenonShaders.class.getClassLoader());
            MethodType bool = MethodType.methodType(boolean.class);
            swanSongLoaded = MethodHandles.publicLookup()
                .findStatic(c, "isInitialized", bool);
            try {
                swanSongShadowPass = MethodHandles.publicLookup()
                    .findStatic(c, "shadowPassActive", bool);
            } catch (ReflectiveOperationException e) {
                ProjectXenon.LOG.warn(
                    "[shaders] SwanSong has no shadowPassActive(); vehicles are not culled while its shaders are on");
            }
            ProjectXenon.LOG.info(
                "[shaders] SwanSong found; rendering features step aside while a shader pack is loaded (vehicle culling stays on, using SwanSong's shadow bounds in the shadow pass)");
        } catch (ClassNotFoundException | NoClassDefFoundError ignored) {
            // SwanSongがない
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            swanSongLoaded = swanSongShadowPass = null;
            ProjectXenon.LOG.warn("[shaders] Found SwanSong but could not read its shader state", e);
        }
        resolved = true;
    }
}
