package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class AnurognathusEntity extends FlyingCreatureEntity {
    private BlockPos restingPosition;
    private int nextPerchSearch;
    private int nextPollination;

    public AnurognathusEntity(EntityType<? extends AnurognathusEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            return;
        }

        long dayTime = this.level().getDayTime() % 24000L;
        boolean night = dayTime >= 13000L && dayTime < 23000L;

        if (night) {
            this.wakeForNight();
            if (this.tickCount >= this.nextPollination) {
                this.nextPollination = this.tickCount + 200;
                this.spreadNearbyFlower();
            }
            return;
        }

        if (this.restingPosition != null) {
            BlockState leaf = this.level().getBlockState(this.restingPosition);
            if (!leaf.is(BlockTags.LEAVES)) {
                this.restingPosition = null;
                this.setNoAi(false);
            } else {
                this.holdPosition();
                return;
            }
        }

        if (this.tickCount >= this.nextPerchSearch) {
            this.nextPerchSearch = this.tickCount + 40;
            BlockPos target = this.findCanopyPosition();
            if (target != null) {
                this.getNavigation().moveTo(
                        target.getX() + 0.5D,
                        target.getY() + 0.15D,
                        target.getZ() + 0.5D,
                        1.0D
                );
            }
        }

        if (this.restingPosition == null && this.getNavigation().isDone()) {
            BlockPos above = this.blockPosition().above();
            BlockPos leaves = this.findLeafAt(above);
            if (leaves != null && this.distanceToSqr(Vec3.atCenterOf(leaves.below())) < 1.2D) {
                this.restingPosition = leaves;
                this.holdPosition();
            }
        }
    }

    private void wakeForNight() {
        if (this.isNoAi()) {
            this.setNoAi(false);
        }
        if (this.restingPosition != null) {
            this.restingPosition = null;
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
        }
        this.setNoGravity(true);
    }

    private void holdPosition() {
        this.getNavigation().stop();
        this.setNoGravity(true);
        this.setNoAi(true);
        this.setDeltaMovement(Vec3.ZERO);
        this.setXRot(0.0F);
    }

    private BlockPos findCanopyPosition() {
        BlockPos origin = this.blockPosition();
        for (int radius = 2; radius <= 10; radius += 2) {
            for (int x = -radius; x <= radius; x += 2) {
                for (int z = -radius; z <= radius; z += 2) {
                    for (int y = 2; y <= 10; y += 2) {
                        BlockPos leaf = origin.offset(x, y, z);
                        BlockPos perch = leaf.below();
                        if (this.level().getBlockState(leaf).is(BlockTags.LEAVES)
                                && this.level().getBlockState(perch).isAir()) {
                            return perch;
                        }
                    }
                }
            }
        }
        return null;
    }

    private BlockPos findLeafAt(BlockPos pos) {
        BlockPos current = pos;
        for (int i = 0; i < 3; i++) {
            if (this.level().getBlockState(current).is(BlockTags.LEAVES)) {
                return current;
            }
            current = current.above();
        }
        return null;
    }

    private void spreadNearbyFlower() {
        BlockPos origin = this.blockPosition();
        for (int i = 0; i < 12; i++) {
            BlockPos pos = origin.offset(
                    this.random.nextInt(11) - 5,
                    this.random.nextInt(5) - 3,
                    this.random.nextInt(11) - 5
            );
            BlockState flower = this.level().getBlockState(pos);
            if (!flower.is(BlockTags.FLOWERS) || this.random.nextFloat() >= 0.15F) {
                continue;
            }

            BlockPos target = pos.offset(
                    this.random.nextInt(5) - 2,
                    0,
                    this.random.nextInt(5) - 2
            );
            if (!this.level().isEmptyBlock(target) || !flower.canSurvive(this.level(), target)) {
                continue;
            }

            this.level().setBlock(target, flower, 3);
            return;
        }
    }
}
