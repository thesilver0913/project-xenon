package io.github.thesilver0913.xenon.mixins.serverfix;

import java.util.Map;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import jp.ngt.rtm.entity.train.util.Formation;
import jp.ngt.rtm.entity.train.util.FormationManager;

/**
 * 編成IDの重なりを直す（管理者のフォークから移した。Nishi0622さん作）。
 * <p>
 * 元は今の時刻（ミリ秒）をそのままIDにしていたので、同じミリ秒に複数の編成ができるとIDが重なり、
 * 保存の後で別の編成と混ざった。時刻を元にしつつ、前に出したIDより大きく、使われていないIDを返す。
 * IDの形（時刻のミリ秒に近い数）は変わらないので、保存データはそのまま。
 */
@Mixin(value = FormationManager.class, remap = false)
public abstract class MixinFormationManager_UniqueId {

    @Shadow
    @Final
    private Map<Long, Formation> formationMap;

    @Unique
    private long xenon$lastFormationId;

    @Inject(method = "getNewFormationId()J", at = @At("HEAD"), cancellable = true)
    private void xenon$uniqueId(CallbackInfoReturnable<Long> cir) {
        long id = System.currentTimeMillis();
        if (id <= this.xenon$lastFormationId) id = this.xenon$lastFormationId + 1L;
        while (this.formationMap.containsKey(id)) ++id;
        this.xenon$lastFormationId = id;
        cir.setReturnValue(id);
    }
}
