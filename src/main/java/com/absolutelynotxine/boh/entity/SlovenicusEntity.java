package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class SlovenicusEntity extends AquaticCreatureEntity {
    private BlockPos diggingTarget;
    private int diggingTicks;
    private int diggingCooldown;
    private int nextSearch;

    public SlovenicusEntity(EntityType<? extends SlovenicusEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 6.0F, 1.5D, 2.0D));
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Axolotl.class, 6.0F, 1.5D, 2.0D));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.diggingTarget != null) {
            this.updateDigging();
            return;
        }

        if (this.tickCount < this.nextSearch || this.tickCount < this.diggingCooldown) {
            return;
        }

        this.nextSearch = this.tickCount + 40;
        BlockPos target = this.findDiggingTarget();
        if (target == null) {
            return;
        }

        this.diggingTarget = target;
        this.getNavigation().moveTo(
                target.getX() + 0.5D,
                target.getY() + 1.0D,
                target.getZ() + 0.5D,
                1.0D
        );
    }

    private BlockPos findDiggingTarget() {
        BlockPos origin = this.blockPosition();
        for (int radius = 2; radius <= 8; radius += 2) {
            for (int x = -radius; x <= radius; x += 2) {
                for (int z = -radius; z <= radius; z += 2) {
                    for (int y = -3; y <= 2; y++) {
                        BlockPos pos = origin.offset(x, y, z);
                        if (!this.isDiggable(pos)) {
                            continue;
                        }
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    private boolean isDiggable(BlockPos pos) {
        boolean block = this.level().getBlockState(pos).is(Blocks.SAND)
                || this.level().getBlockState(pos).is(Blocks.RED_SAND)
                || this.level().getBlockState(pos).is(Blocks.GRAVEL)
                || this.level().getBlockState(pos).is(Blocks.CLAY);
        return block && this.level().getFluidState(pos.above()).is(net.minecraft.tags.FluidTags.WATER);
    }

    private void updateDigging() {
        BlockPos target = this.diggingTarget;
        if (target == null || !this.isDiggable(target)) {
            this.finishDigging();
            return;
        }

        double distance = this.distanceToSqr(Vec3.atCenterOf(target.above()));
        if (distance > 9.0D) {
            this.getNavigation().moveTo(
                    target.getX() + 0.5D,
                    target.getY() + 1.0D,
                    target.getZ() + 0.5D,
                    1.0D
            );
            return;
        }

        this.getNavigation().stop();
        this.diggingTicks++;
        if (this.diggingTicks == 10) {
            ItemStack loot = new ItemStack(this.random.nextBoolean() ? Items.STICK : Items.GOLD_NUGGET);
            ItemEntity item = new ItemEntity(
                    this.level(),
                    target.getX() + 0.5D,
                    target.getY() + 1.1D,
                    target.getZ() + 0.5D,
                    loot
            );
            this.level().addFreshEntity(item);
        }

        if (this.diggingTicks >= 30) {
            this.finishDigging();
        }
    }

    private void finishDigging() {
        this.diggingTarget = null;
        this.diggingTicks = 0;
        this.diggingCooldown = this.tickCount + 200 + this.random.nextInt(201);
        this.getNavigation().stop();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.1D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }
}
