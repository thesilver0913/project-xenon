package io.github.thesilver0913.xenon.rail;

/** 大型レールのブロック（TileEntityLargeRailBase）に、最後に区画へ描いたときの見た目を持たせる。Mixinで足す。 */
public interface RailLookHolder {

    RailLook xenon$getDrawnLook();

    void xenon$setDrawnLook(RailLook look);
}
