package io.github.thesilver0913.xenon.script;

import java.io.Reader;
import java.lang.reflect.Proxy;

import javax.script.AbstractScriptEngine;
import javax.script.Bindings;
import javax.script.Invocable;
import javax.script.ScriptContext;
import javax.script.ScriptEngineFactory;
import javax.script.ScriptException;
import javax.script.SimpleScriptContext;

import jdk.nashorn.api.scripting.NashornException;
import jdk.nashorn.api.scripting.NashornScriptEngine;
import jdk.nashorn.api.scripting.ScriptObjectMirror;

/**
 * スクリプト1本ぶんのエンジン（A3）。
 * <p>
 * 元のRTMはスクリプトごとにNashornのエンジンを1つ作る。本MODでは共有のエンジンを1つだけ作り、
 * スクリプトごとには「グローバル」（変数や関数の置き場所）だけを新しく作る。
 * このクラスはそのグローバルを既定の置き場所として持ち、呼び出し側（PartsRendererなど）からは
 * 今までどおり独立したエンジンに見えるようにする。
 * <p>
 * Invocableの呼び出しは、Nashorn本体（NashornScriptEngine.invokeFunction）と同じように
 * スクリプトのエラーをScriptExceptionに包んで投げる。
 */
public final class XenonScriptEngine extends AbstractScriptEngine implements Invocable {

    private final NashornScriptEngine shared;
    private final ScriptObjectMirror global;

    XenonScriptEngine(NashornScriptEngine shared, ScriptObjectMirror global) {
        this.shared = shared;
        this.global = global;
        SimpleScriptContext ctx = new SimpleScriptContext();
        ctx.setBindings(global, ScriptContext.ENGINE_SCOPE);
        setContext(ctx);
    }

    @Override
    public Object eval(String script, ScriptContext ctx) throws ScriptException {
        return shared.eval(script, ctx);
    }

    @Override
    public Object eval(Reader reader, ScriptContext ctx) throws ScriptException {
        return shared.eval(reader, ctx);
    }

    @Override
    public Bindings createBindings() {
        return shared.createBindings();
    }

    @Override
    public ScriptEngineFactory getFactory() {
        return shared.getFactory();
    }

    @Override
    public Object invokeFunction(String name, Object... args) throws ScriptException, NoSuchMethodException {
        return invokeOn(currentGlobal(), name, args);
    }

    @Override
    public Object invokeMethod(Object thiz, String name, Object... args) throws ScriptException, NoSuchMethodException {
        if (!(thiz instanceof ScriptObjectMirror)) {
            throw new IllegalArgumentException("thiz is not a script object");
        }
        return invokeOn((ScriptObjectMirror) thiz, name, args);
    }

    @Override
    public <T> T getInterface(Class<T> clazz) {
        return makeInterface(null, clazz);
    }

    @Override
    public <T> T getInterface(Object thiz, Class<T> clazz) {
        if (!(thiz instanceof ScriptObjectMirror)) {
            throw new IllegalArgumentException("thiz is not a script object");
        }
        return makeInterface((ScriptObjectMirror) thiz, clazz);
    }

    @Override
    public String toString() {
        return "XenonScriptEngine(shared Nashorn)";
    }

    /** 既定の置き場所が差し替えられていれば、そちらを使う（AbstractScriptEngine.setContextへの対応） */
    private ScriptObjectMirror currentGlobal() {
        Bindings bindings = getContext().getBindings(ScriptContext.ENGINE_SCOPE);
        return bindings instanceof ScriptObjectMirror ? (ScriptObjectMirror) bindings : global;
    }

    private static Object invokeOn(ScriptObjectMirror self, String name, Object[] args)
        throws ScriptException, NoSuchMethodException {
        Object member = self.getMember(name);
        if (!(member instanceof ScriptObjectMirror) || !((ScriptObjectMirror) member).isFunction()) {
            throw new NoSuchMethodException("No such function " + name);
        }
        try {
            return self.callMember(name, args);
        } catch (NashornException e) {
            ScriptException se = new ScriptException(
                e.getMessage(),
                e.getFileName(),
                e.getLineNumber(),
                e.getColumnNumber());
            se.initCause(e);
            throw se;
        }
    }

    private <T> T makeInterface(ScriptObjectMirror thiz, Class<T> clazz) {
        if (clazz == null || !clazz.isInterface()) {
            throw new IllegalArgumentException("interface Class expected");
        }
        ScriptObjectMirror self = thiz != null ? thiz : currentGlobal();
        for (java.lang.reflect.Method m : clazz.getMethods()) {
            Object member = self.getMember(m.getName());
            if (!(member instanceof ScriptObjectMirror) || !((ScriptObjectMirror) member).isFunction()) {
                return null; // Nashorn本体と同じく、足りない関数があればnull
            }
        }
        Object proxy = Proxy.newProxyInstance(clazz.getClassLoader(), new Class<?>[] { clazz }, (p, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return method.invoke(self, args);
            }
            return invokeOn(self, method.getName(), args != null ? args : new Object[0]);
        });
        return clazz.cast(proxy);
    }
}
