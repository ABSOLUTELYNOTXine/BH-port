package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class CrabEntity extends GroundCreatureEntity {
    private boolean buried;
    private int burrowTicks;
    private int nextBurrowCheck;

    public CrabEntity(EntityType<? extends GroundCreatureEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 6.0F, 1.2D, 1.7D));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.buried) {
            this.updateBurrow();
            return;
        }

        if (this.tickCount < this.nextBurrowCheck || !this.onGround()) {
            return;
        }

        this.nextBurrowCheck = this.tickCount + 10;
        Player threat = this.level().getNearestPlayer(this, 6.0D);
        if (threat != null && !threat.isCreative() && !threat.isSpectator() && this.canBurrowHere()) {
            this.enterBurrow();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return this.buried ? false : super.hurt(source, amount);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Buried", this.buried);
        tag.putInt("BurrowTicks", this.burrowTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.buried = tag.getBoolean("Buried");
        this.burrowTicks = tag.getInt("BurrowTicks");
        if (this.buried) {
            this.setInvisible(true);
            this.setNoAi(true);
            this.setNoGravity(true);
        }
    }

    private boolean canBurrowHere() {
        BlockPos floor = this.blockPosition().below();
        return this.level().getBlockState(floor).is(Blocks.SAND)
                || this.level().getBlockState(floor).is(Blocks.RED_SAND)
                || this.level().getBlockState(floor).is(Blocks.GRAVEL)
                || this.level().getBlockState(floor).is(Blocks.MUD);
    }

    private void enterBurrow() {
        this.buried = true;
        this.burrowTicks = 0;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.setInvisible(true);
        this.setNoAi(true);
        this.setNoGravity(true);
    }

    private void updateBurrow() {
        this.burrowTicks++;
        Player threat = this.level().getNearestPlayer(this, 8.0D);
        boolean threatened = threat != null && !threat.isCreative() && !threat.isSpectator();
        if (threatened) {
            this.burrowTicks = 0;
        }

        if (this.burrowTicks >= 100 || this.tickCount % 600 == 0) {
            this.buried = false;
            this.burrowTicks = 0;
            this.setInvisible(false);
            this.setNoAi(false);
            this.setNoGravity(false);
            this.nextBurrowCheck = this.tickCount + 100;
        } else {
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return GroundCreatureEntity.createAttributes(40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.12D);
    }
}
