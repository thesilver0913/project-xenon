package io.github.thesilver0913.xenon.ride;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import io.github.thesilver0913.xenon.ProjectXenon;
import jp.ngt.ngtlib.math.Vec3;
import jp.ngt.rtm.entity.train.parts.EntityVehiclePart;
import jp.ngt.rtm.entity.vehicle.EntityVehicleBase;

/**
 * 列車からの「振り落とし」を調べるための見張り（クライアントだけ、測るだけで動きは変えない）。
 * プレイヤーがRTMの座席・床（EntityVehiclePart）や車両に乗っている間、毎tick次を確かめ、おかしくなった瞬間をログに出す。
 * <ul>
 * <li>乗っている部品が、クライアントで列車を見つけられない・列車が消えている</li>
 * <li>部品が、列車の上の本来の場所から離れている</li>
 * <li>プレイヤーが、乗っている部品から離れている</li>
 * <li>走っている列車が、クライアントで更新されていない（列車のいるチャンクが届いていないなど）</li>
 * <li>走っている列車の位置のパケットが、しばらく届いていない</li>
 * <li>スニークしていないのに、乗っている状態が外れた</li>
 * </ul>
 * 直前に届いた「乗る・降りる」と「エンティティを消す」のパケットも、関係するものだけ覚えておき、一緒に出す。
 */
public final class RideWatch {

    /** 位置のパケットが来ないとみなすtick数 */
    private static final int PACKET_STALE_TICKS = 40;
    /** 列車が更新されていないとみなすtick数 */
    private static final int FROZEN_TICKS = 10;
    /** おかしな状態が消えてから、同じ種類をもう一度出すまでのtick数 */
    private static final int CLEAR_TICKS = 40;
    private static final int NET_EVENTS = 12;

    private static RideWatch instance;

    private long tick;
    private long lastSneakTick = -1000;
    private Entity lastRide;
    private String lastRideContext = "";
    private int lastVehicleTicks = -1;
    private long vehicleFrozenSince = -1;
    /** 列車が走り始めたtick。止まっている間は -1 */
    private long movingSince = -1;
    private final Set<String> active = new HashSet<>();
    private long okSince;
    private boolean notifiedThisEpisode;
    private World world;

    // パケットの処理（描画スレッド）から書き込む
    private final Map<Integer, Long> lastMovementPacket = new HashMap<>();
    private final ArrayDeque<String> netEvents = new ArrayDeque<>();

    public RideWatch() {
        instance = this;
    }

    // ---- パケットのフック（Mixinから、クライアントのメインスレッドで呼ばれる）

    public static void onVehicleMovement(int entityId) {
        RideWatch w = instance;
        if (w != null) w.lastMovementPacket.put(entityId, w.tick);
    }

    public static void onAttach(int riderId, int vehicleId, int leash) {
        RideWatch w = instance;
        if (w == null || leash != 0) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;
        if (riderId == mc.thePlayer.getEntityId() || w.isWatched(vehicleId)) {
            w.netEvent("attach rider=" + riderId + " vehicle=" + vehicleId);
        }
    }

    public static void onDestroy(int[] ids) {
        RideWatch w = instance;
        if (w == null) return;
        for (int id : ids) {
            if (w.isWatched(id)) w.netEvent("destroy entity=" + id);
        }
    }

    private boolean isWatched(int id) {
        Entity ride = lastRide;
        if (ride == null) return false;
        if (ride.getEntityId() == id) return true;
        EntityVehicleBase vehicle = vehicleOf(ride);
        return vehicle != null && vehicle.getEntityId() == id;
    }

    private void netEvent(String s) {
        if (netEvents.size() >= NET_EVENTS) netEvents.removeFirst();
        netEvents.addLast("t=" + tick + " " + s);
    }

