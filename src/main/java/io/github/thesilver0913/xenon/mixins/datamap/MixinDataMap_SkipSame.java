package io.github.thesilver0913.xenon.mixins.datamap;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.item.Item;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.thesilver0913.xenon.server.ServerSwitches;
import jp.ngt.ngtlib.util.NGTUtil;
import jp.ngt.rtm.modelpack.state.DataEntry;
import jp.ngt.rtm.modelpack.state.DataEntryBoolean;
import jp.ngt.rtm.modelpack.state.DataEntryDouble;
import jp.ngt.rtm.modelpack.state.DataEntryInt;
import jp.ngt.rtm.modelpack.state.DataEntryString;
import jp.ngt.rtm.modelpack.state.DataMap;

/**
 * DataMapに同じ値を書き直したときは、送り直さない（{@code datamap_skip_same}、フォークから移した。Nishi0622さん作）。
 * <p>
 * サーバー：スクリプトが毎tick同じ値を書くと、そのたびに装置の更新パケット（中身はまるごと）が見ている人全員へ出て、
 * 受け取ったプレイヤーの側で区画の作り直しが起きていた。前と同じ値なら何もしない。
 * <p>
 * プレイヤーの側：描画のスクリプトが毎フレーム同じ値を書くと、毎フレームサーバーへパケットが出ていた。
 * サーバーから届いている値と同じなら送らない。サーバーのスクリプトも同じ項目を書き換えていて値がそろわないときは、
 * 同じ値を送るのは1秒に1回までにする。
 * <p>
 * 比べるのは文字列・整数・小数・真偽だけ。ほかの種類（リストなど）は今までどおり毎回送る。
 */
@Mixin(value = DataMap.class, remap = false)
public abstract class MixinDataMap_SkipSame {

    @Unique
    private static final long xenon$RESEND_MILLIS = 1000L;

    @Shadow
    @SuppressWarnings("rawtypes")
    private HashMap map;

    @Shadow
    private Object entity;

    /** プレイヤーの側からサーバーへ最後に送った値と時刻 */
    @Unique
    private Map<Object, Object[]> xenon$lastSent;

    @Inject(
        method = "set(Ljp/ngt/rtm/modelpack/state/DataMap$DataKey;Ljp/ngt/rtm/modelpack/state/DataEntry;I)V",
        at = @At("HEAD"),
        cancellable = true)
    private void xenon$skipSame(@Coerce Object key, DataEntry<?> value, int flag, CallbackInfo ci) {
        boolean sync = (flag & DataMap.SYNC_FLAG) != 0;
        if (!sync || !ServerSwitches.dataMapSkipSame) return;
        boolean onServerSide = NGTUtil.isServer();
        Object old = this.map.get(key);
        if (onServerSide || this.entity == null || this.entity instanceof Item) {
            if (onServerSide && xenon$same(old, value)) ci.cancel();
            return;
        }
        // プレイヤーの側からサーバーへ送るとき
        if (xenon$same(old, value)) {
            ci.cancel();
            return;
        }
        if (this.xenon$lastSent == null) this.xenon$lastSent = new HashMap<>();
        long now = System.currentTimeMillis();
        Object[] sent = this.xenon$lastSent.get(key);
        if (sent != null && now - (Long) sent[1] < xenon$RESEND_MILLIS && xenon$same(sent[0], value)) {
            ci.cancel();
            return;
        }
        this.xenon$lastSent.put(key, new Object[] { value, now });
    }

    @Unique
    private static boolean xenon$same(Object oldObj, DataEntry<?> value) {
        if (!(oldObj instanceof DataEntry) || value == null) return false;
        DataEntry<?> old = (DataEntry<?>) oldObj;
        if (old.getClass() != value.getClass() || old.flag != value.flag) return false;
        if (value instanceof DataEntryString || value instanceof DataEntryInt
            || value instanceof DataEntryDouble
            || value instanceof DataEntryBoolean) {
            Object a = old.get();
            Object b = value.get();
            return a == null ? b == null : a.equals(b);
        }
        return false;
    }
}
