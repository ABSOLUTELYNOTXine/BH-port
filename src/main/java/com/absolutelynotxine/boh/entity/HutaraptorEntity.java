package com.absolutelynotxine.boh.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class HutaraptorEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Boolean> GLIDING =
            SynchedEntityData.defineId(HutaraptorEntity.class, EntityDataSerializers.BOOLEAN);

    public HutaraptorEntity(EntityType<? extends HutaraptorEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(GLIDING, false);
    }

    public boolean isGliding() {
        return this.entityData.get(GLIDING);
    }

    private void setGliding(boolean gliding) {
        this.entityData.set(GLIDING, gliding);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.onGround() || this.isInWater() || this.isPassenger()) {
            this.setGliding(false);
            return;
        }

        if (this.getControllingPassenger() instanceof Player rider
                && this.getDeltaMovement().y < -0.1D
                && rider.jumping) {
            Vec3 look = rider.getLookAngle();
            this.setDeltaMovement(look.x * 0.35D, -0.22D, look.z * 0.35D);
            this.hasImpulse = true;
            this.setGliding(true);
            return;
        }

        this.setGliding(false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.25D, true));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this,
                LivingEntity.class,
                10,
                true,
                false,
                this::canHunt
        ));
    }

    private boolean canHunt(LivingEntity target) {
        if (this.isTame() || !target.isAlive() || target == this || target instanceof Player) {
            return false;
        }
        return target instanceof Animal && (!(target instanceof GroundCreatureEntity ground) || !ground.isTame());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.ATTACK_DAMAGE, 16.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }
}
