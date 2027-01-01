package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import com.absolutelynotxine.boh.registry.ModSounds;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import com.absolutelynotxine.boh.entity.control.CreatureSwimmingMoveControl;
import com.absolutelynotxine.boh.entity.control.SmoothMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import com.absolutelynotxine.boh.entity.ai.AquaticMovementGoals;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumSet;

public final class SabertoothSalmonEntity extends PortedFishEntity {
    private static final int[] VARIANT_WEIGHTS = {18, 18, 16, 16, 16, 16};
    private static final Item[] ADULT_FOODS = {Items.BONE};
    private static final Item[] BABY_FOODS = {Items.ROTTEN_FLESH};
    private static final EntityDataAccessor<Boolean> CHASING =
            SynchedEntityData.defineId(SabertoothSalmonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHARGED =
            SynchedEntityData.defineId(SabertoothSalmonEntity.class, EntityDataSerializers.BOOLEAN);

    private int chaseTicks;
    private int surfaceLeapCooldown;
    private boolean flockLoner;
    private Boolean lastWaterState;

    public SabertoothSalmonEntity(EntityType<? extends SabertoothSalmonEntity> type, Level level) {
        super(type, level);
        this.flockLoner = !level.isClientSide && this.random.nextFloat() < 0.1F;
    }

    private boolean isFlockLoner() {
        return this.flockLoner;
    }

    private PathNavigation createLandNavigation(Level level) {
        GroundPathNavigation navigation = new GroundPathNavigation(this, level);
        navigation.setCanFloat(true);
        return navigation;
    }

    private PathNavigation createWaterNavigation(Level level) {
        AmphibiousPathNavigation navigation = new AmphibiousPathNavigation(this, level);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return this.createLandNavigation(level);
    }

    @Override
    protected int getMateGoalPriority() {
        return 2;
    }

    @Override
    public void tick() {
        super.tick();
        boolean inWater = this.isInWater();
        if (this.lastWaterState == null || this.lastWaterState != inWater) {
            this.lastWaterState = inWater;
            this.getNavigation().stop();
            this.navigation = inWater
                    ? this.createWaterNavigation(this.level())
                    : this.createLandNavigation(this.level());
            this.moveControl = inWater
                    ? new CreatureSwimmingMoveControl(this, 85, 10, 0.1F, 0.1F, true, 7.0F)
                    : new SmoothMoveControl(this, 7.0F);
        }
        if (!this.level().isClientSide) {
            if (this.surfaceLeapCooldown > 0) {
                this.surfaceLeapCooldown--;
            }
            if (this.tickCount % 20 == 0) {
                this.trySurfaceLeap();
            }
            if (!inWater && this.onGround()
                    && this.getNavigation().isInProgress()
                    && this.getDeltaMovement().horizontalDistanceSqr() > 0.0001D) {
                this.getJumpControl().jump();
            }
        }
    }

    private void trySurfaceLeap() {
        if (!this.isInWater() || this.getTarget() != null || this.surfaceLeapCooldown > 0) {
            return;
        }

        boolean playerHasFood = this.level().getEntitiesOfClass(
                Player.class,
                this.getBoundingBox().inflate(10.0D),
                player -> player.distanceToSqr(this) <= 100.0D
                        && (isLeapFood(player.getMainHandItem()) || isLeapFood(player.getOffhandItem()))
        ).size() > 0;
        if (playerHasFood) {
            return;
        }

        boolean nearbySalmon = this.level().getEntitiesOfClass(
                SabertoothSalmonEntity.class,
                this.getBoundingBox().inflate(2.5D),
                other -> other != this && other.isAlive() && other.distanceToSqr(this) <= 6.25D
        ).size() > 0;
        if (nearbySalmon) {
            return;
        }

        boolean nearSurface = false;
        for (int offset = 1; offset <= 4; offset++) {
            if (this.level().getBlockState(this.blockPosition().above(offset)).isAir()) {
                nearSurface = true;
                break;
            }
        }
        if (!nearSurface || this.getDeltaMovement().y >= 0.3D) {
            return;
        }

        net.minecraft.world.phys.Vec3 direction = this.getLookAngle();
        this.setDeltaMovement(this.getDeltaMovement().add(
                direction.x * 1.15D,
                1.5D,
                direction.z * 1.15D
        ));
        this.hasImpulse = true;
        this.surfaceLeapCooldown = 200;
    }

    private static boolean isLeapFood(net.minecraft.world.item.ItemStack stack) {
        return stack.is(Items.ROTTEN_FLESH) || stack.is(Items.BONE);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(CHASING, false);
        this.entityData.define(CHARGED, false);
    }

    @Override
    protected int getVariantCount() {
        return 6;
    }

    @Override
    protected int getSpawnVariant() {
        int roll = this.random.nextInt(100);
        int total = 0;
        for (int i = 0; i < VARIANT_WEIGHTS.length; i++) {
            total += VARIANT_WEIGHTS[i];
            if (roll < total) {
                return i;
            }
        }
        return VARIANT_WEIGHTS.length - 1;
    }

    @Override
    protected Item[] getAdultBreedingFoods() {
        return ADULT_FOODS;
    }

    @Override
    protected Item[] getBabyFoods() {
        return BABY_FOODS;
    }

    @Override
    protected float getAdultWidth() {
        return 1.30F;
    }

    @Override
    protected float getAdultHeight() {
        return 0.80F;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.5F, 0.4F)
                : EntityDimensions.scalable(1.3F, 0.8F);
    }

