package io.github.thesilver0913.xenon.server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.util.IntHashMap;
import net.minecraft.world.chunk.Chunk;

import jp.ngt.rtm.entity.train.EntityBogie;
import jp.ngt.rtm.entity.train.parts.EntityFloor;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;
import jp.ngt.rtm.entity.vehicle.VehicleTrackerEntry;

/**
 * チャンクにいるエンティティの、追跡（誰にどのエンティティを見せるか）の入れ物を探す。
 * <p>
 * Minecraftは、プレイヤーにチャンクを1つ送るたびに、追跡している全エンティティから、そのチャンクにいるものを探す。
 * 車両や座席が多いと、ほとんどが関わりのないものになる。チャンクは自分の中にいるエンティティの一覧を持っているので、
 * そこから引く。
 */
public final class ChunkSendLookup {

    private static final Comparator<EntityTrackerEntry> BY_ID = Comparator
        .comparingInt(entry -> entry.myEntity.getEntityId());

    private ChunkSendLookup() {}

    /**
     * チャンクにいるエンティティの追跡の入れ物。元の順番に近くなるよう、ID順（乗り物が乗っているものより先になりやすい）にする。
     *
     * @return IDの表が一覧と食い違っているかもしれないときは null（元の総当たりをする）
     */
    public static Iterator<EntityTrackerEntry> inChunk(IntHashMap ids, Chunk chunk) {
        List<EntityTrackerEntry> found = null;
        for (List<?> list : chunk.entityLists) {
            for (int i = 0; i < list.size(); i++) {
                Entity entity = (Entity) list.get(i);
                Object entry = ids.lookup(entity.getEntityId());
                // KaizPatchXは車両の入れ物を一覧だけで差し替え、IDの表には古い入れ物を残す（vehicle_packets は両方を差し替える）
                if (!(entry instanceof VehicleTrackerEntry) && isVehicle(entity)) return null;
                if (entry == null || ((EntityTrackerEntry) entry).myEntity != entity) continue;
                if (found == null) found = new ArrayList<>();
                found.add((EntityTrackerEntry) entry);
            }
        }
        if (found == null) return Collections.emptyIterator();
        if (found.size() > 1) found.sort(BY_ID);
        return found.iterator();
    }

    private static boolean isVehicle(Entity entity) {
        return entity instanceof EntityVehicleBase || entity instanceof EntityBogie || entity instanceof EntityFloor;
    }
}
