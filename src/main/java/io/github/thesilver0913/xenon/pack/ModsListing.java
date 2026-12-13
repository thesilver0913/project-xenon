package io.github.thesilver0913.xenon.pack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import jp.ngt.ngtlib.io.FileMatcher;
import jp.ngt.ngtlib.io.FileType;
import jp.ngt.ngtlib.io.NGTFileLoader;
import jp.ngt.ngtlib.io.NGTLog;
import jp.ngt.ngtlib.io.ScanResult;

/**
 * mods以下のファイルとzipの中身の一覧を、起動の間使い回す（{@code file_listing_cache}、フォークから移した。Nishi0622さん作の考え方による）。
 * <p>
 * RTMはパックの種類ごとに {@code NGTFileLoader.findFile} を呼び、そのたびにmods以下を全部たどり、zipとjarを全部開いて
 * 中の名前を並べ直していた（起動中に7回）。1回目に一覧を作って覚えておき、たどったフォルダーの更新時刻と、
 * zipとjarの大きさ・更新時刻が同じ間は、一覧に照らすだけにする。たどる順番、除くフォルダー、zipの文字コードの読み直しは元と同じ。
 * 元は、UTF-8で読めないzipを途中まで足したあとShift_JISで読み直していたので、同じファイルが2回見つかることがあった。
 * 一覧では、途中まで足した分を取り消してから読み直す（フォークと同じ）。
 */
public final class ModsListing {

    private static final String[] EXCEPT_WORD = { "lang", "block", "item", "gui" };

    private static final class Listing {

        final List<String> keys = new ArrayList<>();
        final List<File> files = new ArrayList<>();
        final List<File> watched = new ArrayList<>();
        final List<long[]> stamps = new ArrayList<>();

        void add(String key, File file) {
            keys.add(key);
            files.add(file);
        }

        void watch(File file) {
            watched.add(file);
            stamps.add(stamp(file));
        }

        boolean upToDate() {
            for (int i = 0, n = watched.size(); i < n; i++) {
                long[] now = stamp(watched.get(i));
                long[] old = stamps.get(i);
                if (now[0] != old[0] || now[1] != old[1]) return false;
            }
            return true;
        }

        void truncate(int size) {
            while (files.size() > size) {
                files.remove(files.size() - 1);
                keys.remove(keys.size() - 1);
            }
        }
    }

    private static final Map<String, Listing> LISTINGS = new HashMap<>();

    private ModsListing() {}

    private static long[] stamp(File file) {
        return new long[] { file.lastModified(), file.length() };
    }

    /** {@code NGTFileLoader.findFile(FileMatcher...)} と同じ結果を、覚えた一覧から作る */
    public static ScanResult findFile(FileMatcher... matchers) {
        ScanResult result = new ScanResult();
        for (File dir : NGTFileLoader.getModsDir()) {
            Listing listing = listing(dir);
            for (int i = 0, n = listing.files.size(); i < n; i++) {
                File file = listing.files.get(i);
                for (FileMatcher matcher : matchers) {
                    if (matcher.match(file)) result.add(listing.keys.get(i), matcher, file);
                }
            }
        }
        return result;
    }

    private static synchronized Listing listing(File dir) {
        String key = dir.getAbsolutePath();
        Listing listing = LISTINGS.get(key);
        if (listing == null || !listing.upToDate()) {
            listing = new Listing();
            listDirectory(listing, dir);
            LISTINGS.put(key, listing);
        }
        return listing;
    }

    private static boolean isExceptFolder(File folder) {
        if (folder.getAbsolutePath()
            .contains("sounds")) return false;
        String name = folder.getName();
        for (String word : EXCEPT_WORD) if (word.equals(name)) return true;
        return false;
    }

    private static void listDirectory(Listing listing, File dir) {
        listing.watch(dir);
        String[] names = dir.list();
        if (names == null || names.length == 0) return;
        for (String entryName : names) {
            File entry = new File(dir, entryName);
            if (entry.isFile()) {
                String name = entry.getName();
                if (FileType.ZIP.match(name) || FileType.JAR.match(name)) {
                    listing.watch(entry);
                    listZip(listing, entry, "");
                } else {
                    listing.add(NGTFileLoader.NO_ZIP, entry);
                }
            } else if (entry.isDirectory() && !isExceptFolder(entry)) {
                listDirectory(listing, entry);
            }
        }
    }

    private static void listZip(Listing listing, File archive, String encoding) {
        int mark = listing.files.size();
        try {
            ZipFile zip = NGTFileLoader.getArchive(archive, encoding);
            try {
                String zipPath = zip.getName();
                Enumeration<? extends ZipEntry> en = zip.entries();
                while (en.hasMoreElements()) {
                    ZipEntry ze = en.nextElement();
                    if (!ze.isDirectory()) listing.add(archive.getName(), new File(zipPath, ze.getName()));
                }
            } finally {
                zip.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
            NGTLog.debug("[NGTFL] IOException:" + archive.getName());
        } catch (IllegalArgumentException e) {
            listing.truncate(mark);
            if (encoding.isEmpty()) {
                listZip(listing, archive, "MS932");
                return;
            }
            e.printStackTrace();
            NGTLog.debug("[NGTFL] IllegalArgumentException:" + archive.getName());
        }
    }
}
