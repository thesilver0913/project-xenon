package io.github.thesilver0913.xenon.script;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.script.CompiledScript;
import javax.script.ScriptContext;
import javax.script.ScriptEngine;
import javax.script.ScriptException;

import io.github.thesilver0913.xenon.ProjectXenon;
import jdk.nashorn.api.scripting.NashornScriptEngine;
import jdk.nashorn.api.scripting.NashornScriptEngineFactory;
import jdk.nashorn.api.scripting.ScriptObjectMirror;

/**
 * A3 スクリプトの事前コンパイル。
 * <p>
 * 元のRTM（ScriptUtil.doScript）は、呼ぶたびにNashornのエンジンを作り直し、同じスクリプトでも毎回コンパイルする。
 * ここでは共有のエンジンを1つだけ作り、スクリプトは「ファイル名と本文」が同じものを1回だけコンパイルして使い回す。
 * 実行のたびに新しいグローバルを作るので、スクリプト同士の変数が混ざることはない（元と同じ）。
 * <p>
 * このクラスは jdk.nashorn を直接参照する。KaizPatchXの ScriptUtil.init() がクラスローダーの除外設定
 * （jdk.nashorn.）を済ませてから読み込むこと（MixinScriptUtil_SharedCompileが順番を守る）。
 */
public final class SharedScripts {

    /** 元の ScriptUtil.doScript と同じ起動オプション */
    private static final String[] ENGINE_ARGS = { "-doe", "--language=es6" };
    /** 元の ScriptUtil.doScript が最初に評価する1行 */
    private static final String MOZILLA_COMPAT = "load(\"nashorn:mozilla_compat.js\");";
    /** load() に渡す名前（エラーの表示に出る）と、Nashornの中の本文の場所 */
    private static final String COMPAT_NAME = "nashorn:mozilla_compat.js";
    private static final String COMPAT_RESOURCE = "jdk/nashorn/internal/runtime/resources/mozilla_compat.js";

    /**
     * 使い回すスクリプトの上限。パックのスクリプトは数百本なので普通は届かない。
     * MCTEの編集フィルター（EditFilterCustom）のように利用者が書いた本文を評価する所もあるので、
     * 際限なく増えないよう、上限を超えたら一度空にする。
     */
    private static final int CACHE_LIMIT = 4096;

    private static final Object COMPILE_LOCK = new Object();
    private static final Map<String, CompiledScript> CACHE = new ConcurrentHashMap<>();

    private static volatile NashornScriptEngine shared;
    private static volatile ClassLoader sharedLoader;
    private static volatile CompiledScript compat;
    private static volatile boolean disabled;
    private static volatile boolean loaderMismatchLogged;

    private SharedScripts() {}

    /**
     * スクリプトを評価してエンジンを返す。この仕組みを使えないときは null を返すので、呼び出し側は元の処理に戻る。
     *
     * @throws ScriptException スクリプトのエラー（元の処理と同じく、呼び出し側でRuntimeExceptionに包む）
     */
    public static ScriptEngine eval(NashornScriptEngineFactory factory, String script, String fileName)
        throws ScriptException {
        if (disabled || factory == null) return null;
        ClassLoader loader = Thread.currentThread()
            .getContextClassLoader();
        NashornScriptEngine engine;
        try {
            engine = sharedEngine(factory, loader);
        } catch (RuntimeException | LinkageError e) {
            disable("could not create the shared script engine", e);
            return null;
        }
        if (engine == null) return null; // 共有エンジンと違うクラスローダーから呼ばれた

        CompiledScript compiled = compile(engine, script, fileName);

        ScriptObjectMirror global = (ScriptObjectMirror) engine.createBindings();
        XenonScriptEngine se = new XenonScriptEngine(engine, global);
        ScriptContext ctx = se.getContext();
        se.put(ScriptEngine.FILENAME, fileName);
        compat.eval(ctx);
        compiled.eval(ctx);
        return se;
    }

    public static int cachedScriptCount() {
        return CACHE.size();
    }

