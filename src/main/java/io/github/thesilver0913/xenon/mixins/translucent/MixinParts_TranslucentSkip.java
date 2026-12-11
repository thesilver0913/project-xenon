package io.github.thesilver0913.xenon.mixins.translucent;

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
import io.github.thesilver0913.xenon.translucent.TranslucentFaces;
import io.github.thesilver0913.xenon.translucent.TranslucentModel;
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
 * B4：車両の半透明の段では、部品の表示リストの代わりに「透明度255未満の画素に触れる面だけ」の表示リストを呼ぶ。
 * <p>
 * 次のどれかのときは元の処理に任せる：半透明の段でない、表示リストを作っている途中、モデルがまだ読み込まれていない、
 * 材質の番号を無視する部品、シェーダーを使っている、描画スクリプトが透明度やテクスチャの状態を変えうる、
 * 材質が AlphaBlend でない、まだテクスチャが付けられていない、
 * テクスチャを読めない、面が三角形で揃っていない。
 * <p>
 * 振り分けは、そのとき付いているテクスチャ（車両の塗装の差し替えなどで材質の既定のテクスチャと違うことがある）で行い、
 * テクスチャごとに表示リストを作る。
 */
@Mixin(value = Parts.class, remap = false)
public abstract class MixinParts_TranslucentSkip {

    @Shadow
    @Final
    public String[] objNames;

    @Shadow
    public abstract boolean ignoreMatId(PartsRenderer renderer);

    /**
     * 材質ごとの、テクスチャごとの半透明の段用の表示リスト（使えないと分かったテクスチャは Boolean.FALSE）。
     * 添字は 材質×2＋（SwanSongのシェーダーの間に使う、透明度0の画素も数えた表で作ったものなら1）
     */
    @Unique
    private Map<ResourceLocation, Object>[] xenon$translucentLists;
    /** 材質ごとの「面が三角形で揃っているか」（0：まだ、1：揃っている、2：揃っていない） */
    @Unique
    private byte[] xenon$triangles;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void xenon$renderTranslucentOnly(PartsRenderer renderer, CallbackInfo ci) {
        if (!TranslucentFaces.translucentPass || renderer.currentPass != 1) return;
        ResourceLocation texture = TranslucentFaces.boundTexture;
        if (texture == null || GLHelper.isCompiling()
            || ignoreMatId(renderer)
            || !XenonShaders.translucentSkipAllowed()) return;
        // SwanSongのシェーダーの間は、透明度0の画素も数える表と、それで作った表示リストを使う
        boolean strict = XenonShaders.swanSongActive();
        ModelObject modelObj = ((PartsRendererAccessor) renderer).xenon$getModelObject();
        if (!((TranslucentModel) modelObj).xenon$alphaSafe()) return;
        IModelNGT model = modelObj.model;
        if (model.getGroupObjects()
            .isEmpty()) return;
        int matId = renderer.currentMatId;
        TextureSet[] textures = modelObj.textures;
        if (matId < 0 || matId >= textures.length || !xenon$isAlphaBlend(textures, matId)) return;
        if (xenon$translucentLists == null) {
            @SuppressWarnings("unchecked")
            Map<ResourceLocation, Object>[] lists = new Map[textures.length * 2];
            xenon$translucentLists = lists;
            xenon$triangles = new byte[textures.length];
        }
        if (xenon$triangles[matId] == 0)
            xenon$triangles[matId] = xenon$allTriangles(model, (byte) matId) ? (byte) 1 : 2;
        if (xenon$triangles[matId] != 1) return;

        int slot = matId * 2 + (strict ? 1 : 0);
        Map<ResourceLocation, Object> byTexture = xenon$translucentLists[slot];
        if (byTexture == null) xenon$translucentLists[slot] = byTexture = new HashMap<>(2);
        Object entry = byTexture.get(texture);
        if (entry == Boolean.FALSE) return;
        DisplayList list = (DisplayList) entry;
        boolean smoothing = ((ModelConfig) ((PartsRendererAccessor) renderer).xenon$getModelSet()
            .getConfig()).smoothing;
        if (!GLHelper.isValid(list)) {
            if (io.github.thesilver0913.xenon.replay.ScriptReplay.recording) {
                // B1の記録の途中では表示リストを作れない（記録は捨てられ、次に普通に描くときに作る）
                io.github.thesilver0913.xenon.replay.ScriptReplay.dirty = true;
                return;
            }
            TranslucentFaces.Mask mask = TranslucentFaces.mask(texture, strict);
            if (mask == null) {
                byTexture.put(texture, Boolean.FALSE);
                return;
            }
            list = GLHelper.generateGLList();
            GLHelper.startCompile(list);
            TranslucentFaces.compileFilter = mask;
            try {
                NGTRenderHelper.renderCustomModel(model, (byte) matId, smoothing, objNames);
            } finally {
                TranslucentFaces.compileFilter = null;
                GLHelper.endCompile();
            }
            byTexture.put(texture, list);
        }
        if (smoothing) GL11.glShadeModel(GL11.GL_SMOOTH);
        GLHelper.callList(list);
        if (smoothing) GL11.glShadeModel(GL11.GL_FLAT);
        ci.cancel();
    }

    @Unique
    private static boolean xenon$isAlphaBlend(TextureSet[] textures, int matId) {
        for (TextureSet set : textures) {
            if (set != null && set.material.id == matId) return set.doAlphaBlend;
        }
        return false;
    }

    /** 選ぶ面がすべて3の倍数の頂点を持つか（GL_TRIANGLESで描くので、面を省いても三角形の区切りがずれない） */
    @Unique
    private boolean xenon$allTriangles(IModelNGT model, byte matId) {
        // renderCustomModel と同じ選び方（名前の一致する部品。名前がなければすべて）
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
