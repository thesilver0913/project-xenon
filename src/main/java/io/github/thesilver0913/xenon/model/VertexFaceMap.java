package io.github.thesilver0913.xenon.model;

import java.util.HashMap;
import java.util.List;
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
