package io.github.thesilver0913.xenon.rail;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import jp.ngt.rtm.rail.TileEntityLargeRailBase;
import jp.ngt.rtm.rail.TileEntityLargeRailCore;
import jp.ngt.rtm.rail.util.RailProperty;

/**
 * 大型レールのブロックが区画に描く見た目（RenderBlockLargeRail.renderWorldBlock が使う値）。
 * レールの中心が見つからない・設定がないときは岩盤、下のブロックが空気なら何も描かず、
 * それ以外は下のブロックの種類・メタデータ・高さと、4隅の高さで決まる。
 * 上のブロックや明るさも描き方に関わるが、それらが変わるときは本体が別に描き直しを頼む。
 */
public final class RailLook {

    public static final RailLook BEDROCK = new RailLook(0, null, 0, 0F, null);
    public static final RailLook NOTHING = new RailLook(1, null, 0, 0F, null);

    private final int kind;
    private final Block block;
    private final int meta;
    private final float height;
    private final float[] corners;

    private RailLook(int kind, Block block, int meta, float height, float[] corners) {
        this.kind = kind;
        this.block = block;
        this.meta = meta;
        this.height = height;
        this.corners = corners;
    }

    public static RailLook of(RailProperty property, float[] corners) {
        return new RailLook(2, property.block, property.blockMetadata, property.blockHeight, corners.clone());
    }

    /** renderWorldBlock の途中で、4隅の高さを求める前に決まる見た目。まだ決まらないときはnull */
    public static RailLook early(TileEntityLargeRailCore core) {
        if (core == null) return BEDROCK;
        RailProperty property = core.getProperty();
        if (property == null) return BEDROCK;
        if (property.block == Blocks.air) return NOTHING;
        return null;
    }

    /** 今の状態で描いたときの見た目 */
    public static RailLook current(TileEntityLargeRailBase tile, int x, int y, int z) {
        TileEntityLargeRailCore core = tile.getRailCore();
        RailLook look = early(core);
        if (look != null) return look;
        RailProperty property = core.getProperty();
        return of(property, tile.getBlockHeights(x, y, z, property.blockHeight, false));
    }

    /** 最後に描いたときと今とで、見た目が同じか。まだ描いていなければfalse（描き直しを頼む） */
    public static boolean unchanged(TileEntityLargeRailBase tile, int x, int y, int z) {
        RailLook drawn = ((RailLookHolder) tile).xenon$getDrawnLook();
        return drawn != null && drawn.equals(current(tile, x, y, z));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RailLook)) return false;
        RailLook other = (RailLook) o;
        return kind == other.kind && block == other.block
            && meta == other.meta
            && Float.compare(height, other.height) == 0
            && Arrays.equals(corners, other.corners);
    }

    @Override
    public int hashCode() {
        return kind * 31 + meta;
    }
}
