package io.github.thesilver0913.xenon.pack;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import net.minecraft.util.ResourceLocation;

import jp.ngt.ngtlib.io.NGTFileLoader;

/**
 * zipの中のファイルを、毎回zipの中身を頭から見ずに探す（{@code archive_index}・{@code sound_zip_index}、
 * フォークから移した。Nishi0622さん作の考え方による）。
 * <p>
 * {@code NGTFileLoader.getStreamFromArchive} は、パックのファイルを1つ読むたびに、zipを開いて中身を頭から順に見て、
 * 名前（フォルダーを除いた部分）が同じ最初のファイルを探していた。zipごとに「名前 → 中のパス」の表を1回だけ作って引く。
 * <p>
 * RTMの音の読み込み（{@code RTMResourceManager}）は、音を1つ読むたびに音のzipを開いて中身を全部見て、
 * 求める場所に名前が含まれる最後のファイルを使っていた。zipごとに中のファイルの並びを1回だけ覚え、
 * 求める場所ごとの答えも覚える。どちらも、zipの大きさか更新時刻が変われば作り直す。比べ方と選び方は元と同じ。
 */
public final class ArchiveIndex {

    private static final class Index {

        final long size;
        final long modified;
        /** 名前 → 最初に出てくる中のパス */
        final Map<String, String> firstByName;
        /** フォルダーでないものの {中のパス, 名前}（並びは元と同じ） */
        final List<String[]> entries;
        /** 求める場所 → 最後に当てはまる中のパス（なければ空文字） */
        final Map<String, String> lastByResource = new ConcurrentHashMap<>();

        Index(long size, long modified, Map<String, String> firstByName, List<String[]> entries) {
            this.size = size;
            this.modified = modified;
            this.firstByName = firstByName;
            this.entries = entries;
        }
    }

    private static final Map<String, Index> INDEX = new ConcurrentHashMap<>();

    /** 名前の文字コードが合わず表を作れないzip（{大きさ, 更新時刻}）。元の処理に任せる */
    private static final Map<String, long[]> UNREADABLE = new ConcurrentHashMap<>();

    private ArchiveIndex() {}

    /** zipを開いて表を作る。名前の文字コードが合わなければ IllegalArgumentException（元と同じ所で投げる） */
    private static Index index(String key, File archive, ZipFile zip) {
        long size = archive.length();
        long modified = archive.lastModified();
        Index index = INDEX.get(key);
        if (index != null && index.size == size && index.modified == modified) return index;
        Map<String, String> first = new HashMap<>();
        List<String[]> entries = new java.util.ArrayList<>();
        String zipPath = zip.getName();
        Enumeration<? extends ZipEntry> en = zip.entries();
        while (en.hasMoreElements()) {
            ZipEntry ze = en.nextElement();
            if (ze.isDirectory()) continue;
            String name = new File(zipPath, ze.getName()).getName();
            first.putIfAbsent(name, ze.getName());
            entries.add(new String[] { ze.getName(), name });
        }
        index = new Index(size, modified, first, entries);
        INDEX.put(key, index);
        return index;
    }

    /**
     * {@code NGTFileLoader.getStreamFromArchive} と同じ結果。表を作れないzip（名前がUTF-8で読めない）なら null を返し、
     * 元の処理に任せる（元は見つかった所で探すのをやめるので、読めない名前より前のファイルは読める）
     */
    public static InputStream streamFromArchive(File file, String suffix) throws IOException {
        String zipPath = NGTFileLoader.getArchivePath(file.getAbsolutePath(), suffix);
        File archive = new File(zipPath);
        long[] bad = UNREADABLE.get(zipPath);
        if (bad != null && bad[0] == archive.length() && bad[1] == archive.lastModified()) return null;
        ZipFile zip = NGTFileLoader.getArchive(archive, "");
        if (zip == null) return null;
        Index index;
        try {
            index = index("a:" + zipPath, archive, zip);
        } catch (IllegalArgumentException e) {
            zip.close();
            UNREADABLE.put(zipPath, new long[] { archive.length(), archive.lastModified() });
            return null;
        }
        String entryName = index.firstByName.get(file.getName());
        ZipEntry ze = entryName == null ? null : zip.getEntry(entryName);
        if (ze != null) return new BufferedInputStream(zip.getInputStream(ze));
        zip.close();
        throw new FileNotFoundException("On get stream : " + file.getName());
    }

    /** {@code RTMResourceManager.getInputStreamFromZip} と同じ結果 */
    public static InputStream streamFromSoundZip(String zipPath, ResourceLocation location,
        java.nio.charset.Charset charset) throws IOException {
        ZipFile zip = new ZipFile(zipPath, charset);
        Index index = index("s:" + charset.name() + ":" + zipPath, new File(zipPath), zip);
        String path = location.getResourcePath();
        String entryName = index.lastByResource.get(path);
        if (entryName == null) {
            entryName = "";
            for (String[] e : index.entries) if (path.contains(e[1])) entryName = e[0];
            index.lastByResource.put(path, entryName);
        }
        ZipEntry ze = entryName.isEmpty() ? null : zip.getEntry(entryName);
        return ze == null ? null : zip.getInputStream(ze);
    }
}