    @Override
    public ItemStack getBucketItemStack() {
        return new ItemStack(ModItems.CONTENT_ITEMS.get("saber_bucket").get());
    }

    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        boolean baby = this.isBaby();
        double visibleWidth = baby ? 3.0D : 6.0D;
        double visibleHeight = baby ? 1.5D : 2.5D;
        double visibleOffsetY = baby ? 0.25D : 0.75D;
        return net.minecraft.world.phys.AABB.ofSize(
                new net.minecraft.world.phys.Vec3(this.getX(), this.getY() + visibleOffsetY, this.getZ()),
                visibleWidth,
                visibleHeight,
                visibleWidth
        );
    }

    public boolean isChasing() {
        return this.entityData.get(CHASING);
    }

    public boolean isCharged() {
        return this.entityData.get(CHARGED);
    }

    private void setChasing(boolean chasing) {
        this.entityData.set(CHASING, chasing);
    }

    private void setCharged(boolean charged) {
        this.entityData.set(CHARGED, charged);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new MoveToWaterGoal(this));
        this.goalSelector.addGoal(1, new DryLandStrollGoal(this));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Axolotl.class, 6.0F, 1.5D, 2.0D));
        this.goalSelector.addGoal(2, new WaterAwareMeleeAttackGoal(this, 2.3D, true));
        this.goalSelector.addGoal(2, new WaterAwareMeleeAttackGoal(this, 1.0D, false));
        this.goalSelector.addGoal(2, new JuvenileFollowGoal(this));
        this.goalSelector.addGoal(2, new TemptGoal(
                this,
                1.2D,
                Ingredient.of(Items.BONE, Items.ROTTEN_FLESH),
                true
        ));
        this.goalSelector.addGoal(3, new AquaticMovementGoals.RandomSwimGoal(this, 1.0D, 16, 4));
        this.goalSelector.addGoal(4, new AquaticMovementGoals.SwimWanderGoal(
                this,
                1.0D,
                2.0D,
                0.1D,
                100
        ));
        this.goalSelector.addGoal(5, new SchoolGoal(this));
        this.goalSelector.addGoal(6, new AquaticMovementGoals.SwimIdleGoal(this, 0.1D, 100));
        this.targetSelector.addGoal(
                3,
                new HurtByTargetGoal(this).setAlertOthers(SabertoothSalmonEntity.class)
        );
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
        if (this.isBaby() || !target.isAlive() || target == this || target.getType() == this.getType()) {
            return false;
        }
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath();
        return target instanceof Player
                || id.equals("cod")
                || id.equals("tropical_fish")
                || id.equals("drowned")
                || id.equals("nautilus");
    }

    @Override
    protected void tickSpeciesBehavior() {
        AttributeInstance movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) {
            double speed = this.isInWater() ? 0.25D : 0.2D;
            movement.setBaseValue(speed);
        }

        LivingEntity target = this.getTarget();
        if (this.isBaby() || target == null || !target.isAlive()) {
            this.setChasing(false);
            this.setCharged(false);
            this.chaseTicks = 0;
            return;
        }

        if (this.isCharged()) {
            return;
        }
        if (!this.isChasing()) {
            this.setChasing(true);
            this.chaseTicks = 100;
            return;
        }

        if (--this.chaseTicks <= 0) {
            this.setChasing(false);
            this.setCharged(true);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        AttributeInstance attack = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.setBaseValue(this.isCharged() ? 8.0D : 4.0D);
        }

        boolean hit = super.doHurtTarget(target);

        if (attack != null) {
            attack.setBaseValue(4.0D);
        }
        if (hit && this.isCharged()) {
            this.setCharged(false);
            this.setChasing(true);
            this.chaseTicks = 100;
        }
        return hit;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 7.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.1D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ChaseTicks", this.chaseTicks);
        tag.putInt("SurfaceLeapCooldown", this.surfaceLeapCooldown);
        tag.putBoolean("FlockLoner", this.flockLoner);
        tag.putBoolean("IsChasing", this.isChasing());
        tag.putBoolean("IsCharged", this.isCharged());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.chaseTicks = Math.max(0, Math.min(100, tag.getInt("ChaseTicks")));
        this.surfaceLeapCooldown = Math.max(0, Math.min(200, tag.getInt("SurfaceLeapCooldown")));
        this.flockLoner = tag.getBoolean("FlockLoner");
        this.setChasing(tag.getBoolean("IsChasing"));
        this.setCharged(tag.getBoolean("IsCharged"));
    }

    private static final class JuvenileFollowGoal extends Goal {
        private final SabertoothSalmonEntity fish;
        private SabertoothSalmonEntity parent;
        private int nextSearchTick;

        private JuvenileFollowGoal(SabertoothSalmonEntity fish) {
            this.fish = fish;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!this.fish.isBaby() || this.fish.getTarget() != null
                    || this.fish.tickCount < this.nextSearchTick) {
                return false;
            }
            this.nextSearchTick = this.fish.tickCount + 20;
            this.parent = this.fish.level().getEntitiesOfClass(
                    SabertoothSalmonEntity.class,
                    this.fish.getBoundingBox().inflate(16.0D, 8.0D, 16.0D),
                    other -> other != this.fish
                            && other.isAlive()
                            && !other.isBaby()
                            && other.getTarget() == null
            ).stream().min(java.util.Comparator.comparingDouble(this.fish::distanceToSqr))
                    .orElse(null);
            return this.parent != null && this.fish.distanceToSqr(this.parent) > 4.0D;
        }

        @Override
        public boolean canContinueToUse() {
            return this.fish.isBaby()
                    && this.parent != null
                    && this.parent.isAlive()
                    && !this.parent.isBaby()
                    && this.fish.getTarget() == null
                    && this.fish.distanceToSqr(this.parent) > 2.25D
                    && this.fish.distanceToSqr(this.parent) < 324.0D;
        }

        @Override
        public void start() {
            this.updatePath();
        }

        @Override
        public void tick() {
            if (this.parent != null && this.fish.tickCount % 10 == 0) {
                this.updatePath();
            }
        }

        private void updatePath() {
            if (this.parent == null) {
                return;
            }
            if (this.fish.distanceToSqr(this.parent) > 9.0D) {
                this.fish.getNavigation().moveTo(this.parent, 1.1D);
            } else {
                this.fish.getNavigation().stop();
            }
        }

        @Override
        public void stop() {
            this.parent = null;
        }
    }

    private static final class WaterAwareMeleeAttackGoal extends MeleeAttackGoal {
        private final SabertoothSalmonEntity fish;
        private final boolean waterMode;

        private WaterAwareMeleeAttackGoal(
                SabertoothSalmonEntity fish,
                double speed,
                boolean waterMode
        ) {
            super(fish, speed, true);
            this.fish = fish;
            this.waterMode = waterMode;
        }

        @Override
        public boolean canUse() {
            return this.fish.isInWater() == this.waterMode && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return this.fish.isInWater() == this.waterMode && super.canContinueToUse();
        }
    }

    private static final class DryLandStrollGoal extends RandomStrollGoal {
        private final SabertoothSalmonEntity fish;

        private DryLandStrollGoal(SabertoothSalmonEntity fish) {
            super(fish, 1.0D, 1);
            this.fish = fish;
        }

        @Override
        public boolean canUse() {
            return !this.fish.isInWater()
                    && this.fish.getTarget() == null
                    && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !this.fish.isInWater()
                    && this.fish.getTarget() == null
                    && super.canContinueToUse();
        }
    }

    private static final class MoveToWaterGoal extends Goal {
        private final SabertoothSalmonEntity fish;
        private BlockPos target;
        private int nextSearchTick;

        private MoveToWaterGoal(SabertoothSalmonEntity fish) {
            this.fish = fish;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.fish.isInWater()
                    || this.fish.getTarget() != null
                    || this.fish.tickCount < this.nextSearchTick) {
                return false;
            }
            this.nextSearchTick = this.fish.tickCount + 20;
            this.target = this.findNearestWater();
            return this.target != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.fish.isInWater()
                    && this.fish.getTarget() == null
                    && this.target != null
                    && this.fish.getNavigation().isInProgress();
        }

        @Override
        public void start() {
            this.updatePath();
        }

        @Override
        public void tick() {
            if (this.fish.tickCount % 10 == 0) {
                this.updatePath();
            }
        }

        @Override
        public void stop() {
            this.target = null;
        }

        private void updatePath() {
            if (this.target != null) {
                this.fish.getNavigation().moveTo(
                        this.target.getX() + 0.5D,
                        this.target.getY() + 0.5D,
                        this.target.getZ() + 0.5D,
                        1.0D
                );
            }
        }

        private BlockPos findNearestWater() {
            BlockPos origin = this.fish.blockPosition();
            for (int radius = 1; radius <= 16; radius++) {
                for (int step = 0; step < 32; step++) {
                    double angle = step * Math.PI / 16.0D;
                    int x = origin.getX() + (int) Math.round(Math.cos(angle) * radius);
                    int z = origin.getZ() + (int) Math.round(Math.sin(angle) * radius);
                    for (int y = 8; y >= -8; y--) {
                        BlockPos candidate = new BlockPos(x, origin.getY() + y, z);
                        if (this.fish.level().hasChunkAt(candidate)
                                && this.fish.level().getFluidState(candidate).is(FluidTags.WATER)) {
                            return candidate;
                        }
                    }
                }
            }
            return null;
        }
    }

    private static final class SchoolGoal extends Goal {
        private static final double INFLUENCE_RADIUS = 3.0D;
        private static final double MAX_VERTICAL_DISTANCE = 4.0D;
        private static final double COHESION_THRESHOLD = 1.5D;
        private static final double SEPARATION_THRESHOLD = 0.15D;
        private static final double BLOCK_DISTANCE = 1.0D;
        private static final double COHESION_WEIGHT = 2.25D;
        private static final double BLOCK_WEIGHT = 0.75D;
        private static final double SEPARATION_WEIGHT = 0.65D;
        private static final int LOW_FLOCK_LIMIT = 4;
        private static final int HIGH_FLOCK_LIMIT = 8;
        private static final double GOAL_WEIGHT = 2.0D;
        private static final double STEERING_SCALE = 0.01D;

        private final SabertoothSalmonEntity fish;
        private int nextSearchTick;
        private java.util.List<SabertoothSalmonEntity> neighbors = java.util.List.of();

        private SchoolGoal(SabertoothSalmonEntity fish) {
            this.fish = fish;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!this.fish.isInWater() || this.fish.isBaby() || this.fish.isFlockLoner()
                    || this.fish.getTarget() != null || this.fish.tickCount < this.nextSearchTick) {
                return false;
            }
            this.nextSearchTick = this.fish.tickCount + 10;
            this.neighbors = this.findNeighbors();
            int flockSize = this.neighbors.size() + 1;
            return flockSize >= LOW_FLOCK_LIMIT && flockSize <= HIGH_FLOCK_LIMIT;
        }

        @Override
        public boolean canContinueToUse() {
            return this.fish.isInWater()
                    && !this.fish.isBaby()
                    && !this.fish.isFlockLoner()
                    && this.fish.getTarget() == null
                    && this.neighbors.size() + 1 >= LOW_FLOCK_LIMIT
                    && this.neighbors.size() + 1 <= HIGH_FLOCK_LIMIT;
        }

        @Override
        public void start() {
            this.updateSchoolMovement();
        }

        @Override
        public void tick() {
            if (this.fish.tickCount % 5 == 0) {
                this.neighbors = this.findNeighbors();
            }
            this.applySchoolSteering();
            this.updateSchoolMovement();
        }

        private java.util.List<SabertoothSalmonEntity> findNeighbors() {
            return this.fish.level().getEntitiesOfClass(
                    SabertoothSalmonEntity.class,
                    this.fish.getBoundingBox().inflate(
                            INFLUENCE_RADIUS,
                            MAX_VERTICAL_DISTANCE,
                            INFLUENCE_RADIUS
                    ),
                    other -> {
                        if (other == this.fish || !other.isAlive() || !other.isInWater()
                                || other.isBaby() || other.isFlockLoner() || other.getTarget() != null) {
                            return false;
                        }
                        double verticalDistance = Math.abs(other.getY() - this.fish.getY());
                        double dx = other.getX() - this.fish.getX();
                        double dz = other.getZ() - this.fish.getZ();
                        return verticalDistance <= MAX_VERTICAL_DISTANCE
                                && dx * dx + dz * dz <= INFLUENCE_RADIUS * INFLUENCE_RADIUS;
                    }
            );
        }

        private void updateSchoolMovement() {
            SabertoothSalmonEntity leader = this.neighbors.stream()
                    .min(java.util.Comparator.comparingDouble(this.fish::distanceToSqr))
                    .orElse(null);
            if (leader == null) {
                this.fish.getNavigation().stop();
                return;
            }

            double distance = this.fish.distanceTo(leader);
            if (distance > COHESION_THRESHOLD) {
                this.fish.getNavigation().moveTo(leader, 1.0D);
            } else {
                this.fish.getNavigation().stop();
            }
        }

        private void applySchoolSteering() {
            net.minecraft.world.phys.Vec3 steering = net.minecraft.world.phys.Vec3.ZERO;
            SabertoothSalmonEntity nearest = this.neighbors.stream()
                    .min(java.util.Comparator.comparingDouble(this.fish::distanceToSqr))
                    .orElse(null);

            if (nearest != null) {
                net.minecraft.world.phys.Vec3 towardNearest =
                        nearest.position().subtract(this.fish.position());
                if (towardNearest.lengthSqr() > COHESION_THRESHOLD * COHESION_THRESHOLD) {
                    steering = steering.add(towardNearest.normalize().scale(COHESION_WEIGHT));
                }
            }

            for (SabertoothSalmonEntity member : this.neighbors) {
                net.minecraft.world.phys.Vec3 offset = this.fish.position().subtract(member.position());
                double distanceSqr = offset.lengthSqr();
                if (distanceSqr > 1.0E-8D
                        && distanceSqr < SEPARATION_THRESHOLD * SEPARATION_THRESHOLD) {
                    steering = steering.add(offset.normalize().scale(SEPARATION_WEIGHT));
                }
            }

            steering = steering.add(this.getBlockAvoidanceVector());
            if (steering.lengthSqr() > 1.0E-8D) {
                this.fish.setDeltaMovement(
                        this.fish.getDeltaMovement().add(steering.scale(GOAL_WEIGHT * STEERING_SCALE))
                );
                this.fish.hasImpulse = true;
            }
        }

        private net.minecraft.world.phys.Vec3 getBlockAvoidanceVector() {
            net.minecraft.world.phys.Vec3 avoidance = net.minecraft.world.phys.Vec3.ZERO;
            BlockPos origin = this.fish.blockPosition();
            int minX = origin.getX() - 2;
            int maxX = origin.getX() + 2;
            int minY = origin.getY() - 1;
            int maxY = origin.getY() + 2;
            int minZ = origin.getZ() - 2;
            int maxZ = origin.getZ() + 2;

            for (BlockPos blockPos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
                var shape = this.fish.level().getBlockState(blockPos)
                        .getCollisionShape(this.fish.level(), blockPos);
                if (shape.isEmpty()) {
                    continue;
                }

                net.minecraft.world.phys.AABB bounds = shape.bounds().move(
                        blockPos.getX(),
                        blockPos.getY(),
                        blockPos.getZ()
                );
                double closestX = Math.max(bounds.minX, Math.min(this.fish.getX(), bounds.maxX));
                double closestZ = Math.max(bounds.minZ, Math.min(this.fish.getZ(), bounds.maxZ));
                double dx = this.fish.getX() - closestX;
                double dz = this.fish.getZ() - closestZ;
                double distanceSqr = dx * dx + dz * dz;
                if (distanceSqr <= 1.0E-8D || distanceSqr >= BLOCK_DISTANCE * BLOCK_DISTANCE) {
                    continue;
                }

                double distance = Math.sqrt(distanceSqr);
                double strength = (BLOCK_DISTANCE - distance) / BLOCK_DISTANCE;
                avoidance = avoidance.add(
                        dx / distance * strength * BLOCK_WEIGHT,
                        0.0D,
                        dz / distance * strength * BLOCK_WEIGHT
                );
            }
            return avoidance;
        }

        @Override
        public void stop() {
            this.neighbors = java.util.List.of();
            this.fish.getNavigation().stop();
        }
    }
}
