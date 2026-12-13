package io.github.thesilver0913.xenon.mixins.lightskip;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.compat.XenonShaders;
import io.github.thesilver0913.xenon.replay.ScriptReplay;
import io.github.thesilver0913.xenon.translucent.LightFaces;
import io.github.thesilver0913.xenon.translucent.LightModel;
import io.github.thesilver0913.xenon.translucent.TranslucentFaces;
import jp.ngt.ngtlib.renderer.DisplayList;
import jp.ngt.ngtlib.renderer.GLHelper;
import jp.ngt.ngtlib.renderer.NGTRenderHelper;
import jp.ngt.ngtlib.renderer.model.Face;
import jp.ngt.ngtlib.renderer.model.GroupObject;
import jp.ngt.ngtlib.renderer.model.IModelNGT;
import jp.ngt.ngtlib.renderer.model.TextureSet;
import jp.ngt.rtm.modelpack.cfg.ModelConfig;
import jp.ngt.rtm.render.ModelObject;
import jp.ngt.rtm.render.Parts;
import jp.ngt.rtm.render.PartsRenderer;

/**
 * B3：車両の発光の段では、部品の表示リストの代わりに「発光用のテクスチャの、透明度が0より大きい画素に触れる面だけ」の
 * 表示リストを呼ぶ（{@link LightFaces}）。
 * <p>
 * 次のどれかのときは元の処理に任せる：発光の段でない、表示リストを作っている途中、モデルがまだ読み込まれていない、
 * 材質の番号を無視する部品、シェーダーを使っている、描画スクリプトが透明度やテクスチャの状態を変えうる、
 * まだテクスチャが付けられていない、テクスチャを読めない、面が三角形で揃っていない。
 * 振り分けは、そのとき付いているテクスチャで行い、テクスチャごとに表示リストを作る。
 */
@Mixin(value = Parts.class, remap = false)
public abstract class MixinParts_LightSkip {

    @Shadow
    @Final
    public String[] objNames;

    @Shadow
    public abstract boolean ignoreMatId(PartsRenderer renderer);

    /** 材質ごとの、テクスチャごとの発光の段用の表示リスト（使えないと分かったテクスチャは Boolean.FALSE） */
    @Unique
    private Map<ResourceLocation, Object>[] xenon$lightLists;
    /** 材質ごとの「面が三角形で揃っているか」（0：まだ、1：揃っている、2：揃っていない） */
    @Unique
    private byte[] xenon$lightTriangles;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void xenon$renderLitOnly(PartsRenderer renderer, CallbackInfo ci) {
        if (!LightFaces.lightPass || renderer.currentPass < 2) return;
        ResourceLocation texture = LightFaces.boundTexture;
        if (texture == null || GLHelper.isCompiling() || ignoreMatId(renderer) || XenonShaders.active()) return;
        ModelObject modelObj = ((LightPartsRendererAccessor) renderer).xenon$lightModelObject();
        if (!((LightModel) modelObj).xenon$lightSafe()) return;
        IModelNGT model = modelObj.model;
        if (model.getGroupObjects()
            .isEmpty()) return;
        int matId = renderer.currentMatId;
        TextureSet[] textures = modelObj.textures;
        if (matId < 0 || matId >= textures.length) return;
        if (xenon$lightLists == null) {
            @SuppressWarnings("unchecked")
            Map<ResourceLocation, Object>[] lists = new Map[textures.length];
            xenon$lightLists = lists;
            xenon$lightTriangles = new byte[textures.length];
        }
        if (xenon$lightTriangles[matId] == 0)
            xenon$lightTriangles[matId] = xenon$allTriangles(model, (byte) matId) ? (byte) 1 : 2;
        if (xenon$lightTriangles[matId] != 1) return;

        Map<ResourceLocation, Object> byTexture = xenon$lightLists[matId];
        if (byTexture == null) xenon$lightLists[matId] = byTexture = new HashMap<>(4);
        Object entry = byTexture.get(texture);
        if (entry == Boolean.FALSE) return;
        DisplayList list = (DisplayList) entry;
        boolean smoothing = ((ModelConfig) ((LightPartsRendererAccessor) renderer).xenon$lightModelSet()
            .getConfig()).smoothing;
        if (!GLHelper.isValid(list)) {
            if (ScriptReplay.recording) {
                // B1の記録の途中では表示リストを作れない（記録は捨てられ、次に普通に描くときに作る）
                ScriptReplay.dirty = true;
                return;
            }
            TranslucentFaces.Mask mask = TranslucentFaces.lightMask(texture);
            if (mask == null) {
                byTexture.put(texture, Boolean.FALSE);
                return;
            }
            list = GLHelper.generateGLList();
            GLHelper.startCompile(list);
            LightFaces.compileFilter = mask;
            try {
                NGTRenderHelper.renderCustomModel(model, (byte) matId, smoothing, objNames);
            } finally {
                LightFaces.compileFilter = null;
                GLHelper.endCompile();
            }
            byTexture.put(texture, list);
        }
        if (smoothing) GL11.glShadeModel(GL11.GL_SMOOTH);
        GLHelper.callList(list);
        if (smoothing) GL11.glShadeModel(GL11.GL_FLAT);
        ci.cancel();
    }

    /** 選ぶ面がすべて3の倍数の頂点を持つか（GL_TRIANGLESで描くので、面を省いても三角形の区切りがずれない） */
    @Unique
    private boolean xenon$allTriangles(IModelNGT model, byte matId) {
        for (GroupObject group : model.getGroupObjects()) {
            if (objNames != null && objNames.length > 0
                && !Arrays.asList(objNames)
                    .contains(group.name))
                continue;
            for (Face face : group.faces) {
                if (face.materialId == matId && face.vertices.length % 3 != 0) return false;
            }
        }
        return true;
    }
}
