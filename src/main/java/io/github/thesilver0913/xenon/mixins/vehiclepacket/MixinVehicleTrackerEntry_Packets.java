package io.github.thesilver0913.xenon.mixins.vehiclepacket;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S18PacketEntityTeleport;
import net.minecraft.util.MathHelper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import io.github.thesilver0913.xenon.server.VehiclePackets;
import jp.ngt.rtm.entity.train.parts.EntityVehiclePart;
import jp.ngt.rtm.entity.vehicle.EntityVehicle;
import jp.ngt.rtm.entity.vehicle.VehicleTrackerEntry;
import jp.ngt.rtm.network.PacketVehicleMovement;

/**
 * 車両の位置パケットの送り方を変える（管理者のフォークから移した。Nishi0622さん作）。
 * <ul>
 * <li>位置パケットを、サーバーの全員ではなく、この車両を追跡している人（クライアントに車両がいる人）にだけ送る</li>
 * <li>前に送った内容と同じなら送らない。100tickに1回は念のため送る。新しく追跡を始めた人がいれば次は必ず送る
 * （出現のパケットにはロールや速度が入らないため）</li>
 * <li>プレイヤーが追跡の範囲に入ったかの調べ直しを、車両が4ブロック動いたときだけにする（バニラと同じ）。元は毎tick</li>
 * <li>座席（EntityFloor）も車両の入れ物で追跡し、車両に付いている間は位置を送らない（クライアントが車両の位置から計算し、
 * 届いた位置は捨てていた）。車両から外れている間は、動いたときだけ送る</li>
 * </ul>
 */
@Mixin(value = VehicleTrackerEntry.class, remap = false)
public abstract class MixinVehicleTrackerEntry_Packets extends EntityTrackerEntry {

    @Unique
    private static final int xenon$KEEPALIVE_TICKS = 100;

    @Unique
    private PacketVehicleMovement xenon$lastSent;

    @Unique
    private int xenon$lastSentTicks;

    @Unique
    private boolean xenon$forceSend = true;

    @Unique
    private boolean xenon$sentThisTick;

    @Unique
    private double xenon$lastMotionX, xenon$lastMotionY, xenon$lastMotionZ;

    @Unique
    private boolean xenon$partAttached;

    public MixinVehicleTrackerEntry_Packets(Entity entity, int range, int frequency, boolean velocity) {
        super(entity, range, frequency, velocity);
    }

    /** プレイヤーの追跡の調べ直しは、4ブロック（距離の2乗で16）動いてから */
    @ModifyConstant(
        method = "sendLocationToAllClients(Ljava/util/List;)V",
        constant = @Constant(doubleValue = 0.0D),
        remap = true)
    private double xenon$recheckDistance(double original) {
        return 16.0D;
    }

    @WrapOperation(
        method = "sendLocationToAllClients(Ljava/util/List;)V",
        at = @At(
            value = "INVOKE",
            target = "Lcpw/mods/fml/common/network/simpleimpl/SimpleNetworkWrapper;sendToAll(Lcpw/mods/fml/common/network/simpleimpl/IMessage;)V",
            remap = false),
        remap = true)
    private void xenon$sendToTrackers(SimpleNetworkWrapper wrapper, IMessage message, Operation<Void> original) {
        PacketVehicleMovement packet = (PacketVehicleMovement) message;
        boolean motionChanged = false;
        if (this.myEntity instanceof EntityVehicle) {
            motionChanged = this.myEntity.motionX != this.xenon$lastMotionX
                || this.myEntity.motionY != this.xenon$lastMotionY
                || this.myEntity.motionZ != this.xenon$lastMotionZ;
        }
        boolean send = motionChanged || this.xenon$forceSend
            || this.xenon$lastSent == null
            || !xenon$same(packet, this.xenon$lastSent)
            || this.ticks - this.xenon$lastSentTicks >= xenon$KEEPALIVE_TICKS;
        this.xenon$sentThisTick = send;
        if (!send) return;
        this.xenon$lastSent = packet;
        this.xenon$lastSentTicks = this.ticks;
        this.xenon$forceSend = false;
        this.xenon$lastMotionX = this.myEntity.motionX;
        this.xenon$lastMotionY = this.myEntity.motionY;
        this.xenon$lastMotionZ = this.myEntity.motionZ;
        if (!this.trackingPlayers.isEmpty()) this.func_151259_a(wrapper.getPacketFrom(packet));
    }

