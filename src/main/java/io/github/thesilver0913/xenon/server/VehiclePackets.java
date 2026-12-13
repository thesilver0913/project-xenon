package io.github.thesilver0913.xenon.server;

import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.util.IntHashMap;
import net.minecraft.world.WorldServer;

import io.github.thesilver0913.xenon.mixins.vehiclepacket.AccessorEntityTracker;
import io.github.thesilver0913.xenon.mixins.vehiclepacket.AccessorEntityVehiclePart;
import jp.ngt.rtm.entity.train.EntityBogie;
import jp.ngt.rtm.entity.train.parts.EntityFloor;
import jp.ngt.rtm.entity.train.parts.EntityVehiclePart;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;
import jp.ngt.rtm.entity.vehicle.VehicleTrackerEntry;

/**
 * 車両の追跡の入れ物（VehicleTrackerEntry）への差し替えを、IDの表から直接引いて行う（管理者のフォークから移した。Nishi0622さん作）。
 * 元は追跡の一覧を全部なめていたので、車両が増えるとEntityの数の2乗の手間になっていた。座席（EntityFloor）も差し替える。
 */
public final class VehiclePackets {

    private VehiclePackets() {}

    /** @return 差し替えたら true（元の {@code VehicleTrackerEntry.trackingVehicle} と同じ） */
    public static boolean track(Entity entity) {
        if (!(entity instanceof EntityVehicleBase || entity instanceof EntityBogie || entity instanceof EntityFloor))
            return false;
        if (!(entity.worldObj instanceof WorldServer)) return false;
        AccessorEntityTracker tracker = (AccessorEntityTracker) ((WorldServer) entity.worldObj).getEntityTracker();
        Set<Object> tracked = tracker.xenon$getTrackedEntities();
        IntHashMap ids = tracker.xenon$getTrackedEntityIDs();
        if (tracked == null || ids == null) return false;
        Object found = ids.lookup(entity.getEntityId());
        if (!(found instanceof EntityTrackerEntry) || found instanceof VehicleTrackerEntry) return false;
        EntityTrackerEntry entry = (EntityTrackerEntry) found;
        if (entry.myEntity != entity) return false;
        tracked.remove(entry);
        VehicleTrackerEntry replaced = new VehicleTrackerEntry(entry, entity);
        tracked.add(replaced);
        // IDの表も差し替える（そのままだと、外すときに元の入れ物が呼ばれ、次に探したときにまた見つかる）
        ids.addKey(entity.getEntityId(), replaced);
        return true;
    }

    /** 部品が車両に付いていて、位置が車両から決まるか */
    public static boolean attached(EntityVehiclePart part) {
        if (((AccessorEntityVehiclePart) part).xenon$isIndependent()) return false;
        EntityVehicleBase<?> vehicle = part.getVehicle();
        return vehicle != null && !vehicle.isDead;
    }
}