    private static NashornScriptEngine sharedEngine(NashornScriptEngineFactory factory, ClassLoader loader)
        throws RuntimeException {
        NashornScriptEngine engine = shared;
        if (engine == null) {
            synchronized (COMPILE_LOCK) {
                engine = shared;
                if (engine == null) {
                    // 元の処理（factory.getScriptEngine(String...)）と同じく、呼び出したスレッドのクラスローダーを使う
                    engine = (NashornScriptEngine) factory.getScriptEngine(ENGINE_ARGS);
                    try {
                        compat = compileCompat(engine);
                    } catch (ScriptException e) {
                        throw new IllegalStateException(e);
                    }
                    sharedLoader = loader;
                    shared = engine;
                    ProjectXenon.LOG.info("[script_cache] Shared script engine created");
                }
            }
        }
        // スクリプトから見えるJavaのクラスは、エンジンを作ったときのクラスローダーで決まる。
        // 違うクラスローダーのスレッドから呼ばれたら、見え方を変えないよう元の処理に任せる
        if (loader == sharedLoader) return engine;
        if (!loaderMismatchLogged) {
            loaderMismatchLogged = true;
            ProjectXenon.LOG.info(
                "[script_cache] A script was requested from thread '{}' with a different class loader; "
                    + "RTM's original script handling is used for such calls",
                Thread.currentThread()
                    .getName());
        }
        return null;
    }

    /**
     * 互換スクリプト（mozilla_compat.js）を用意する。元は実行のたびに load() で読み込み直すので、そのつど読み込みと
     * キャッシュの照合が走る（パック全体で約2.4秒）。ここではNashornの中にある同じファイルの本文を1回だけコンパイルし、
     * 各グローバルでそれを実行する。load() と同じく、グローバルを this としてトップレベルで実行される。
     * 本文が見つからないときは、元と同じ load() の1行を使う。
     */
    private static CompiledScript compileCompat(NashornScriptEngine engine) throws ScriptException {
        String source = readCompatSource();
        if (source == null) {
            ProjectXenon.LOG.info("[script_cache] mozilla_compat.js was not found; using load() for each script");
            return engine.compile(MOZILLA_COMPAT);
        }
        engine.put(ScriptEngine.FILENAME, COMPAT_NAME);
        return engine.compile(source);
    }

    private static String readCompatSource() {
        ClassLoader cl = NashornScriptEngineFactory.class.getClassLoader();
        try (java.io.InputStream in = cl != null ? cl.getResourceAsStream(COMPAT_RESOURCE)
            : ClassLoader.getSystemResourceAsStream(COMPAT_RESOURCE)) {
            if (in == null) return null;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0;) out.write(buf, 0, n);
            return new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            return null;
        }
    }

    private static CompiledScript compile(NashornScriptEngine engine, String script, String fileName)
        throws ScriptException {
        String key = fileName + '\u0000' + script;
        CompiledScript compiled = CACHE.get(key);
        if (compiled != null) return compiled;
        synchronized (COMPILE_LOCK) {
            compiled = CACHE.get(key);
            if (compiled != null) return compiled;
            // エラーメッセージに出るファイル名を元と同じにする（コンパイル時の既定の置き場所のFILENAMEが使われる）。
            // 既定の置き場所（共有エンジン自身のグローバル）でコンパイルし、スクリプトごとにグローバルを作らない。
            // コンパイル済みスクリプトは、コンパイルしたときのグローバルを持ち続けるため（1本あたり約50KB）
            engine.put(ScriptEngine.FILENAME, fileName);
            compiled = engine.compile(script);
            if (CACHE.size() >= CACHE_LIMIT) {
                ProjectXenon.LOG.info("[script_cache] Cache reached {} scripts; clearing it", CACHE_LIMIT);
                CACHE.clear();
            }
            CACHE.put(key, compiled);
            return compiled;
        }
    }

    private static void disable(String reason, Throwable t) {
        if (!disabled) {
            disabled = true;
            ProjectXenon.LOG.warn("[script_cache] Disabled: {}. RTM's original script handling is used.", reason, t);
        }
    }
}