    /** 速度のパケット（EntityVehicleだけ）は、位置を送ったときだけ送る */
    @WrapOperation(
        method = "sendLocationToAllClients(Ljava/util/List;)V",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/entity/vehicle/VehicleTrackerEntry;func_151259_a(Lnet/minecraft/network/Packet;)V"),
        remap = true)
    private void xenon$velocityWithPosition(VehicleTrackerEntry self, Packet packet, Operation<Void> original) {
        if (packet instanceof S12PacketEntityVelocity && !this.xenon$sentThisTick) return;
        original.call(self, packet);
    }

    /** 座席など車両の部品：車両に付いている間は送らず、外れている間は動いたときだけ送る */
    @Inject(method = "sendLocationToAllClients(Ljava/util/List;)V", at = @At("TAIL"), remap = true)
    private void xenon$partLocation(List<?> players, CallbackInfo ci) {
        if (!(this.myEntity instanceof EntityVehiclePart) || this.myEntity.ridingEntity != null) return;
        // 元の処理の終わりで ticks は1つ進んでいる
        if ((this.ticks - 1) % this.updateFrequency != 0) return;
        EntityVehiclePart part = (EntityVehiclePart) this.myEntity;
        int x = part.myEntitySize.multiplyBy32AndRound(part.posX);
        int y = MathHelper.floor_double(part.posY * 32.0D);
        int z = part.myEntitySize.multiplyBy32AndRound(part.posZ);
        int yaw = MathHelper.floor_float(part.rotationYaw * 256.0F / 360.0F);
        int pitch = MathHelper.floor_float(part.rotationPitch * 256.0F / 360.0F);
        boolean moved = x != this.lastScaledXPosition || y != this.lastScaledYPosition
            || z != this.lastScaledZPosition
            || yaw != this.lastYaw
            || pitch != this.lastPitch;
        this.lastScaledXPosition = x;
        this.lastScaledYPosition = y;
        this.lastScaledZPosition = z;
        this.lastYaw = yaw;
        this.lastPitch = pitch;
        if (VehiclePackets.attached(part)) {
            this.xenon$partAttached = true;
            return;
        }
        if (moved || this.xenon$partAttached || this.xenon$forceSend) {
            this.xenon$partAttached = false;
            this.xenon$forceSend = false;
            this.func_151259_a(new S18PacketEntityTeleport(part.getEntityId(), x, y, z, (byte) yaw, (byte) pitch));
        }
    }

    /** 新しく追跡を始めた人がいれば、次の周期で必ず位置を送る */
    @Inject(
        method = "tryStartWachingThis(Lnet/minecraft/entity/player/EntityPlayerMP;)V",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/Set;add(Ljava/lang/Object;)Z",
            shift = At.Shift.AFTER,
            remap = false),
        remap = true)
    private void xenon$newWatcher(EntityPlayerMP player, CallbackInfo ci) {
        this.xenon$forceSend = true;
    }

    /** 差し替えをIDの表から引いて行い、座席も差し替える */
    @Inject(method = "trackingVehicle(Lnet/minecraft/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private static void xenon$track(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(VehiclePackets.track(entity));
    }

    @Unique
    private static boolean xenon$same(PacketVehicleMovement a, PacketVehicleMovement b) {
        return a.entityId == b.entityId && a.type == b.type
            && a.trainX == b.trainX
            && a.trainY == b.trainY
            && a.trainZ == b.trainZ
            && Float.floatToIntBits(a.trainYaw) == Float.floatToIntBits(b.trainYaw)
            && Float.floatToIntBits(a.trainPitch) == Float.floatToIntBits(b.trainPitch)
            && Float.floatToIntBits(a.trainRoll) == Float.floatToIntBits(b.trainRoll)
            && Float.floatToIntBits(a.trainSpeed) == Float.floatToIntBits(b.trainSpeed);
    }
}