    // ---- 毎tickの見張り

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityClientPlayerMP player = mc.thePlayer;
        if (mc.theWorld == null || player == null) {
            reset(null);
            return;
        }
        if (mc.theWorld != world) reset(mc.theWorld);
        tick++;
        if (mc.gameSettings.keyBindSneak.getIsKeyPressed()) lastSneakTick = tick;

        Entity ride = player.ridingEntity;
        boolean rtmRide = ride instanceof EntityVehiclePart || ride instanceof EntityVehicleBase;

        if (lastRide != null && ride != lastRide) {
            if (tick - lastSneakTick > 10) {
                report(
                    "ride_lost",
                    "the player stopped riding without sneaking",
                    lastRideContext + " | old ride now: " + describeLostRide(lastRide, player));
            }
            lastRide = null;
            lastVehicleTicks = -1;
            vehicleFrozenSince = -1;
        }

        if (!rtmRide) {
            clearIfCalm();
            return;
        }
        if (lastRide != ride) {
            lastRide = ride;
            lastVehicleTicks = -1;
            vehicleFrozenSince = -1;
            movingSince = -1;
        }
        String context = context(player, ride);
        lastRideContext = context;
        Set<String> found = new HashSet<>();

        EntityVehicleBase vehicle = vehicleOf(ride);
        if (ride instanceof EntityVehiclePart) {
            EntityVehiclePart part = (EntityVehiclePart) ride;
            if (vehicle == null) {
                found.add("no_train");
                report("no_train", "the seat/floor the player rides has no train on the client", context);
            } else {
                double off = distance(part, expectedPartPos(part, vehicle));
                if (off > 1.5) {
                    found.add("part_off");
                    report(
                        "part_off",
                        String.format("the seat/floor is %.1f m away from its place on the train", off),
                        context);
                }
            }
        }
        if (vehicle != null) {
            if (vehicle.isDead) {
                found.add("train_dead");
                report("train_dead", "the train the player rides is dead on the client", context);
            }
            boolean moving = Math.abs(vehicle.getSpeed()) > 0.01F;
            if (vehicle.ticksExisted == lastVehicleTicks && moving) {
                if (vehicleFrozenSince < 0) vehicleFrozenSince = tick;
                if (tick - vehicleFrozenSince >= FROZEN_TICKS) {
                    found.add("train_frozen");
                    report(
                        "train_frozen",
                        "the moving train has not been updated on the client for " + (tick - vehicleFrozenSince)
                            + " ticks",
                        context);
                }
            } else {
                vehicleFrozenSince = -1;
            }
            lastVehicleTicks = vehicle.ticksExisted;
            Long last = lastMovementPacket.get(vehicle.getEntityId());
            // 止まっている間は位置を送らないので、走り始めてから数える
            if (!moving) movingSince = -1;
            else if (movingSince < 0) movingSince = tick;
            if (moving && last != null && tick - Math.max(last, movingSince) > PACKET_STALE_TICKS) {
                found.add("no_packet");
                report("no_packet", "no position packet for the moving train for " + (tick - last) + " ticks", context);
            }
        }
        double apart = Math.sqrt(sq(player.posX - ride.posX) + sq(player.posZ - ride.posZ));
        if (apart > 2.0) {
            found.add("rider_off");
            report("rider_off", String.format("the player is %.1f m away from what it rides", apart), context);
        }

