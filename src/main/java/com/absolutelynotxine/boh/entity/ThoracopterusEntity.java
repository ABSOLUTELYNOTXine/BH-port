package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class ThoracopterusEntity extends AquaticCreatureEntity {
    private static final EntityDataAccessor<Integer> BEDROCK_BASE_VARIANT =
            SynchedEntityData.defineId(ThoracopterusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BEDROCK_EYE_VARIANT =
            SynchedEntityData.defineId(ThoracopterusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BEDROCK_FIN_VARIANT =
            SynchedEntityData.defineId(ThoracopterusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BEDROCK_TAIL_VARIANT =
            SynchedEntityData.defineId(ThoracopterusEntity.class, EntityDataSerializers.INT);
    private int glideTicks;
    private int nextLeapTick;
    private boolean clearedWater;

    public ThoracopterusEntity(EntityType<? extends ThoracopterusEntity> type, Level level) {
        super(type, level);
        this.nextLeapTick = 100 + this.random.nextInt(120);
        if (!level.isClientSide) {
            this.entityData.set(BEDROCK_BASE_VARIANT, this.random.nextInt(11));
            this.entityData.set(BEDROCK_EYE_VARIANT, this.random.nextInt(6));
            this.entityData.set(BEDROCK_FIN_VARIANT, this.random.nextInt(10));
            this.entityData.set(BEDROCK_TAIL_VARIANT, this.random.nextInt(10));
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BEDROCK_BASE_VARIANT, 0);
        this.entityData.define(BEDROCK_EYE_VARIANT, 0);
        this.entityData.define(BEDROCK_FIN_VARIANT, 0);
        this.entityData.define(BEDROCK_TAIL_VARIANT, 0);
    }

    public int getBedrockBaseVariant() {
        return this.entityData.get(BEDROCK_BASE_VARIANT);
    }

    public int getBedrockEyeVariant() {
        return this.entityData.get(BEDROCK_EYE_VARIANT);
    }

    public int getBedrockFinVariant() {
        return this.entityData.get(BEDROCK_FIN_VARIANT);
    }

    public int getBedrockTailVariant() {
        return this.entityData.get(BEDROCK_TAIL_VARIANT);
    }

    public boolean isGliding() {
        return this.glideTicks > 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.glideTicks > 0) {
            this.glideTicks--;
            if (!this.isInWater()) {
                this.clearedWater = true;
            }

            if (this.glideTicks <= 0
                    || this.clearedWater && (this.isInWater() || this.onGround())) {
                this.finishGlide();
                return;
            }

            Vec3 movement = this.getDeltaMovement();
            double horizontalSpeed = movement.horizontalDistance();
            float pitch = (float) -Math.toDegrees(Math.atan2(movement.y, Math.max(horizontalSpeed, 0.001D)));
            this.setXRot(Mth.approachDegrees(this.getXRot(), pitch, 3.0F));
            this.setDeltaMovement(
                    movement.x * 0.992D,
                    Math.max(movement.y - 0.016D, -0.12D),
                    movement.z * 0.992D
            );
            this.hasImpulse = true;
            return;
        }

        if (this.tickCount < this.nextLeapTick || !this.isInWater()) {
            return;
        }

        if (this.findWaterSurface() == null) {
            this.nextLeapTick = this.tickCount + 20;
            return;
        }

        this.startGlide();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("GlideTicks", this.glideTicks);
        tag.putInt("BedrockBaseVariant", this.getBedrockBaseVariant());
        tag.putInt("BedrockEyeVariant", this.getBedrockEyeVariant());
        tag.putInt("BedrockFinVariant", this.getBedrockFinVariant());
        tag.putInt("BedrockTailVariant", this.getBedrockTailVariant());
        tag.putBoolean("ClearedWater", this.clearedWater);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.glideTicks = tag.getInt("GlideTicks");
        this.entityData.set(BEDROCK_BASE_VARIANT, Math.floorMod(tag.getInt("BedrockBaseVariant"), 11));
        this.entityData.set(BEDROCK_EYE_VARIANT, Math.floorMod(tag.getInt("BedrockEyeVariant"), 6));
        this.entityData.set(BEDROCK_FIN_VARIANT, Math.floorMod(tag.getInt("BedrockFinVariant"), 10));
        this.entityData.set(BEDROCK_TAIL_VARIANT, Math.floorMod(tag.getInt("BedrockTailVariant"), 10));
        this.clearedWater = tag.getBoolean("ClearedWater");
        if (this.glideTicks > 0) {
            this.setNoAi(true);
            this.setNoGravity(true);
        }
    }

    private BlockPos findWaterSurface() {
        BlockPos surface = this.blockPosition();
        for (int i = 0; i < 3 && !this.level().getFluidState(surface).is(FluidTags.WATER); i++) {
            surface = surface.below();
        }

        if (!this.level().getFluidState(surface).is(FluidTags.WATER)) {
            return null;
        }

        while (this.level().getFluidState(surface.above()).is(FluidTags.WATER)) {
            surface = surface.above();
        }

        BlockPos air = surface.above();
        return this.level().isEmptyBlock(air) && this.level().isEmptyBlock(air.above()) ? surface : null;
    }

    private void startGlide() {
        double yaw = Math.toRadians(this.getYRot());
        this.getNavigation().stop();
        this.setTarget(null);
        this.glideTicks = 36;
        this.clearedWater = false;
        this.setNoAi(true);
        this.setNoGravity(true);
        this.setDeltaMovement(
                -Math.sin(yaw) * 0.48D,
                0.62D,
                Math.cos(yaw) * 0.48D
        );
        this.hasImpulse = true;
    }

    private void finishGlide() {
        this.glideTicks = 0;
        this.clearedWater = false;
        this.setNoAi(false);
        this.setNoGravity(false);
        this.nextLeapTick = this.tickCount + 160 + this.random.nextInt(120);
    }
}
