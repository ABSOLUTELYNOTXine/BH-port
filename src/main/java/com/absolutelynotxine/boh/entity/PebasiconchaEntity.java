package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class PebasiconchaEntity extends GroundCreatureEntity {
    private int shellTicks;
    private int nextTrailTick;

    public PebasiconchaEntity(EntityType<? extends PebasiconchaEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.shellTicks > this.tickCount) {
            amount *= 0.25F;
        }

        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && !this.isDeadOrDying() && this.shellTicks <= this.tickCount) {
            this.shellTicks = this.tickCount + 60;
            this.setNoAi(true);
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
        }
        return damaged;
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            return;
        }

        if (this.shellTicks > 0 && this.tickCount >= this.shellTicks) {
            this.shellTicks = 0;
            this.setNoAi(false);
        }

        if (this.isNoAi()) {
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }

        if (this.tickCount >= this.nextTrailTick && this.onGround() && this.getDeltaMovement().horizontalDistanceSqr() > 0.0025D) {
            this.nextTrailTick = this.tickCount + 6;
            this.placeTrail();
        }
    }

    private void placeTrail() {
        BlockPos feet = this.blockPosition();
        BlockPos below = feet.below();
        BlockState floor = this.level().getBlockState(below);
        if (!this.level().isEmptyBlock(feet) || floor.isAir() || !floor.isSolid()) {
            return;
        }

        String path = BuiltInRegistries.BLOCK.getKey(floor.getBlock()).getPath();
        if (path.matches(".*(snow|leaves|carpet|slab|stairs|fence|wall|pane|farmland|dirt_path|trapdoor|chest).*")) {
            return;
        }

        this.level().setBlock(
                feet,
                ModBlocks.BLOCKS_BY_ID.get("slime_trail").get().defaultBlockState(),
                3
        );
    }
}