        if (found.isEmpty()) {
            clearIfCalm();
        } else {
            okSince = tick;
            active.retainAll(found);
        }
    }

    private void clearIfCalm() {
        if (active.isEmpty()) return;
        if (tick - okSince >= CLEAR_TICKS) {
            active.clear();
            notifiedThisEpisode = false;
        }
    }

    private void report(String key, String what, String context) {
        okSince = tick;
        if (!active.add(key)) return;
        ProjectXenon.LOG.warn("[ride_watch] {}: {}", what, context);
        if (!netEvents.isEmpty())
            ProjectXenon.LOG.warn("[ride_watch]   recent packets: {}", String.join(", ", netEvents));
        if (!notifiedThisEpisode) {
            notifiedThisEpisode = true;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.thePlayer != null)
                mc.thePlayer.addChatMessage(new ChatComponentTranslation("projectxenon.ride_watch.logged"));
        }
    }

    private void reset(World newWorld) {
        world = newWorld;
        lastRide = null;
        lastRideContext = "";
        lastVehicleTicks = -1;
        vehicleFrozenSince = -1;
        active.clear();
        notifiedThisEpisode = false;
        lastMovementPacket.clear();
        netEvents.clear();
    }

    // ---- 記録の中身

    private String context(EntityClientPlayerMP player, Entity ride) {
        World w = player.worldObj;
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("player=(%.1f, %.1f, %.1f)", player.posX, player.posY, player.posZ));
        sb.append(" ride=")
            .append(describe(ride, w));
        EntityVehicleBase vehicle = vehicleOf(ride);
        if (vehicle != null && vehicle != ride) {
            sb.append(" train=")
                .append(describe(vehicle, w));
        } else if (ride instanceof EntityVehiclePart && vehicle == null) {
            int id = ride.getDataWatcher()
                .getWatchableObjectInt(20);
            Entity e = w.getEntityByID(id);
            sb.append(" train id=")
                .append(id)
                .append(" on client: ")
                .append(
                    e == null ? "none"
                        : e.getClass()
                            .getSimpleName());
        }
        if (vehicle != null) {
            sb.append(String.format(" speed=%.3f", vehicle.getSpeed()));
            Long last = lastMovementPacket.get(vehicle.getEntityId());
            sb.append(" lastPositionPacket=")
                .append(last == null ? "none" : (tick - last) + " ticks ago");
        }
        return sb.toString();
    }

    private static String describe(Entity e, World w) {
        int cx = MathHelper.floor_double(e.posX) >> 4;
        int cz = MathHelper.floor_double(e.posZ) >> 4;
        boolean loaded = w.getChunkProvider()
            .chunkExists(cx, cz);
        return String.format(
            "%s#%d(%.1f, %.1f, %.1f) chunk=(%d, %d)%s%s",
            e.getClass()
                .getSimpleName(),
            e.getEntityId(),
            e.posX,
            e.posY,
            e.posZ,
            cx,
            cz,
            loaded ? "" : " NOT LOADED",
            e.isDead ? " DEAD" : "");
    }

    private static String describeLostRide(Entity ride, EntityClientPlayerMP player) {
        Entity same = player.worldObj.getEntityByID(ride.getEntityId());
        String where = same == null ? "gone from the client world" : (same == ride ? "still in the world" : "replaced");
        double d = Math.sqrt(sq(player.posX - ride.posX) + sq(player.posZ - ride.posZ));
        return String.format("%s, %.1f m from the player%s", where, d, ride.isDead ? ", dead" : "");
    }

    private static EntityVehicleBase vehicleOf(Entity ride) {
        if (ride instanceof EntityVehiclePart) return ((EntityVehiclePart) ride).getVehicle();
        if (ride instanceof EntityVehicleBase) return (EntityVehicleBase) ride;
        return null;
    }

    /** 部品の本来の場所（EntityVehiclePart.updatePartPos と同じ求め方） */
    private static double[] expectedPartPos(EntityVehiclePart part, EntityVehicleBase vehicle) {
        Vec3 v = part.getPartVec();
        v = v.rotateAroundZ(-vehicle.rotationRoll);
        v = v.rotateAroundX(vehicle.rotationPitch);
        v = v.rotateAroundY(vehicle.rotationYaw);
        return new double[] { vehicle.posX + v.getX(), vehicle.posY + v.getY(), vehicle.posZ + v.getZ() };
    }

    private static double distance(Entity e, double[] p) {
        return Math.sqrt(sq(e.posX - p[0]) + sq(e.posY - p[1]) + sq(e.posZ - p[2]));
    }

    private static double sq(double v) {
        return v * v;
    }
}
