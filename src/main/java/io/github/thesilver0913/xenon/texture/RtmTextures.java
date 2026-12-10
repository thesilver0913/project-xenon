package io.github.thesilver0913.xenon.texture;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.util.ResourceLocation;

import jp.ngt.ngtlib.renderer.model.TextureSet;

/** B5：RTMのモデルが使うテクスチャの一覧（自前で読むのは、この一覧にあるものだけ） */
public final class RtmTextures {

    private static final Set<ResourceLocation> TEXTURES = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private RtmTextures() {}

    public static void register(TextureSet set) {
        if (set.material != null && set.material.texture != null) TEXTURES.add(set.material.texture);
        if (set.subTextures != null) {
            for (ResourceLocation r : set.subTextures) if (r != null) TEXTURES.add(r);
        }
    }

    public static boolean contains(ResourceLocation texture) {
        return texture != null && TEXTURES.contains(texture);
    }
}
