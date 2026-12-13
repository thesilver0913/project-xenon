package io.github.thesilver0913.xenon.pack;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import io.github.thesilver0913.xenon.ProjectXenon;
import jp.kaiz.kaizpatch.fixrtm.UtilsKt;

/**
 * モデルパックのzipのSHA-1を覚えておく（{@code pack_digest_cache}、フォークから移した。Nishi0622さん作の考え方による）。
 * <p>
 * KaizPatchX（fixRTM由来の処理）は、起動のたびにmods以下の全部のzipとjarを頭から読んでSHA-1を計算し、
 * モデルのキャッシュの名前に使う。これがRTMの初期化（メインスレッド）のほとんどを占める。
 * zipの大きさと更新時刻が前回と同じなら、前回のSHA-1をそのまま使う。
 * <p>
 * 覚え書きは {@code fixrtm-cache/xenon-pack-digests.txt}（消しても次の起動で作り直すだけ）。今回使った分だけを書き出す。
 */
public final class PackDigestMemo {

    private static final String FILE_NAME = "xenon-pack-digests.txt";

    private static final class Entry {

        final long size;
        final long modified;
        final String sha1;

        Entry(long size, long modified, String sha1) {
            this.size = size;
            this.modified = modified;
            this.sha1 = sha1;
        }
    }

    private static Map<String, Entry> loaded;
    private static final Map<String, Entry> USED = new ConcurrentHashMap<>();
    private static volatile boolean dirty;
    private static int hits, misses;

    private PackDigestMemo() {}

    private static File file() {
        return new File(UtilsKt.getFixCacheDir(), FILE_NAME);
    }

    private static synchronized Map<String, Entry> loaded() {
        if (loaded != null) return loaded;
        loaded = new HashMap<>();
        File f = file();
        if (!f.isFile()) return loaded;
        try (BufferedReader r = new BufferedReader(
            new InputStreamReader(Files.newInputStream(f.toPath()), StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null;) {
                String[] p = line.split("\t", 4);
                if (p.length != 4 || p[2].length() != 40) continue;
                try {
                    loaded.put(p[3], new Entry(Long.parseLong(p[0]), Long.parseLong(p[1]), p[2]));
                } catch (NumberFormatException ignored) {}
            }
        } catch (IOException | RuntimeException e) {
            loaded.clear();
        }
        return loaded;
    }

    /** zipのSHA-1。覚えていればそれを返し、streamは読まずに閉じる */
    public static String digest(File zip, InputStream stream, Supplier<String> compute) {
        String key = zip.getAbsolutePath();
        long size = zip.length();
        long modified = zip.lastModified();
        Entry known = loaded().get(key);
        Entry entry;
        if (known != null && known.size == size && known.modified == modified && size > 0) {
            entry = known;
            try {
                stream.close();
            } catch (IOException ignored) {}
            synchronized (PackDigestMemo.class) {
                ++hits;
            }
        } else {
            entry = new Entry(size, modified, compute.get());
            dirty = true;
            synchronized (PackDigestMemo.class) {
                ++misses;
            }
        }
        USED.put(key, entry);
        return entry.sha1;
    }

    /** 今回使った分を書き出す（変わったときだけ） */
    public static synchronized void save() {
        ProjectXenon.LOG.info("Pack digests: {} reused, {} computed", hits, misses);
        if (!dirty && USED.size() == loaded().size()) return;
        File f = file();
        File tmp = new File(f.getParentFile(), FILE_NAME + ".tmp");
        try {
            if (f.getParentFile() != null) f.getParentFile()
                .mkdirs();
            try (BufferedWriter w = new BufferedWriter(
                new OutputStreamWriter(Files.newOutputStream(tmp.toPath()), StandardCharsets.UTF_8))) {
                for (Map.Entry<String, Entry> e : USED.entrySet()) {
                    String path = e.getKey();
                    if (path.indexOf('\t') >= 0 || path.indexOf('\n') >= 0) continue;
                    Entry v = e.getValue();
                    w.write(v.size + "\t" + v.modified + "\t" + v.sha1 + "\t" + path + "\n");
                }
            }
            if (f.exists() && !f.delete()) throw new IOException("could not replace " + f);
            if (!tmp.renameTo(f)) throw new IOException("could not rename " + tmp);
            dirty = false;
        } catch (IOException | RuntimeException e) {
            tmp.delete();
            ProjectXenon.LOG.warn("Could not save pack digests: {}", e.toString());
        }
    }
}
