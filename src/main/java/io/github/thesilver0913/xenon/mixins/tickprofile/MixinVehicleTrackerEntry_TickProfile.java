package io.github.thesilver0913.xenon.mixins.tickprofile;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import io.github.thesilver0913.xenon.profile.TickProfiler;
import jp.ngt.rtm.entity.vehicle.VehicleTrackerEntry;

/** H1：車両の位置をクライアントへ送る処理の時間（エンティティの更新の外、EntityTrackerの中で動く。サーバーだけ） */
@Mixin(value = VehicleTrackerEntry.class, remap = false)
public abstract class MixinVehicleTrackerEntry_TickProfile {

    @WrapMethod(method = { "func_73122_a", "sendLocationToAllClients" })
    private void xenon$timeSend(List<?> players, Operation<Void> original) {
        if (!TickProfiler.active) {
            original.call(players);
            return;
        }
        long start = System.nanoTime();
        try {
            original.call(players);
        } finally {
            TickProfiler.section("VehicleTrackerEntry.sendLocationToAllClients", start);
        }
    }
}
