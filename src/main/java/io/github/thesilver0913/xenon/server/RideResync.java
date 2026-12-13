package io.github.thesilver0913.xenon.server;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.S1BPacketEntityAttach;

/**
 * 列車からの振り落とし（プレイヤーの側だけ乗る状態が外れる）を防ぐ。
 * <p>
 * サーバーが座席や列車のEntityの追跡を一度外して始め直すと（S13で消してから出し直す）、プレイヤーの側では
 * 同じIDの新しいEntityができ、古いEntityは消える。乗っていた本人は古いEntityに乗ったままなので、次のtickに
 * 乗る状態が外れる。追跡を始めるときに送るのは「このEntityが何かに乗っている」向きの乗るパケット（S1B）だけで、
 * 「このEntityにあなたが乗っている」は、乗った瞬間に本人へ送られるきりになっている。サーバーでは乗ったままなので、
 * スニーク（降りる）でサーバーが列車の中へ置き直すまで、取り残されたように見える。
 * <p>
 * 追跡を始めた相手が、そのEntityに乗っている本人なら、出し直しのパケットのあとに乗るパケットを本人へ送る。
 * 本人のクライアントは新しいEntityに乗り直す。
 * <p>
 * また、乗っている本人に対しては追跡を外さない。追跡を外すのは、本人の位置と最後に送った位置の差が追跡の距離を
 * 超えたときだけで、乗っている本人は乗り物のそばにいるので、外れるのは記録の食い違いのときに限られる。
 */
public final class RideResync {

    private RideResync() {}

    /** すでに追跡していて、本人がこのEntityに乗っているなら true（追跡の判定を飛ばす） */
    public static boolean keepTracking(EntityTrackerEntry entry, EntityPlayerMP player) {
        Entity entity = entry.myEntity;
        if (entity == null || player.ridingEntity != entity || !entry.trackingPlayers.contains(player)) return false;
        return true;
    }

    public static void afterSpawn(EntityTrackerEntry entry, EntityPlayerMP player) {
        Entity entity = entry.myEntity;
        if (entity == null || entity.riddenByEntity != player || player.ridingEntity != entity) return;
        if (!entry.trackingPlayers.contains(player)) return;
        player.playerNetServerHandler.sendPacket(new S1BPacketEntityAttach(0, player, entity));
    }
}
