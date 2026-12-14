package io.github.thesilver0913.xenon.mixins.bogiecollide;

import java.util.List;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import jp.ngt.rtm.entity.EntityBumpingPost;
import jp.ngt.rtm.entity.train.EntityBogie;

/**
 * G1：台車の当たり判定（{@code updateCollision}）で、周りのエンティティを探すときに、相手にするもの
 * （台車・車止め・生き物）だけを集める。元は座席・車体なども含めて全部を集め、{@code collideWithEntities}
 * で種類を見て読み飛ばしていた。集める順番は元と同じなので、つなぐ相手・ぶつかる相手・その順番は変わらない。
 */
@Mixin(value = EntityBogie.class, remap = false)
public abstract class MixinEntityBogie_CollideFilter {

    @Unique
    private static final IEntitySelector xenon$TARGETS = e -> e instanceof EntityBogie || e instanceof EntityBumpingPost
        || e instanceof EntityLivingBase;

    @WrapOperation(
        method = "updateCollision",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;getEntitiesWithinAABBExcludingEntity(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;",
            remap = true),
        require = 1)
    private List<?> xenon$collectTargets(World world, Entity self, AxisAlignedBB box, Operation<List<?>> original) {
        if (world.isRemote) return original.call(world, self, box);
        return world.getEntitiesWithinAABBExcludingEntity(self, box, xenon$TARGETS);
    }
}
