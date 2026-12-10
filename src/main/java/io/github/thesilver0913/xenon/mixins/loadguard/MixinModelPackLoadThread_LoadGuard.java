package io.github.thesilver0913.xenon.mixins.loadguard;

import java.io.File;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import io.github.thesilver0913.xenon.guard.LoadGuard;
import jp.ngt.rtm.modelpack.ModelPackLoadThread;
import jp.ngt.rtm.modelpack.ModelPackManager;

/**
 * C1：モデルの登録で例外が出たら、そのモデルだけ飛ばす（元はModelPackExceptionで起動ごと止まる）。
 * 登録はモデルセットを作り終えてから一覧に入れるので、失敗したモデルが中途半端に残ることはない。
 * メモリ不足などのVirtualMachineErrorは隠さず、元どおり外に出す。
 */
@Mixin(value = ModelPackLoadThread.class, remap = false)
public abstract class MixinModelPackLoadThread_LoadGuard {

    @WrapOperation(
        method = "lambda$null$1",
        at = @At(
            value = "INVOKE",
            target = "Ljp/ngt/rtm/modelpack/ModelPackManager;registerModelset(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;"))
    private String xenon$skipBrokenModel(ModelPackManager manager, String type, String json, Operation<String> original,
        @Local(argsOnly = true) File file) {
        try {
            return original.call(manager, type, json);
        } catch (VirtualMachineError e) {
            throw e;
        } catch (Exception | LinkageError e) {
            LoadGuard.recordFailure(file, e);
            return file != null ? file.getName() : "";
        }
    }
}
