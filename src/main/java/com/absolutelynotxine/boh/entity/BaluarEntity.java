package com.absolutelynotxine.boh.entity;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class BaluarEntity extends GroundCreatureEntity {
    private int nextShoulderSearch;

    public BaluarEntity(EntityType<? extends BaluarEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.getVehicle() instanceof Player rider) {
            if (rider.isShiftKeyDown() || rider.isInWater()) {
                Vec3 view = rider.getLookAngle();
                this.stopRiding();
                this.moveTo(
                        rider.getX() - view.x * 2.0D,
                        rider.getY(),
                        rider.getZ() - view.z * 2.0D,
                        this.getYRot(),
                        this.getXRot()
                );
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                this.nextShoulderSearch = this.tickCount + 100;
                return;
            }

            if (rider.getDeltaMovement().y < -0.2D) {
                rider.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 10, 0));
            }
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }

        if (!this.isTame()
                || this.isBaby()
                || this.isOrderedToSit()
                || this.isInWater()
                || this.tickCount < this.nextShoulderSearch) {
            return;
        }

        this.nextShoulderSearch = this.tickCount + 100;
        LivingEntity owner = this.getOwner();
        if (!(owner instanceof Player player)
                || !player.isAlive()
                || player.isSpectator()
                || player.isInWater()
                || !player.getPassengers().isEmpty()
                || this.distanceToSqr(player) > 256.0D) {
            return;
        }

        this.getNavigation().stop();
        this.startRiding(player, true);
    }

    @Override
    public boolean isSaddleable() {
        return false;
    }
}
