package io.github.thesilver0913.xenon.guard;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import io.github.thesilver0913.xenon.ProjectXenon;

/**
 * C1：パックのモデルが1つ読み込めなくても、ゲーム全体を落とさない。
 * <p>
 * RTMは、モデルの登録（スクリプトの準備を含む）で例外が出ると、起動そのものを止める。本番では、パックのスクリプトが
 * 別のMODのクラスを参照していて、そのMODがないだけで起動できなくなった（2023年に6回）。ここでは失敗したモデルだけを
 * 飛ばし、ログに原因を出し、ワールドに入ったときにチャットで1回知らせる。飛ばしたモデルは「パックにない」のと同じ扱いになる。
 */
public final class LoadGuard {

    /** 飛ばしたモデル（パック名とファイル名） */
    private static final List<String> FAILED = Collections.synchronizedList(new ArrayList<>());

    private LoadGuard() {}

    public static void recordFailure(File file, Throwable cause) {
        String name = describe(file);
        FAILED.add(name);
        ProjectXenon.LOG.error(
            "[load_guard] Could not load model {}; it is skipped and the game keeps loading. Cause: {}",
            name,
            rootMessage(cause),
            cause);
    }

    public static List<String> failures() {
        synchronized (FAILED) {
            return new ArrayList<>(FAILED);
        }
    }

    /** 「パック名/ファイル名」。パックの中でなければファイル名だけ（ログやチャットに利用者のフォルダ名を出さない） */
    static String describe(File file) {
        if (file == null) return "(unknown)";
        String path = file.getPath()
            .replace('\\', '/');
        String fileName = file.getName();
        int zip = Math.max(
            path.toLowerCase()
                .lastIndexOf(".zip/"),
            path.toLowerCase()
                .lastIndexOf(".jar/"));
        if (zip >= 0) {
            String pack = path.substring(path.lastIndexOf('/', zip) + 1, zip + 4);
            return pack + "/" + fileName;
        }
        return fileName;
    }

    static String rootMessage(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        String msg = root.getMessage();
        return root.getClass()
            .getSimpleName() + (msg == null ? "" : ": " + msg);
    }
}
