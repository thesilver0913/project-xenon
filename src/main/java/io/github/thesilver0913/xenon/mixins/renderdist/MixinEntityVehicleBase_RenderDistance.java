package io.github.thesilver0913.xenon.mixins.renderdist;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;

import io.github.thesilver0913.xenon.config.XenonConfig;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;

/**
 * 列車などの車両を描く距離を、設定の vehicle_render_distance にする。
 * Minecraftは当たり判定の大きさから描く距離を決めるので、車両は約140ブロックで消える。
 * サーバーが送ってくる範囲（view-distanceやentity-tracking-range）より遠くは、そもそも届かない。
 */
@Mixin(value = EntityVehicleBase.class)
public abstract class MixinEntityVehicleBase_RenderDistance extends Entity {

    private MixinEntityVehicleBase_RenderDistance(World world) {
        super(world);
    }

    @Override
    public boolean isInRangeToRenderDist(double distSq) {
        double range = XenonConfig.get()
            .vehicleRenderDistance();
        return range > 0 ? distSq < range * range : super.isInRangeToRenderDist(distSq);
    }
}
