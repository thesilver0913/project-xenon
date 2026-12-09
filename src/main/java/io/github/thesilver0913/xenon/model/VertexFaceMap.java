package io.github.thesilver0913.xenon.model;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

import jp.ngt.ngtlib.renderer.model.Face;
import jp.ngt.ngtlib.renderer.model.Vertex;

/**
 * A9：頂点法線の計算（GroupObject.calcVertexNormals）で使う「頂点→その頂点を持つ面の一覧」の表。
 * <p>
 * 元の処理は HashMap&lt;Vertex, …&gt; を使うが、Vertex.hashCode は座標を0.1刻みにした粗い値なので、
 * 細かいモデルでは同じ値の頂点が大量にでき、表の引き当てが遅くなる（段階3の計測で読み込み時間の約4割）。
 * ここでは Vertex.equals と同じ基準（座標がfloatとして等しい）を保ったまま、散らばりのよいキーで引く。
 * <p>
 * calcVertexNormals の中では computeIfAbsent と get しか使われない。継承元のHashMapの中身は使わない。
 * KaizPatchXの版が変わってほかの操作が使われたときに黙って結果が変わらないよう、キーを使う操作はすべて引き継ぎ、
 * 中身を一覧する操作（entrySetなど）は例外を投げる。
 */
@SuppressWarnings("serial")
public final class VertexFaceMap extends HashMap<Vertex, List<Face>> {

    private final HashMap<Object, List<Face>> table;

    public VertexFaceMap(int initialCapacity) {
        super(0);
        this.table = new HashMap<>(Math.max(initialCapacity, 16));
    }

    @Override
    public List<Face> get(Object key) {
        return key instanceof Vertex ? table.get(keyOf((Vertex) key)) : null;
    }

    @Override
    public boolean containsKey(Object key) {
        return key instanceof Vertex && table.containsKey(keyOf((Vertex) key));
    }

    @Override
    public List<Face> put(Vertex key, List<Face> value) {
        return table.put(keyOf(key), value);
    }

    @Override
    public List<Face> computeIfAbsent(Vertex key, Function<? super Vertex, ? extends List<Face>> mappingFunction) {
        return table.computeIfAbsent(keyOf(key), k -> mappingFunction.apply(key));
    }

    @Override
    public List<Face> getOrDefault(Object key, List<Face> defaultValue) {
        return key instanceof Vertex ? table.getOrDefault(keyOf((Vertex) key), defaultValue) : defaultValue;
    }

    @Override
    public List<Face> putIfAbsent(Vertex key, List<Face> value) {
        return table.putIfAbsent(keyOf(key), value);
    }

    @Override
    public void putAll(Map<? extends Vertex, ? extends List<Face>> m) {
        m.forEach(this::put);
    }

    @Override
    public List<Face> remove(Object key) {
        return key instanceof Vertex ? table.remove(keyOf((Vertex) key)) : null;
    }

    @Override
    public boolean remove(Object key, Object value) {
        return key instanceof Vertex && table.remove(keyOf((Vertex) key), value);
    }

    @Override
    public List<Face> replace(Vertex key, List<Face> value) {
        return table.replace(keyOf(key), value);
    }

    @Override
    public boolean replace(Vertex key, List<Face> oldValue, List<Face> newValue) {
        return table.replace(keyOf(key), oldValue, newValue);
    }

    @Override
    public List<Face> computeIfPresent(Vertex key,
        BiFunction<? super Vertex, ? super List<Face>, ? extends List<Face>> remappingFunction) {
        return table.computeIfPresent(keyOf(key), (k, v) -> remappingFunction.apply(key, v));
    }

    @Override
    public List<Face> compute(Vertex key,
        BiFunction<? super Vertex, ? super List<Face>, ? extends List<Face>> remappingFunction) {
        return table.compute(keyOf(key), (k, v) -> remappingFunction.apply(key, v));
    }

    @Override
    public List<Face> merge(Vertex key, List<Face> value,
        BiFunction<? super List<Face>, ? super List<Face>, ? extends List<Face>> remappingFunction) {
        return table.merge(keyOf(key), value, remappingFunction);
    }

    @Override
    public boolean containsValue(Object value) {
        return table.containsValue(value);
    }

    @Override
    public Set<Vertex> keySet() {
        throw unsupported();
    }

    @Override
    public Collection<List<Face>> values() {
        throw unsupported();
    }

    @Override
    public Set<Map.Entry<Vertex, List<Face>>> entrySet() {
        throw unsupported();
    }

    @Override
    public void forEach(BiConsumer<? super Vertex, ? super List<Face>> action) {
        throw unsupported();
    }

    @Override
    public void replaceAll(BiFunction<? super Vertex, ? super List<Face>, ? extends List<Face>> function) {
        throw unsupported();
    }

    @Override
    public Object clone() {
        throw unsupported();
    }

    @Override
    public String toString() {
        return "VertexFaceMap(size=" + table.size() + ")";
    }

    private static UnsupportedOperationException unsupported() {
        return new UnsupportedOperationException(
            "VertexFaceMap supports key lookups only (Project Xenon fast_normals). "
                + "Turn off fast_normals in config/projectxenon.cfg if this happens.");
    }

    @Override
    public int size() {
        return table.size();
    }

    @Override
    public boolean isEmpty() {
        return table.isEmpty();
    }

    @Override
    public void clear() {
        table.clear();
    }

    /**
     * Vertex.equals は x・y・z をfloatの == で比べる。これと同じ等しさになるキーを作る。
     * -0.0 と 0.0 は等しいので揃える。NaNはどれとも等しくない（同じ頂点どうしだけが等しい）ので、頂点そのものをキーにする。
     */
    private static Object keyOf(Vertex v) {
        float x = v.getX(), y = v.getY(), z = v.getZ();
        if (x != x || y != y || z != z) {
            return new IdentityKey(v);
        }
        return new Key(bits(x), bits(y), bits(z));
    }

    private static int bits(float f) {
        return f == 0.0F ? 0 : Float.floatToIntBits(f);
    }

    private static final class Key {

        private final int x, y, z;
        private final int hash;

        Key(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
            int h = x;
            h = h * 0x9E3779B1 + y;
            h = h * 0x9E3779B1 + z;
            this.hash = h ^ (h >>> 15);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Key)) return false;
            Key k = (Key) o;
            return x == k.x && y == k.y && z == k.z;
        }
    }

    private static final class IdentityKey {

        private final Vertex vertex;

        IdentityKey(Vertex vertex) {
            this.vertex = vertex;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(vertex);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof IdentityKey && ((IdentityKey) o).vertex == vertex;
        }
    }
}
