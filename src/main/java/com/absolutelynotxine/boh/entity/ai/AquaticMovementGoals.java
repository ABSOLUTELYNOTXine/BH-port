package com.absolutelynotxine.boh.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public final class AquaticMovementGoals {
    private AquaticMovementGoals() {
    }

    public static final class RandomSwimGoal extends Goal {
        private final Mob mob;
        private final double speed;
        private final int horizontalDistance;
        private final int verticalDistance;
        private BlockPos destination;
        private int nextSearchTick;

        public RandomSwimGoal(
                Mob mob,
                double speed,
                int horizontalDistance,
                int verticalDistance
        ) {
            this.mob = mob;
            this.speed = speed;
            this.horizontalDistance = horizontalDistance;
            this.verticalDistance = verticalDistance;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!this.mob.isInWater() || this.mob.getTarget() != null
                    || this.mob.getNavigation().isInProgress()
                    || this.mob.tickCount < this.nextSearchTick) {
                return false;
            }

            this.destination = this.findWaterPosition();
            this.nextSearchTick = this.mob.tickCount + (this.destination == null ? 10 : 1);
            return this.destination != null;
        }

        private BlockPos findWaterPosition() {
            BlockPos origin = this.mob.blockPosition();
            for (int attempt = 0; attempt < 32; attempt++) {
                int x = this.mob.getRandom().nextInt(this.horizontalDistance * 2 + 1)
                        - this.horizontalDistance;
                int y = this.mob.getRandom().nextInt(this.verticalDistance * 2 + 1)
                        - this.verticalDistance;
                int z = this.mob.getRandom().nextInt(this.horizontalDistance * 2 + 1)
                        - this.horizontalDistance;
                if (x * x + y * y + z * z < 9) {
                    continue;
                }

                BlockPos candidate = origin.offset(x, y, z);
                if (!this.mob.level().hasChunkAt(candidate)
                        || !this.mob.level().getFluidState(candidate).is(FluidTags.WATER)
                        || !this.mob.level().getFluidState(candidate.above()).is(FluidTags.WATER)
                        || !this.mob.level().getBlockState(candidate)
                                .getCollisionShape(this.mob.level(), candidate).isEmpty()) {
                    continue;
                }
                if (this.mob.getNavigation().createPath(candidate, 0) != null) {
                    return candidate;
                }
            }
            return null;
        }

        @Override
        public void start() {
            this.moveToDestination();
        }

        @Override
        public void tick() {
            if (this.destination != null && this.mob.tickCount % 20 == 0) {
                this.moveToDestination();
            }
        }

        private void moveToDestination() {
            if (this.destination != null) {
                this.mob.getNavigation().moveTo(
                        this.destination.getX() + 0.5D,
                        this.destination.getY() + 0.5D,
                        this.destination.getZ() + 0.5D,
                        this.speed
                );
            }
        }

        @Override
        public boolean canContinueToUse() {
            return this.destination != null
                    && this.mob.isInWater()
                    && this.mob.getTarget() == null
                    && this.mob.getNavigation().isInProgress();
        }

        @Override
        public void stop() {
            this.destination = null;
            this.mob.getNavigation().stop();
        }
    }

    public static final class SwimWanderGoal extends Goal {
        private final Mob mob;
        private final double speed;
        private final double lookAhead;
        private final double startChance;
        private final int wanderTicks;
        private Vec3 direction = Vec3.ZERO;
        private int remainingTicks;

        public SwimWanderGoal(
                Mob mob,
                double speed,
                double lookAhead,
                double startChance,
                int wanderTicks
        ) {
            this.mob = mob;
            this.speed = speed;
            this.lookAhead = lookAhead;
            this.startChance = startChance;
            this.wanderTicks = wanderTicks;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!this.mob.isInWater() || this.mob.getTarget() != null
                    || this.mob.getNavigation().isInProgress()) {
                return false;
            }
            return this.mob.getRandom().nextDouble() < this.startChance;
        }

        @Override
        public void start() {
            this.remainingTicks = this.wanderTicks;
            this.chooseDirection();
            this.updateWantedPosition();
        }

        @Override
        public void tick() {
            if (--this.remainingTicks <= 0) {
                return;
            }
            Vec3 ahead = this.mob.position().add(this.direction.scale(this.lookAhead));
            BlockPos aheadBlock = BlockPos.containing(ahead);
            if (!this.isSwimmable(aheadBlock)) {
                this.chooseDirection();
            }
            this.updateWantedPosition();
        }

        private void chooseDirection() {
            double angle = this.mob.getRandom().nextDouble() * Math.PI * 2.0D;
            double vertical = (this.mob.getRandom().nextDouble() - 0.5D) * 0.35D;
            this.direction = new Vec3(Math.cos(angle), vertical, Math.sin(angle)).normalize();
        }

        private boolean isSwimmable(BlockPos pos) {
            return this.mob.level().hasChunkAt(pos)
                    && this.mob.level().getFluidState(pos).is(FluidTags.WATER)
                    && this.mob.level().getBlockState(pos)
                            .getCollisionShape(this.mob.level(), pos).isEmpty();
        }

        private void updateWantedPosition() {
            Vec3 destination = this.mob.position().add(this.direction.scale(this.lookAhead));
            this.mob.getMoveControl().setWantedPosition(
                    destination.x,
                    destination.y,
                    destination.z,
                    this.speed
            );
            this.mob.getLookControl().setLookAt(destination.x, destination.y, destination.z);
        }

        @Override
        public boolean canContinueToUse() {
            return this.remainingTicks > 0
                    && this.mob.isInWater()
                    && this.mob.getTarget() == null
                    && !this.mob.getNavigation().isInProgress();
        }

        @Override
        public void stop() {
            this.remainingTicks = 0;
            this.direction = Vec3.ZERO;
        }
    }

    public static final class SwimIdleGoal extends Goal {
        private final Mob mob;
        private final double successRate;
        private final int idleTicks;
        private int remainingTicks;
        private int nextAttemptTick;

        public SwimIdleGoal(Mob mob, double successRate, int idleTicks) {
            this.mob = mob;
            this.successRate = successRate;
            this.idleTicks = idleTicks;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!this.mob.isInWater() || this.mob.getTarget() != null
                    || this.mob.getNavigation().isInProgress()
                    || this.mob.tickCount < this.nextAttemptTick) {
                return false;
            }
            this.nextAttemptTick = this.mob.tickCount + 1;
            return this.mob.getRandom().nextDouble() < this.successRate;
        }

        @Override
        public void start() {
            this.remainingTicks = this.idleTicks;
            this.mob.getNavigation().stop();
            this.holdPosition();
        }

        @Override
        public void tick() {
            this.remainingTicks--;
            this.holdPosition();
        }

        private void holdPosition() {
            this.mob.getNavigation().stop();
            this.mob.setDeltaMovement(Vec3.ZERO);
            this.mob.getMoveControl().setWantedPosition(
                    this.mob.getX(),
                    this.mob.getY(),
                    this.mob.getZ(),
                    0.0D
            );
        }

        @Override
        public boolean canContinueToUse() {
            return this.remainingTicks > 0
                    && this.mob.isInWater()
                    && this.mob.getTarget() == null;
        }

        @Override
        public void stop() {
            this.remainingTicks = 0;
        }
    }
}