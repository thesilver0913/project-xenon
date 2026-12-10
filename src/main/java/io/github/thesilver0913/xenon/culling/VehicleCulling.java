package io.github.thesilver0913.xenon.culling;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.AxisAlignedBB;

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
 * 車両は「モデルのすべての頂点を含む球」に、光の効果の届く長さ（16）と余裕を足した半径の立方体で判定するので、
 * 省いた車両は画面に1画素も出ない。描画スクリプトの中で部品が動く分（扉・パンタグラフなど）も余裕に含める。
 * 視錐台が分からないとき（世界の描画の外から呼ばれた）、モデルがまだ読み込まれていないとき、シェーダーを使っているときは省かない。
 */
public final class VehicleCulling {

    /** 光の効果（ヘッドライトの円錐）の長さ。RenderVehicleBase.renderLightEffect の値 */
    private static final float LIGHT_LENGTH = 16.0F;
    /** 描画スクリプトで部品が動く分などの余裕 */
    private static final float MARGIN = 4.0F;

    /** RenderGlobal.renderEntities の間だけ設定される（描画スレッドだけで使う） */
    public static ICamera camera;

    private static final Map<Object, Float> RADIUS = Collections.synchronizedMap(new WeakHashMap<>());

    private VehicleCulling() {}

    /**
     * 中心（描画の位置、カメラからの相対座標）から半径 radius の立方体が視錐台の外にあれば true。
     * radius が負（分からない）なら false。
     */
    public static boolean isOutside(double relX, double relY, double relZ, float radius) {
        ICamera cam = camera;
        if (cam == null || radius < 0.0F || XenonShaders.active()) return false;
        double x = relX + RenderManager.renderPosX, y = relY + RenderManager.renderPosY,
            z = relZ + RenderManager.renderPosZ;
        return !cam.isBoundingBoxInFrustum(
            AxisAlignedBB.getBoundingBox(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius));
    }

    /** 車体の判定の半径。モデルがまだ読み込まれていなければ -1（覚えずに次に計算し直す） */
    public static float vehicleRadius(Object modelSet, ModelObject model, VehicleBaseConfig cfg) {
        Float cached = RADIUS.get(modelSet);
        if (cached != null) return cached;
        float[] offset = cfg.offset;
        float r = modelRadius(model == null ? null : model.model, offset);
        if (r < 0.0F) return -1.0F;
        r = Math.max(r, lightRadius(cfg.headLights, offset));
        r = Math.max(r, lightRadius(cfg.tailLights, offset));
        r += MARGIN;
        RADIUS.put(modelSet, r);
        return r;
    }

    /** 台車の判定の半径（台車ごとのモデル）。モデルがまだ読み込まれていなければ -1 */
    public static float bogieRadius(ModelObject model) {
        if (model == null) return -1.0F;
        Float cached = RADIUS.get(model);
        if (cached != null) return cached;
        float r = modelRadius(model.model, null);
        if (r < 0.0F) return -1.0F;
        // 台車の描画位置は、エンティティの位置から列車の位置に合わせてずらされる（RenderBogie）。そのずれ（1tickの移動ぶん程度）も余裕に含める
        r += MARGIN * 2;
        RADIUS.put(model, r);
        return r;
    }

    private static float modelRadius(IModelNGT model, float[] offset) {
        if (model == null || model.getGroupObjects()
            .isEmpty()) return -1.0F;
        float ox = 0, oy = 0, oz = 0;
        if (offset != null && offset.length >= 3) {
            ox = offset[0];
            oy = offset[1];
            oz = offset[2];
        }
        double max = 0.0;
        for (GroupObject group : model.getGroupObjects()) {
            for (Face face : group.faces) {
                for (Vertex v : face.vertices) {
                    double x = v.getX() + ox, y = v.getY() + oy, z = v.getZ() + oz;
                    double d = x * x + y * y + z * z;
                    if (d > max) max = d;
                }
            }
        }
        double r = Math.sqrt(max);
        return Double.isFinite(r) ? (float) r : -1.0F;
    }

    private static float lightRadius(VehicleBaseConfig.Light[] lights, float[] offset) {
        if (lights == null) return 0.0F;
        float ox = 0, oy = 0, oz = 0;
        if (offset != null && offset.length >= 3) {
            ox = offset[0];
            oy = offset[1];
            oz = offset[2];
        }
        float max = 0.0F;
        for (VehicleBaseConfig.Light l : lights) {
            if (l == null || l.pos == null || l.pos.length < 3) continue;
            // 光は前後どちらにも出る（後ろ向きは z を反転）ので、z は絶対値で数える
            float x = l.pos[0] + ox, y = l.pos[1] + oy, z = Math.abs(l.pos[2]) + Math.abs(oz);
            float d = (float) Math.sqrt(x * x + y * y + z * z) + LIGHT_LENGTH + Math.abs(l.r);
            if (d > max) max = d;
        }
        return max;
    }
}
