package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class SacabambaspisEntity extends AquaticCreatureEntity {
    private int nextWaterSearch;

    public SacabambaspisEntity(EntityType<? extends SacabambaspisEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide || !this.onGround() || this.isInWater()) {
            return;
        }

        if (this.tickCount < this.nextWaterSearch) {
            return;
        }

        this.nextWaterSearch = this.tickCount + 10;
        BlockPos water = this.findNearestWater();
        double impulseX = (this.random.nextDouble() - 0.5D) * 0.12D;
        double impulseZ = (this.random.nextDouble() - 0.5D) * 0.12D;

        if (water != null) {
            double dx = water.getX() + 0.5D - this.getX();
            double dz = water.getZ() + 0.5D - this.getZ();
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance > 0.001D) {
                impulseX = dx / distance * 0.17D;
                impulseZ = dz / distance * 0.17D;
                float yaw = (float) (Math.atan2(-impulseX, impulseZ) * (180.0D / Math.PI));
                this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 6.0F));
                this.setYHeadRot(Mth.approachDegrees(this.getYHeadRot(), yaw, 8.0F));
            }
        }

        this.setDeltaMovement(this.getDeltaMovement().add(impulseX, 0.28D, impulseZ));
        this.level().playSound(
                null,
                this.blockPosition(),
                SoundEvents.COD_FLOP,
                SoundSource.NEUTRAL,
                0.8F,
                0.9F + this.random.nextFloat() * 0.3F
        );
        this.hasImpulse = true;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    private BlockPos findNearestWater() {
        BlockPos origin = this.blockPosition();
        for (int radius = 1; radius <= 16; radius++) {
            for (int step = 0; step < 16; step++) {
                double angle = step * Math.PI / 8.0D;
                int x = origin.getX() + (int) Math.round(Math.cos(angle) * radius);
                int z = origin.getZ() + (int) Math.round(Math.sin(angle) * radius);
                for (int y = 2; y >= -6; y--) {
                    BlockPos pos = new BlockPos(x, origin.getY() + y, z);
                    if (this.level().getFluidState(pos).is(FluidTags.WATER)) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }
}
