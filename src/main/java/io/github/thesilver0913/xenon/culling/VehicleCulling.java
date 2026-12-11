package io.github.thesilver0913.xenon.culling;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.renderer.culling.ClippingHelper;
import net.minecraft.client.renderer.culling.ClippingHelperImpl;
import net.minecraft.client.renderer.culling.Frustrum;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.AxisAlignedBB;

import io.github.thesilver0913.xenon.ProjectXenon;
import io.github.thesilver0913.xenon.compat.XenonShaders;
import jp.ngt.ngtlib.renderer.model.Face;
import jp.ngt.ngtlib.renderer.model.GroupObject;
import jp.ngt.ngtlib.renderer.model.IModelNGT;
import jp.ngt.ngtlib.renderer.model.Vertex;
import jp.ngt.rtm.modelpack.cfg.VehicleBaseConfig;
import jp.ngt.rtm.render.ModelObject;

/**
 * 視界（視錐台）の外にある車両と台車を描かない。
 * <p>
 * RTMの車両と台車は ignoreFrustumCheck を立てていて、Minecraftの視錐台の判定を通らない（当たり判定の箱が車体より小さいため）。
 * そのため、カメラの後ろや横の車両も、描画距離の中にあれば毎フレーム描いている。CrossTieはここを省いていたが、
 * 本番はCrossTieを使っていないので、本MODで行う。
 * <p>
 * 判定には、そのときMinecraftが世界を描くのに使っている視錐台（RenderGlobal.renderEntities に渡されるもの）をそのまま使う。
 * 車両は「モデルのすべての頂点を含む、モデルの軸に沿った箱」を、描画と同じ向き（ヨー・ピッチ・ロール）に回した箱で判定する。
 * 灯火が点いているときだけ、光の効果（ヘッドライトの円錐など）の届く範囲を箱に足す。
 * 箱の各面には、描画スクリプトの中で部品が動く分（扉・パンタグラフなど）の余裕を足す。
 * 回した箱は、視錐台の6つの面それぞれと「箱の中でいちばん面の内側寄りの点」で比べるので、斜めを向いた長い車両でも箱が膨らまない。
 * 視錐台が分からないとき（世界の描画の外から呼ばれた）、モデルがまだ読み込まれていないときは省かない。
 * シェーダーを使っているときは、{@link XenonShaders#cullingAllowed()} が許すとき（SwanSong）だけ省く。
 * SwanSongが影を描いている間は、SwanSongが渡す視錐台（影の範囲の判定 ClippingHelperShadow が入ったもの）に
 * 箱を渡して判定する。この判定は、カメラに映る場所に影を落とすかで見るので、カメラの外でも影が映る車両は描く。
 * 影の段なのに見慣れない視錐台が来たら（SwanSongの作りが変わったなど）、省かない。
 */
public final class VehicleCulling {

    /** 光の効果（ヘッドライトの円錐）の長さ。RenderVehicleBase.renderLightEffect の値 */
    private static final float LIGHT_LENGTH = 16.0F;
    /** 描画スクリプトで部品が動く分などの余裕（箱の各面に足す） */
    private static final float MARGIN = 4.0F;

    /** RenderGlobal.renderEntities の間だけ設定される（描画スレッドだけで使う） */
    public static ICamera camera;

    /** 車両の形（モデルセットごと）と台車の箱（台車のモデルごと） */
    private static final Map<Object, Object> SHAPES = Collections.synchronizedMap(new WeakHashMap<>());

    /** Frustrum の中身（位置と視錐台の面）を読むための項目。読めなければ箱を軸に沿った箱に広げて Minecraft の判定を使う */
    private static Field fieldHelper, fieldX, fieldY, fieldZ;
    private static boolean fieldsResolved, fieldsFailed;

    private VehicleCulling() {}

    /** 車両の形。箱はどれも {minX, minY, minZ, maxX, maxY, maxZ}（モデルの座標、offset を足したもの、余裕込み） */
    public static final class Shape {

        /** 車体だけ */
        public final float[] body;
        /** 車体と、点いたときの光の効果を合わせたもの */
        public final float[] withLights;

        Shape(float[] body, float[] withLights) {
            this.body = body;
            this.withLights = withLights;
        }
    }

    /** 車体の形。モデルがまだ読み込まれていなければ null（覚えずに次に計算し直す） */
    public static Shape vehicleShape(Object modelSet, ModelObject model, VehicleBaseConfig cfg) {
        Object cached = SHAPES.get(modelSet);
        if (cached instanceof Shape) return (Shape) cached;
        float[] offset = cfg.offset;
        float[] body = modelBox(model == null ? null : model.model, offset);
        if (body == null) return null;
        float[] lights = body.clone();
        addLights(lights, cfg.headLights, offset);
        addLights(lights, cfg.tailLights, offset);
        Shape s = new Shape(grow(body, MARGIN), grow(lights, MARGIN));
        SHAPES.put(modelSet, s);
        return s;
    }

