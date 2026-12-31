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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.goal.Goal;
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

import java.util.List;
import java.util.EnumSet;
import java.util.Optional;

public final class PalaeoniscumEntity extends Animal implements Bucketable {
    private static final int BABY_AGE_TICKS = 24_000;
    private static final EntityDataAccessor<Integer> COLOR_VARIANT =
            SynchedEntityData.defineId(PalaeoniscumEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FROM_BUCKET =
            SynchedEntityData.defineId(PalaeoniscumEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SPECIAL_IDLE =
            SynchedEntityData.defineId(PalaeoniscumEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SPECIAL_IDLE_START =
            SynchedEntityData.defineId(PalaeoniscumEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ATTACKING =
            SynchedEntityData.defineId(PalaeoniscumEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ATTACK_START_TICK =
            SynchedEntityData.defineId(PalaeoniscumEntity.class, EntityDataSerializers.INT);

    private int nextSchoolCheck;
    private int nextLandSkip;
    private int ticksWithoutWater;
    private int nextSpecialIdleAt;
    private int retreatUntilTick;
    private int nextRetreatPath;
    private int targetLostSightTicks;
    private Boolean lastBabyCombatState;
    private Boolean lastWaterMovementState;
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
        this.updateAgeCombatAttributes();
        this.updateMovementMode();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(COLOR_VARIANT, 0);
        this.entityData.define(FROM_BUCKET, false);
        this.entityData.define(SPECIAL_IDLE, false);
        this.entityData.define(SPECIAL_IDLE_START, 0);
        this.entityData.define(ATTACKING, false);
        this.entityData.define(ATTACK_START_TICK, 0);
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

    public boolean isAttackAnimating() {
        return this.entityData.get(ATTACKING);
    }

    public float getAttackAnimationSeconds(float partialTick) {
        return Mth.clamp(
                (this.tickCount + partialTick - this.entityData.get(ATTACK_START_TICK)) / 20.0F,
                0.0F,
                0.75F
        );
    }

    private void startAttackAnimation() {
        this.entityData.set(ATTACK_START_TICK, this.tickCount);
        this.entityData.set(ATTACKING, true);
    }

    private void updateAttackAnimation() {
        if (this.isAttackAnimating()
                && this.tickCount - this.entityData.get(ATTACK_START_TICK) >= 15) {
            this.entityData.set(ATTACKING, false);
        }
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
        this.goalSelector.addGoal(1, new PalaeoniscumRetreatGoal(this));
        this.goalSelector.addGoal(2, new PalaeoniscumDelayedAttackGoal(this));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.2D, Ingredient.of(Items.COD, Items.SALMON), false));
        this.goalSelector.addGoal(4, new BreedGoal(this, 1.0D));
        this.goalSelector.addGoal(5, new RandomSwimmingGoal(this, 1.0D, 40));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    private void tickBreathing() {
        if (this.isInWater()) {
            this.ticksWithoutWater = 0;
            return;
        }

        this.ticksWithoutWater++;
        if (this.ticksWithoutWater >= 300 && (this.ticksWithoutWater - 300) % 20 == 0) {
            this.hurt(this.damageSources().drown(), 2.0F);
        }
    }

    private void updateAgeCombatAttributes() {
        boolean baby = this.isBaby();
        if (this.lastBabyCombatState != null && this.lastBabyCombatState == baby) {
            return;
        }
        var attack = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack == null) {
            return;
        }
        this.lastBabyCombatState = baby;
        attack.setBaseValue(baby ? 1.0D : 2.0D);
    }

    private void updateMovementMode() {
        boolean inWater = this.isInWater();
        if (this.lastWaterMovementState != null && this.lastWaterMovementState == inWater) {
            return;
        }
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement == null) {
            return;
        }
        this.lastWaterMovementState = inWater;
        movement.setBaseValue(inWater ? 0.10D : 0.11D);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide
                && source.getEntity() instanceof LivingEntity attacker
                && attacker.isAlive() && attacker != this && !(attacker instanceof PalaeoniscumEntity)) {
            this.setTarget(attacker);
            for (PalaeoniscumEntity other : this.level().getEntitiesOfClass(
                    PalaeoniscumEntity.class,
                    this.getBoundingBox().inflate(16.0D),
                    fish -> fish != this && fish.isAlive() && fish.hasLineOfSight(attacker)
            )) {
                other.setTarget(attacker);
            }
        }
        return damaged;
    }

    private void updateCombatTargetVisibility() {
        LivingEntity target = this.getTarget();
        if (target == null) {
            this.targetLostSightTicks = 0;
            return;
        }
        if (!target.isAlive() || target instanceof PalaeoniscumEntity
                || this.distanceToSqr(target) > 256.0D) {
            this.setTarget(null);
            this.targetLostSightTicks = 0;
            return;
        }
        if (this.hasLineOfSight(target)) {
            this.targetLostSightTicks = 0;
        } else if (++this.targetLostSightTicks >= 140) {
            this.setTarget(null);
            this.targetLostSightTicks = 0;
        }
    }

    private boolean isRetreating() {
        return this.retreatUntilTick > this.tickCount;
    }

    private void beginCombatRetreat() {
        this.retreatUntilTick = this.tickCount + 23 + this.random.nextInt(13);
        this.nextRetreatPath = 0;
        this.getNavigation().stop();
    }

    private void tickCombatRetreat() {
        LivingEntity target = this.getTarget();
        if (!this.isRetreating()) {
            this.retreatUntilTick = 0;
            return;
        }
        if (target == null || !target.isAlive()) {
            this.retreatUntilTick = 0;
            return;
        }
        if (this.distanceToSqr(target) > 196.0D) {
            this.getNavigation().stop();
            return;
        }
        if (this.tickCount < this.nextRetreatPath && !this.getNavigation().isDone()) {
            return;
        }
        this.nextRetreatPath = this.tickCount + 8;
        double dx = this.getX() - target.getX();
        double dz = this.getZ() - target.getZ();
        double baseAngle = Math.atan2(dz, dx);
        double spread = Math.toRadians((this.random.nextDouble() * 2.0D - 1.0D) * 110.0D);
        double radius = 4.0D + this.random.nextDouble() * 2.0D;
        double angle = baseAngle + spread;
        double x = target.getX() + Math.cos(angle) * radius;
        double z = target.getZ() + Math.sin(angle) * radius;
        BlockPos destination = this.findRetreatWater(BlockPos.containing(x, target.getY(), z));
        if (destination != null) {
            this.getNavigation().moveTo(
                    destination.getX() + 0.5D,
                    destination.getY() + 0.5D,
                    destination.getZ() + 0.5D,
                    1.0D
            );
        } else {
            this.getNavigation().stop();
        }
    }

    private BlockPos findRetreatWater(BlockPos center) {
        for (int radius = 0; radius <= 8; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (radius > 0 && Math.abs(x) != radius && Math.abs(z) != radius) {
                        continue;
                    }
                    for (int dy = -5; dy <= 5; dy++) {
                        BlockPos pos = center.offset(x, dy, z);
                        if (this.level().getFluidState(pos).is(FluidTags.WATER)
                                && this.level().getBlockState(pos).getCollisionShape(this.level(), pos).isEmpty()) {
                            return pos;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static final class PalaeoniscumRetreatGoal extends Goal {
        private final PalaeoniscumEntity fish;

        private PalaeoniscumRetreatGoal(PalaeoniscumEntity fish) {
            this.fish = fish;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.fish.getTarget();
            return this.fish.isRetreating() && target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.fish.getTarget();
            return this.fish.isRetreating() && target != null && target.isAlive();
        }

        @Override
        public void start() {
            this.fish.nextRetreatPath = 0;
        }

        @Override
        public void tick() {
            this.fish.tickCombatRetreat();
        }

        @Override
        public void stop() {
            this.fish.getNavigation().stop();
        }
    }

    private static final class PalaeoniscumDelayedAttackGoal extends Goal {
        private final PalaeoniscumEntity fish;
        private int attackTicks = -1;

        private PalaeoniscumDelayedAttackGoal(PalaeoniscumEntity fish) {
            this.fish = fish;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.fish.getTarget();
            return target != null && target.isAlive() && !(target instanceof PalaeoniscumEntity)
                    && !this.fish.isRetreating();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.fish.getTarget();
            return target != null && target.isAlive() && !(target instanceof PalaeoniscumEntity)
                    && this.fish.distanceToSqr(target) <= 256.0D
                    && !this.fish.isRetreating();
        }

        @Override
        public void start() {
            this.attackTicks = -1;
        }

        @Override
        public void stop() {
            this.attackTicks = -1;
            this.fish.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = this.fish.getTarget();
            if (target == null || !target.isAlive()) {
                return;
            }
            this.fish.getLookControl().setLookAt(target, 90.0F, 90.0F);
            this.fish.getNavigation().moveTo(target, this.fish.isBaby() ? 1.45D : 1.35D);

            if (this.attackTicks >= 0) {
                this.attackTicks++;
                if (this.attackTicks == 5 && this.isWithinAttackReach(target) && this.isFacingTarget(target)) {
                    if (this.fish.doHurtTarget(target)) {
                        this.fish.beginCombatRetreat();
                    }
                }
                if (this.attackTicks >= 15) {
                    this.attackTicks = -1;
                }
                return;
            }

            if (this.isWithinAttackReach(target) && this.isFacingTarget(target)) {
                this.attackTicks = 0;
                this.fish.startAttackAnimation();
                this.fish.swing(InteractionHand.MAIN_HAND);
            }
        }

        private boolean isWithinAttackReach(LivingEntity target) {
            double baseReach = this.fish.getBbWidth() * 2.0D
                    * this.fish.getBbWidth() * 2.0D + target.getBbWidth();
            double multiplier = this.fish.isBaby() ? 2.1D : 2.0D;
            return this.fish.distanceToSqr(target) <= baseReach * multiplier;
        }

        private boolean isFacingTarget(LivingEntity target) {
            Vec3 direction = target.position().subtract(this.fish.position());
            if (direction.lengthSqr() < 1.0E-6D) {
                return true;
            }
            double dot = this.fish.getLookAngle().normalize().dot(direction.normalize());
            return dot >= Math.cos(Math.toRadians(80.0D));
        }
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isEffectiveAi() && this.isInWater()) {
            this.moveRelative(this.getSpeed() * (0.16F / 0.10F), travelVector);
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

        this.updateAgeCombatAttributes();
        this.updateMovementMode();
        this.tickBreathing();
        this.updateCombatTargetVisibility();
        this.updateAttackAnimation();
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
                this.getBoundingBox().inflate(3.0D, 4.0D, 3.0D),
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
            if (distanceSqr > 1.0E-5D && distanceSqr < 0.0225D) {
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
            child.lastBabyCombatState = null;
            child.updateAgeCombatAttributes();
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
        tag.putInt("TicksWithoutWater", this.ticksWithoutWater);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setVariant(tag.getInt("PalaeoniscumVariant"));
        this.setFromBucket(tag.getBoolean("FromBucket"));
        this.ticksWithoutWater = Math.max(0, Math.min(300, tag.getInt("TicksWithoutWater")));
        this.lastBabyCombatState = null;
        this.lastWaterMovementState = null;
        this.updateAgeCombatAttributes();
        this.updateMovementMode();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.11D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }
}
