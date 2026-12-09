package io.github.thesilver0913.xenon.script;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * A9b：描画スクリプトがモデルの形に触れうるかを、本文の名前から判断する。
 * <p>
 * KaizPatchXは、描画スクリプトの init() がモデルを書き換えても共有のモデルが壊れないよう、init() の前にモデルを丸ごと複製する。
 * しかしスクリプトの多くは部品の名前を登録するだけで、モデルには触れない。JavaScriptからJavaのオブジェクトの中身に届くには、
 * フィールドやメソッドの名前を書くしかないので、モデルに届く名前が本文（//include を展開したもの）に1つもなければ、
 * init() はモデルを書き換えられない。そのときは複製を省ける。
 * <p>
 * 判断は安全側に倒す：名前が1つでもあれば「触れうる」とし、従来どおり複製する。
 */
public final class ScriptModelAccess {

    /**
     * モデルの形に届く名前。ModelObject.model、モデルの部品・面・頂点・材質、それらのクラス名、
     * モデルを書き換えるActionParts、文字列から名前を作れるeval。
     */
    private static final Pattern MODEL_ACCESS = Pattern.compile(
        "\\.model\\b|\\[\\s*[\"']model[\"']\\s*\\]|getGroupObjects|groupObjects|GroupObject|\\bfaces\\b|\\bvertices\\b"
            + "|vertexNormals|faceNormal|\\bFace\\b|\\bVertex\\b|TextureCoordinate|textureCoordinates|PolygonModel|IModelNGT"
            + "|calcVertexNormals|calculateFaceNormal|smoothingAngle|getMaterials|\\bmaterials\\b|ActionParts|\\beval\\s*\\(");

    /**
     * パッケージ名 jp.ngt.ngtlib.renderer.model（importPackage でよく読み込まれる）。「.model」と取り違えないよう、判断の前に別の名前に置き換える。
     * 後ろにクラス名が続く場合（…renderer.model.GroupObject）も、クラス名のほうで判断される。
     */
    private static final Pattern MODEL_PACKAGE = Pattern.compile("ngtlib\\.renderer\\.model(?=\\s*[);.])");

    /** スクリプトのファイル名ごとの判断結果（本文はModelPackManager.getScriptがファイル名ごとに持つので、同じ名前なら同じ本文） */
    private static final Map<String, Boolean> CACHE = new ConcurrentHashMap<>();

    private ScriptModelAccess() {}

    /** モデルに触れる名前が1つもなければtrue */
    public static boolean leavesModelUntouched(String scriptText) {
        if (scriptText == null) return false;
        String text = MODEL_PACKAGE.matcher(scriptText)
            .replaceAll("ngtlib.renderer.modelpackage_");
        return !MODEL_ACCESS.matcher(text)
            .find();
    }

    public static boolean leavesModelUntouched(String rendererPath,
        java.util.function.Function<String, String> loader) {
        if (rendererPath == null) return false;
        return CACHE.computeIfAbsent(rendererPath, p -> leavesModelUntouched(loader.apply(p)));
    }
}