    /** 台車の箱（台車のモデルの座標、余裕込み）。モデルがまだ読み込まれていなければ null */
    public static float[] bogieBox(ModelObject model) {
        if (model == null) return null;
        Object cached = SHAPES.get(model);
        if (cached instanceof float[]) return (float[]) cached;
        float[] box = modelBox(model.model, null);
        if (box == null) return null;
        box = grow(box, MARGIN);
        SHAPES.put(model, box);
        return box;
    }

    /**
     * 描画の位置（カメラからの相対座標）に置き、ヨー・ピッチ・ロール（度、RTMの描画と同じ回し方）で回した箱が、視錐台の外にあれば true。
     * box が null（分からない）なら false。
     */
    public static boolean isOutside(double relX, double relY, double relZ, float yaw, float pitch, float roll,
        float[] box) {
        ICamera cam = camera;
        if (cam == null || box == null || !XenonShaders.cullingAllowed()) return false;
        boolean shadow = XenonShaders.shadowPass();
        if (shadow && !isShadowCamera(cam)) return false;
        // 描画と同じ回転 R = Ry(yaw)・Rx(-pitch)・Rz(roll)（GL11.glRotatef を順に掛けたもの）
        double[] m = rotation(yaw, pitch, roll);
        double cx = (box[0] + box[3]) * 0.5, cy = (box[1] + box[4]) * 0.5, cz = (box[2] + box[5]) * 0.5;
        double ex = (box[3] - box[0]) * 0.5, ey = (box[4] - box[1]) * 0.5, ez = (box[5] - box[2]) * 0.5;
        // 箱の中心（世界の座標）
        double wx = relX + RenderManager.renderPosX + m[0] * cx + m[1] * cy + m[2] * cz;
        double wy = relY + RenderManager.renderPosY + m[3] * cx + m[4] * cy + m[5] * cz;
        double wz = relZ + RenderManager.renderPosZ + m[6] * cx + m[7] * cy + m[8] * cz;
        float[][] planes = !shadow && cam.getClass() == Frustrum.class ? planes((Frustrum) cam) : null;
        if (planes != null) {
            double px = wx - frameX, py = wy - frameY, pz = wz - frameZ;
            for (int i = 0; i < 6; i++) {
                float[] p = planes[i];
                // 箱の中でいちばん面の内側寄りの点の値。それでも外（0以下）なら、箱全体が外
                double d = p[0] * px + p[1] * py + p[2] * pz + p[3];
                double r = ex * Math.abs(p[0] * m[0] + p[1] * m[3] + p[2] * m[6])
                    + ey * Math.abs(p[0] * m[1] + p[1] * m[4] + p[2] * m[7])
                    + ez * Math.abs(p[0] * m[2] + p[1] * m[5] + p[2] * m[8]);
                if (d + r <= 0.0) return true;
            }
            return false;
        }
        // 中身を読めない視錐台（ほかのMODのもの、影の範囲の判定）は、回した箱を包む軸に沿った箱で判定する
        double hx = ex * Math.abs(m[0]) + ey * Math.abs(m[1]) + ez * Math.abs(m[2]);
        double hy = ex * Math.abs(m[3]) + ey * Math.abs(m[4]) + ez * Math.abs(m[5]);
        double hz = ex * Math.abs(m[6]) + ey * Math.abs(m[7]) + ez * Math.abs(m[8]);
        return !cam
            .isBoundingBoxInFrustum(AxisAlignedBB.getBoundingBox(wx - hx, wy - hy, wz - hz, wx + hx, wy + hy, wz + hz));
    }

    /** {@link #planes} が読んだ視錐台の位置 */
    private static double frameX, frameY, frameZ;

    /** 影の段で渡された視錐台が、Minecraft標準でない判定（SwanSongの影の範囲の判定）を持つ Frustrum か */
    private static boolean isShadowCamera(ICamera cam) {
        if (cam.getClass() != Frustrum.class) return false;
        ClippingHelper helper = helperOf((Frustrum) cam);
        return helper != null && helper.getClass() != ClippingHelperImpl.class;
    }

