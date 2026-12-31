package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.entity.control.CreatureSwimmingMoveControl;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

public final class PalaeoniscumEntity extends Animal implements Bucketable {
    private static final int BABY_AGE_TICKS = 24000;
    private static final EntityDataAccessor<Integer> COLOR_VARIANT =
            SynchedEntityData.defineId(PalaeoniscumEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FROM_BUCKET =
            SynchedEntityData.defineId(PalaeoniscumEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SPECIAL_IDLE =
            SynchedEntityData.defineId(PalaeoniscumEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SPECIAL_IDLE_START =
            SynchedEntityData.defineId(PalaeoniscumEntity.class, EntityDataSerializers.INT);

    private int nextSchoolCheck;
    private int nextLandSkip;
    private int nextSpecialIdleAt;
    private boolean yawSmoothingInitialized;
    private float smoothedYaw0;
    private float smoothedYaw1;
    private float smoothedYaw2;

    public PalaeoniscumEntity(EntityType<? extends PalaeoniscumEntity> type, Level level) {
        super(type, level);
        this.moveControl = new CreatureSwimmingMoveControl(this, 85, 10, 0.1F, 0.1F, true, 7.0F);
        if (!level.isClientSide) {
            this.setVariant(this.random.nextInt(5));
            if (this.random.nextInt(100) < 8) {
                this.setAge(-BABY_AGE_TICKS);
            }
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(COLOR_VARIANT, 0);
        this.entityData.define(FROM_BUCKET, false);
        this.entityData.define(SPECIAL_IDLE, false);
        this.entityData.define(SPECIAL_IDLE_START, 0);
    }

    public int getVariant() {
        return this.entityData.get(COLOR_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(COLOR_VARIANT, Math.max(0, Math.min(4, variant)));
    }

    public boolean isSpecialIdling() {
        return this.entityData.get(SPECIAL_IDLE);
    }

    public float getSpecialIdleSeconds(float partialTick) {
        return Mth.clamp(
                (this.tickCount + partialTick - this.entityData.get(SPECIAL_IDLE_START)) / 20.0F,
                0.0F,
                2.0F
        );
    }

    public float getRootYawLag() {
        return Mth.wrapDegrees(this.smoothedYaw0 - this.yBodyRot);
    }

    public float getTail1YawLag() {
        return -Mth.wrapDegrees(this.smoothedYaw0 - this.smoothedYaw1);
    }

    public float getTail2YawLag() {
        return -1.2F * Mth.wrapDegrees(this.smoothedYaw1 - this.smoothedYaw2);
    }

    private void updateYawSmoothing() {
        if (!this.yawSmoothingInitialized) {
            this.smoothedYaw0 = this.yBodyRot;
            this.smoothedYaw1 = this.yBodyRot;
            this.smoothedYaw2 = this.yBodyRot;
            this.yawSmoothingInitialized = true;
            return;
        }

        float firstBlend = 1.0F - (float) Math.exp(-9.0D * 0.05D);
        float secondBlend = 1.0F - (float) Math.exp(-6.0D * 0.05D);
        this.smoothedYaw0 = Mth.rotLerp(firstBlend, this.smoothedYaw0, this.yBodyRot);
        this.smoothedYaw1 = Mth.rotLerp(secondBlend, this.smoothedYaw1, this.smoothedYaw0);
        this.smoothedYaw2 = Mth.rotLerp(secondBlend, this.smoothedYaw2, this.smoothedYaw1);
    }

    private void updateSpecialIdle() {
        if (this.isSpecialIdling()) {
            int elapsed = this.tickCount - this.entityData.get(SPECIAL_IDLE_START);
            if (!this.isInWater() || this.getTarget() != null || elapsed >= 40) {
                this.entityData.set(SPECIAL_IDLE, false);
                this.nextSpecialIdleAt = this.tickCount + 1200;
            } else {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
            }
            return;
        }

        if (this.isInWater() && this.getTarget() == null && this.getNavigation().isDone()
                && this.tickCount >= this.nextSpecialIdleAt && this.random.nextFloat() < 0.002F) {
            this.entityData.set(SPECIAL_IDLE_START, this.tickCount);
            this.entityData.set(SPECIAL_IDLE, true);
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.2D, Ingredient.of(Items.COD, Items.SALMON), false));
        this.goalSelector.addGoal(4, new BreedGoal(this, 1.0D));
        this.goalSelector.addGoal(5, new RandomSwimmingGoal(this, 1.0D, 40));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isEffectiveAi() && this.isInWater()) {
            this.moveRelative(this.getSpeed() * (0.16F / 0.11F), travelVector);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.9D));
            if (this.getTarget() == null) {
                this.setDeltaMovement(this.getDeltaMovement().add(0.0D, -0.005D, 0.0D));
            }
            return;
        }
        super.travel(travelVector);
    }

    @Override
    public void tick() {
        super.tick();
        this.updateYawSmoothing();
        if (this.level().isClientSide) {
            return;
        }

        this.updateSpecialIdle();
        if (this.isSpecialIdling()) {
            return;
        }

        if (this.isInWater()) {
            this.updateSchooling();
        } else if (this.onGround()) {
            this.tryLandSkip();
        }
    }

    private void updateSchooling() {
        if (this.tickCount < this.nextSchoolCheck) {
            return;
        }
        this.nextSchoolCheck = this.tickCount + 10;
        if (this.random.nextFloat() < 0.05F) {
            return;
        }

        List<PalaeoniscumEntity> school = this.level().getEntitiesOfClass(
                PalaeoniscumEntity.class,
                this.getBoundingBox().inflate(3.0D, 2.0D, 3.0D),
                fish -> fish != this && fish.isAlive() && fish.isInWater()
        ).stream().limit(9).toList();

        if (school.size() < 3) {
            return;
        }

        Vec3 center = Vec3.ZERO;
        Vec3 separation = Vec3.ZERO;
        for (PalaeoniscumEntity fish : school) {
            center = center.add(fish.position());
            Vec3 offset = this.position().subtract(fish.position());
            double distanceSqr = offset.lengthSqr();
            if (distanceSqr > 1.0E-5D && distanceSqr < 1.0D) {
                separation = separation.add(offset.scale(1.0D / distanceSqr));
            }
        }
        center = center.scale(1.0D / school.size());
        Vec3 cohesion = center.subtract(this.position());
        Vec3 impulse = Vec3.ZERO;
        if (cohesion.lengthSqr() > 2.25D) {
            impulse = impulse.add(cohesion.normalize().scale(0.012D));
        }
        if (separation.lengthSqr() > 1.0E-5D) {
            impulse = impulse.add(separation.normalize().scale(0.015D));
        }
        if (impulse.lengthSqr() > 0.0D) {
            this.setDeltaMovement(this.getDeltaMovement().add(impulse));
            this.hasImpulse = true;
        }
    }

    private void tryLandSkip() {
        if (this.tickCount < this.nextLandSkip) {
            return;
        }
        this.nextLandSkip = this.tickCount + 10;

        BlockPos water = this.findNearestWater(16);
        Vec3 direction;
        if (water != null) {
            direction = new Vec3(
                    water.getX() + 0.5D - this.getX(),
                    0.0D,
                    water.getZ() + 0.5D - this.getZ()
            );
        } else {
            direction = new Vec3(
                    this.random.nextDouble() - 0.5D,
                    0.0D,
                    this.random.nextDouble() - 0.5D
            );
        }

        if (direction.lengthSqr() < 1.0E-5D) {
            return;
        }
        direction = direction.normalize();
        this.setYRot((float) (Math.atan2(-direction.x, direction.z) * (180.0D / Math.PI)));
        this.setYHeadRot(this.getYRot());
        this.setDeltaMovement(
                direction.x * 0.17D,
                0.28D,
                direction.z * 0.17D
        );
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

    private BlockPos findNearestWater(int range) {
        BlockPos origin = this.blockPosition();
        for (int radius = 1; radius <= range; radius++) {
            for (int step = 0; step < 16; step++) {
                double angle = step * (Math.PI / 8.0D);
                int x = origin.getX() + (int) Math.round(Math.cos(angle) * radius);
                int z = origin.getZ() + (int) Math.round(Math.sin(angle) * radius);
                for (int dy = 3; dy >= -8; dy--) {
                    BlockPos water = new BlockPos(x, origin.getY() + dy, z);
                    if (this.level().getFluidState(water).is(FluidTags.WATER)
                            && this.level().getBlockState(water.above()).isAir()) {
                        return water;
                    }
                }
            }
        }
        return null;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.COD);
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        PalaeoniscumEntity child = ModEntityTypes.PALA_EONISCUM.get().create(level);
        if (child != null) {
            child.setAge(-BABY_AGE_TICKS);
        }
        return child;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public MobType getMobType() {
        return MobType.WATER;
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return 6;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        Optional<InteractionResult> bucketResult = Bucketable.bucketMobPickup(player, hand, this);
        if (bucketResult.isPresent()) {
            return bucketResult.get();
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean fromBucket() {
        return this.entityData.get(FROM_BUCKET);
    }

    @Override
    public void setFromBucket(boolean fromBucket) {
        this.entityData.set(FROM_BUCKET, fromBucket);
        if (fromBucket) {
            this.setPersistenceRequired();
        }
    }

    @Override
    public void saveToBucketTag(ItemStack bucket) {
        Bucketable.saveDefaultDataToBucketTag(this, bucket);
        CompoundTag tag = bucket.getOrCreateTag();
        tag.putInt("PalaeoniscumVariant", this.getVariant());
        tag.putInt("PalaeoniscumAge", this.getAge());
    }

    @Override
    public void loadFromBucketTag(CompoundTag tag) {
        Bucketable.loadDefaultDataFromBucketTag(this, tag);
        this.setVariant(tag.getInt("PalaeoniscumVariant"));
        this.setAge(tag.getInt("PalaeoniscumAge"));
        this.setFromBucket(true);
    }

    @Override
    public ItemStack getBucketItemStack() {
        return new ItemStack(ModItems.CONTENT_ITEMS.get("palaeoniscum_bucket").get());
    }

    @Override
    public net.minecraft.sounds.SoundEvent getPickupSound() {
        return SoundEvents.BUCKET_FILL_FISH;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return this.fromBucket() || super.requiresCustomPersistence();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("PalaeoniscumVariant", this.getVariant());
        tag.putBoolean("FromBucket", this.fromBucket());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setVariant(tag.getInt("PalaeoniscumVariant"));
        this.setFromBucket(tag.getBoolean("FromBucket"));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.11D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }
}