    private static ClippingHelper helperOf(Frustrum f) {
        if (!fieldsResolved) resolveFields();
        if (fieldsFailed) return null;
        try {
            return (ClippingHelper) fieldHelper.get(f);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Frustrum の視錐台の面（位置からの相対座標で、内側が正）。読めなければ null。
     * 面を読むのはMinecraft標準の判定（ClippingHelperImpl）のときだけ。ほかの判定は面を使っていないことがある
     */
    private static float[][] planes(Frustrum f) {
        if (!fieldsResolved) resolveFields();
        if (fieldsFailed) return null;
        try {
            ClippingHelper helper = (ClippingHelper) fieldHelper.get(f);
            if (helper == null || helper.getClass() != ClippingHelperImpl.class) return null;
            frameX = fieldX.getDouble(f);
            frameY = fieldY.getDouble(f);
            frameZ = fieldZ.getDouble(f);
            return helper.frustum;
        } catch (Exception e) {
            fieldsFailed = true;
            ProjectXenon.LOG.warn("[culling] cannot read the frustum; falling back to axis-aligned boxes", e);
            return null;
        }
    }

    private static void resolveFields() {
        fieldsResolved = true;
        try {
            fieldHelper = field("field_78552_a", "clippingHelper");
            fieldX = field("field_78550_b", "xPosition");
            fieldY = field("field_78551_c", "yPosition");
            fieldZ = field("field_78549_d", "zPosition");
        } catch (Exception e) {
            fieldsFailed = true;
            ProjectXenon.LOG.warn("[culling] frustum fields not found; falling back to axis-aligned boxes", e);
        }
    }

    private static Field field(String srg, String mcp) throws NoSuchFieldException {
        Field f;
        try {
            f = Frustrum.class.getDeclaredField(srg);
        } catch (NoSuchFieldException e) {
            f = Frustrum.class.getDeclaredField(mcp);
        }
        f.setAccessible(true);
        return f;
    }

    /** R = Ry(yaw)・Rx(-pitch)・Rz(roll) を行優先の3×3で返す（列 i が箱の軸 i の向き） */
    static double[] rotation(float yaw, float pitch, float roll) {
        double a = Math.toRadians(yaw), b = Math.toRadians(-pitch), c = Math.toRadians(roll);
        double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b), cc = Math.cos(c),
            sc = Math.sin(c);
        // Ry・Rx
        double m00 = ca, m01 = sa * sb, m02 = sa * cb;
        double m10 = 0, m11 = cb, m12 = -sb;
        double m20 = -sa, m21 = ca * sb, m22 = ca * cb;
        // ・Rz
        return new double[] { m00 * cc + m01 * sc, -m00 * sc + m01 * cc, m02, m10 * cc + m11 * sc, -m10 * sc + m11 * cc,
            m12, m20 * cc + m21 * sc, -m20 * sc + m21 * cc, m22 };
    }

    private static float[] modelBox(IModelNGT model, float[] offset) {
        if (model == null || model.getGroupObjects()
            .isEmpty()) return null;
        float ox = 0, oy = 0, oz = 0;
        if (offset != null && offset.length >= 3) {
            ox = offset[0];
            oy = offset[1];
            oz = offset[2];
        }
        float[] box = { Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
            Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY };
        for (GroupObject group : model.getGroupObjects()) {
            for (Face face : group.faces) {
                for (Vertex v : face.vertices) {
                    add(box, v.getX() + ox, v.getY() + oy, v.getZ() + oz);
                }
            }
        }
        for (float f : box) if (!Float.isFinite(f)) return null;
        return box;
    }

    /** 光の効果の範囲を箱に足す。光は位置から前後（後ろ向きは z を反転）に長さ16、半径 r の円錐で出る */
    private static void addLights(float[] box, VehicleBaseConfig.Light[] lights, float[] offset) {
        if (lights == null) return;
        float ox = 0, oy = 0, oz = 0;
        if (offset != null && offset.length >= 3) {
            ox = offset[0];
            oy = offset[1];
            oz = offset[2];
        }
        for (VehicleBaseConfig.Light l : lights) {
            if (l == null || l.pos == null || l.pos.length < 3) continue;
            float r = Math.abs(l.r);
            float x = l.pos[0] + ox, y = l.pos[1] + oy;
            for (float z : new float[] { l.pos[2] + oz, -l.pos[2] + oz }) {
                // 円錐の根元（フレアの円板）と、前後どちらにも伸びた先端の円
                add(box, x - r, y - r, z - LIGHT_LENGTH);
                add(box, x + r, y + r, z + LIGHT_LENGTH);
            }
        }
    }

    private static void add(float[] box, float x, float y, float z) {
        box[0] = Math.min(box[0], x);
        box[1] = Math.min(box[1], y);
        box[2] = Math.min(box[2], z);
        box[3] = Math.max(box[3], x);
        box[4] = Math.max(box[4], y);
        box[5] = Math.max(box[5], z);
    }

    private static float[] grow(float[] box, float g) {
        return new float[] { box[0] - g, box[1] - g, box[2] - g, box[3] + g, box[4] + g, box[5] + g };
    }
}
