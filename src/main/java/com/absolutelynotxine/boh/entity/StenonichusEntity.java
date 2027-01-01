package com.absolutelynotxine.boh.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import com.absolutelynotxine.boh.entity.control.SmoothMoveControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.Animal;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.sounds.SoundEvent;
import com.absolutelynotxine.boh.registry.ModSounds;
import com.absolutelynotxine.boh.registry.ModParticles;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public final class StenonichusEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> COLOR_VARIANT =
            SynchedEntityData.defineId(StenonichusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SLEEPING =
            SynchedEntityData.defineId(StenonichusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ROARING =
            SynchedEntityData.defineId(StenonichusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> STORMING =
            SynchedEntityData.defineId(StenonichusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> EATING =
            SynchedEntityData.defineId(StenonichusEntity.class, EntityDataSerializers.BOOLEAN);

    private int eatTicks;
    private int sleepTicks;
    private int sleepParticleTicks;
    private boolean jockeyPending;
    private int nextSleepCheck;
    private int roarTicks;
    private LivingEntityTargetSnapshot previousTarget;

    public StenonichusEntity(EntityType<? extends StenonichusEntity> type, Level level) {
        super(type, level);
        this.moveControl = new SmoothMoveControl(this, 20.0F);
        if (!level.isClientSide) {
            this.setVariant(this.rollVariant());
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(COLOR_VARIANT, 0);
        this.entityData.define(SLEEPING, false);
        this.entityData.define(ROARING, false);
        this.entityData.define(STORMING, false);
        this.entityData.define(EATING, false);
    }

    public int getVariant() {
        return this.entityData.get(COLOR_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(COLOR_VARIANT, Math.max(0, Math.min(2, variant)));
    }

    public boolean isSleeping() {
        return this.entityData.get(SLEEPING);
    }

    public boolean isRoaring() {
        return this.entityData.get(ROARING);
    }

    public boolean isStorming() {
        return this.entityData.get(STORMING);
    }

    public boolean isEating() {
        return this.entityData.get(EATING);
    }

    private void startEating() {
        this.eatTicks = 55;
        this.entityData.set(EATING, true);
    }

    private int getHealingAmount(ItemStack stack) {
        if (stack.is(ModItems.CONTENT_ITEMS.get("raw_big_beast_meat").get())) return 8;
        if (stack.is(ModItems.CONTENT_ITEMS.get("raw_medium_beast_meat").get())) return 6;
        if (stack.is(ModItems.CONTENT_ITEMS.get("raw_small_beast_meat").get())) return 4;
        if (stack.is(Items.BEEF) || stack.is(Items.PORKCHOP)) return 8;
        if (stack.is(Items.COOKED_BEEF) || stack.is(Items.COOKED_PORKCHOP)) return 10;
        if (stack.is(Items.MUTTON)) return 6;
        if (stack.is(Items.COOKED_MUTTON)) return 8;
        if (stack.is(Items.COOKED_CHICKEN) || stack.is(Items.COOKED_RABBIT)) return 6;
        if (stack.is(Items.CHICKEN) || stack.is(Items.RABBIT)) return 4;
        if (stack.is(Items.ROTTEN_FLESH)) return 2;
        return 0;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isTame() && this.isOwnedBy(player) && this.getHealth() < this.getMaxHealth()) {
            int healing = this.getHealingAmount(stack);
            if (healing > 0) {
                if (!this.level().isClientSide) {
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    this.heal(healing);
                    this.startEating();
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
        }

        boolean feeding = this.matches(stack, this.getTamingItems())
                || this.matches(stack, this.getBreedingItems());
        InteractionResult result = super.mobInteract(player, hand);
        if (feeding && result.consumesAction() && !this.level().isClientSide) {
            this.startEating();
        }
        return result;
    }

    public void initializeHatchVariant() {
        this.setVariant(this.rollVariant());
        this.setAge(-1_200);
        this.jockeyPending = this.random.nextInt(100) < 5;
    }

    @Override
    public void setAge(int age) {
        super.setAge(age < -1_200 ? -1_200 : age);
    }

    private int rollVariant() {
        int roll = this.random.nextInt(100);
        return roll < 34 ? 0 : roll < 67 ? 1 : 2;
    }

    private void setSleeping(boolean sleeping) {
        this.entityData.set(SLEEPING, sleeping);
        this.sleepParticleTicks = 0;
        if (sleeping) {
            this.setRoaring(false);
            this.getNavigation().stop();
        }
        this.updateSpeciesMovementSpeed();
    }

    private void setRoaring(boolean roaring) {
        boolean wasRoaring = this.isRoaring();
        this.entityData.set(ROARING, roaring);
        if (roaring) {
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
        }
        this.updateSpeciesMovementSpeed();
        if (roaring && !wasRoaring && !this.level().isClientSide) {
            this.playSound(ModSounds.STENONICHUS_ROAR.get(), 1.0F, 1.0F);
        }
    }

    private void updateSpeciesMovementSpeed() {
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) {
            movement.setBaseValue(this.isSleeping() || this.isRoaring() ? 0.0D : 0.2D);
        }
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        GroundPathNavigation navigation = new GroundPathNavigation(this, level);
        navigation.setCanOpenDoors(true);
        navigation.setCanPassDoors(true);
        return navigation;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.targetSelector.addGoal(0, new HurtByTargetGoal(this));
        this.goalSelector.addGoal(0, new StormShelterGoal(this));
        this.goalSelector.addGoal(9, new WaterAvoidanceGoal(this));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.2D)
                .add(Attributes.ATTACK_DAMAGE, 16.0D)
                .add(Attributes.FOLLOW_RANGE, 25.0D);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.STENONICHUS_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.STENONICHUS_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.STENONICHUS_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(
                ModSounds.STENONICHUS_STEP.get(),
                0.15F,
                0.9F + this.random.nextFloat() * 0.2F
        );
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            this.playSound(ModSounds.STENONICHUS_ATTACK.get(), 1.0F, 1.0F);
        }
        return hit;
    }

    @Override
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType reason,
            SpawnGroupData spawnData,
            CompoundTag dataTag
    ) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, spawnData, dataTag);
        this.setVariant(this.rollVariant());
        if (reason != MobSpawnType.BREEDING && this.random.nextInt(100) < 8) {
            this.setAge(-1_200);
            this.jockeyPending = this.random.nextInt(100) < 5;
        }
        this.nextSleepCheck = this.tickCount + 1_400 + this.random.nextInt(201);
        return result;
    }

    @Override
    public void spawnChildFromBreeding(ServerLevel level, Animal partner) {
        this.spawnAtLocation(new ItemStack(ModItems.CONTENT_ITEMS.get("stenonichus_egg").get()));
        this.setAge(6_000);
        partner.setAge(6_000);
        this.setInLoveTime(0);
        partner.setInLoveTime(0);
        this.level().broadcastEntityEvent(this, (byte) 18);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.4F, 0.5F)
                : EntityDimensions.scalable(0.8F, 1.3F);
    }

    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        boolean baby = this.isBaby();
        double visibleWidth = baby ? 3.0D : 6.0D;
        double visibleHeight = baby ? 1.5D : 3.5D;
        double visibleOffsetY = baby ? 0.25D : 1.25D;
        return net.minecraft.world.phys.AABB.ofSize(
                new Vec3(this.getX(), this.getY() + visibleOffsetY, this.getZ()),
                visibleWidth,
                visibleHeight,
                visibleWidth
        );
    }

    @Override
    public boolean isPushable() {
        return !this.isSleeping() && !this.isOrderedToSit() && super.isPushable();
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && this.isSleeping()) {
            this.setSleeping(false);
            this.sleepTicks = 0;
        }
        return damaged;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.jockeyPending) {
            this.jockeyPending = false;
            this.spawnZombieJockey();
        }

        if (this.eatTicks > 0 && --this.eatTicks == 0) {
            this.entityData.set(EATING, false);
        }

        boolean storming = this.level().isThundering();
        if (this.isStorming() != storming) {
            this.entityData.set(STORMING, storming);
            if (storming) {
                if (this.isSleeping()) {
                    this.setSleeping(false);
                }
                this.setOrderedToSit(false);
            }
        }

        net.minecraft.world.entity.LivingEntity target = this.getTarget();
        int targetId = target == null ? -1 : target.getId();
        if (targetId != this.previousTargetId()) {
            this.previousTarget = new LivingEntityTargetSnapshot(targetId);
            if (target != null) {
                this.roarTicks = 40;
                this.setRoaring(true);
            }
        }

        if (this.roarTicks > 0 && --this.roarTicks == 0) {
            this.setRoaring(false);
        }

        if (this.isSleeping()) {
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            this.spawnSleepParticles();
            if (this.isInWater() || target != null || storming || --this.sleepTicks <= 0) {
                this.setSleeping(false);
                this.nextSleepCheck = this.tickCount + 1_600 + this.random.nextInt(201);
            }
            return;
        }

        if (this.tickCount >= this.nextSleepCheck && target == null
                && this.onGround() && !this.isInWater() && !storming) {
            this.sleepTicks = 1_600 + this.random.nextInt(201);
            this.setSleeping(true);
        }

    }

    private void spawnSleepParticles() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        int cycleTick = this.sleepParticleTicks++ % 48;
        if (cycleTick != 0 && cycleTick != 10 && cycleTick != 21 && cycleTick != 35) {
            return;
        }
        Vec3 look = this.getLookAngle();
        double x = this.getX() + look.x * 0.45D;
        double y = this.getEyeY() + 0.25D;
        double z = this.getZ() + look.z * 0.45D;
        serverLevel.sendParticles(ModParticles.STENONICHUS_ZZZ.get(), x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
    }

    private void spawnZombieJockey() {
        if (!this.isBaby() || !(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Zombie rider = EntityType.ZOMBIE.create(serverLevel);
        if (rider == null) {
            return;
        }
        rider.setBaby(true);
        rider.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
        rider.setPersistenceRequired();
        if (serverLevel.addFreshEntity(rider)) {
            rider.startRiding(this, true);
        }
    }

    private int previousTargetId() {
        return this.previousTarget == null ? -1 : this.previousTarget.entityId();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("StenonichusVariant", this.getVariant());
        tag.putBoolean("StenonichusSleeping", this.isSleeping());
        tag.putBoolean("StenonichusRoaring", this.isRoaring());
        tag.putInt("StenonichusSleepTicks", this.sleepTicks);
        tag.putInt("StenonichusEatTicks", this.eatTicks);
        tag.putBoolean("StenonichusJockeyPending", this.jockeyPending);
        tag.putInt("StenonichusRoarTicks", this.roarTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setVariant(tag.getInt("StenonichusVariant"));
        this.sleepTicks = Math.max(0, tag.getInt("StenonichusSleepTicks"));
        this.eatTicks = Math.max(0, Math.min(55, tag.getInt("StenonichusEatTicks")));
        this.entityData.set(EATING, this.eatTicks > 0);
        this.jockeyPending = tag.getBoolean("StenonichusJockeyPending");
        this.roarTicks = Math.max(0, Math.min(40, tag.getInt("StenonichusRoarTicks")));
        this.setSleeping(tag.getBoolean("StenonichusSleeping"));
        this.setRoaring(tag.getBoolean("StenonichusRoaring"));
    }

    private record LivingEntityTargetSnapshot(int entityId) {
    }

    private static final class StormShelterGoal extends Goal {
        private final StenonichusEntity mob;
        private BlockPos destination;
        private int nextSearchTick;

        private StormShelterGoal(StenonichusEntity mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!this.mob.isStorming() || this.mob.getTarget() != null
                    || this.mob.isSleeping() || this.mob.tickCount < this.nextSearchTick) {
                return false;
            }
            this.nextSearchTick = this.mob.tickCount + 40;
            if (!this.mob.level().canSeeSky(this.mob.blockPosition())) {
                return false;
            }

            BlockPos origin = this.mob.blockPosition();
            double bestDistance = Double.MAX_VALUE;
            BlockPos best = null;
            for (int x = -12; x <= 12; x += 2) {
                for (int z = -12; z <= 12; z += 2) {
                    for (int y = 3; y >= -3; y--) {
                        BlockPos candidate = origin.offset(x, y, z);
                        if (!this.isShelteredStand(candidate)) {
                            continue;
                        }
                        double distance = this.mob.distanceToSqr(
                                candidate.getX() + 0.5D,
                                candidate.getY(),
                                candidate.getZ() + 0.5D
                        );
                        if (distance >= bestDistance) {
                            continue;
                        }
                        if (this.mob.getNavigation().createPath(candidate, 0) == null) {
                            continue;
                        }
                        bestDistance = distance;
                        best = candidate;
                    }
                }
            }
            this.destination = best;
            return best != null;
        }

        private boolean isShelteredStand(BlockPos pos) {
            return this.mob.level().hasChunkAt(pos)
                    && !this.mob.level().canSeeSky(pos)
                    && this.mob.level().getBlockState(pos).isAir()
                    && this.mob.level().getBlockState(pos.above()).isAir()
                    && this.mob.level().getFluidState(pos).isEmpty()
                    && this.mob.level().getBlockState(pos.below())
                            .isFaceSturdy(this.mob.level(), pos.below(), Direction.UP);
        }

        @Override
        public boolean canContinueToUse() {
            return this.destination != null
                    && this.mob.isStorming()
                    && this.mob.getTarget() == null
                    && this.mob.getNavigation().isInProgress()
                    && this.mob.distanceToSqr(
                            this.destination.getX() + 0.5D,
                            this.destination.getY(),
                            this.destination.getZ() + 0.5D
                    ) > 2.25D;
        }

        @Override
        public void start() {
            if (this.destination != null) {
                this.mob.getNavigation().moveTo(
                        this.destination.getX() + 0.5D,
                        this.destination.getY(),
                        this.destination.getZ() + 0.5D,
                        1.0D
                );
            }
        }

        @Override
        public void stop() {
            this.destination = null;
            if (!this.mob.isStorming() || this.mob.getTarget() != null) {
                this.mob.getNavigation().stop();
            }
        }
    }

    private static final class WaterAvoidanceGoal extends Goal {
        private final StenonichusEntity mob;
        private BlockPos destination;
        private int nextSearchTick;

        private WaterAvoidanceGoal(StenonichusEntity mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.mob.isInWater() || this.mob.getTarget() != null
                    || this.mob.tickCount < this.nextSearchTick) {
                return false;
            }
            this.nextSearchTick = this.mob.tickCount + 20;

            BlockPos water = this.findNearestWater();
            if (water == null) {
                return false;
            }

            double awayX = this.mob.getX() - (water.getX() + 0.5D);
            double awayZ = this.mob.getZ() - (water.getZ() + 0.5D);
            double length = Math.sqrt(awayX * awayX + awayZ * awayZ);
            if (length < 1.0E-4D) {
                awayX = 1.0D;
                awayZ = 0.0D;
                length = 1.0D;
            }
            awayX /= length;
            awayZ /= length;

            for (int distance = 5; distance <= 10; distance++) {
                int x = (int) Math.floor(this.mob.getX() + awayX * distance);
                int z = (int) Math.floor(this.mob.getZ() + awayZ * distance);
                for (int y = 1; y >= -2; y--) {
                    BlockPos candidate = new BlockPos(x, this.mob.blockPosition().getY() + y, z);
                    if (this.isSafeDestination(candidate)
                            && this.mob.getNavigation().createPath(candidate, 0) != null) {
                        this.destination = candidate;
                        return true;
                    }
                }
            }
            return false;
        }

        private BlockPos findNearestWater() {
            BlockPos origin = this.mob.blockPosition();
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int x = -8; x <= 8; x++) {
                for (int z = -8; z <= 8; z++) {
                    for (int y = -3; y <= 3; y++) {
                        BlockPos candidate = origin.offset(x, y, z);
                        if (!this.mob.level().getFluidState(candidate).is(FluidTags.WATER)) {
                            continue;
                        }
                        double distance = x * x + z * z + y * y * 2.0D;
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = candidate;
                        }
                    }
                }
            }
            return best;
        }

        private boolean isSafeDestination(BlockPos pos) {
            return this.mob.level().getFluidState(pos).isEmpty()
                    && this.mob.level().getFluidState(pos.above()).isEmpty()
                    && this.mob.level().getBlockState(pos).isAir()
                    && this.mob.level().getBlockState(pos.above()).isAir()
                    && this.mob.level().getBlockState(pos.below())
                            .isFaceSturdy(this.mob.level(), pos.below(), Direction.UP);
        }

        @Override
        public boolean canContinueToUse() {
            return this.destination != null
                    && !this.mob.isInWater()
                    && this.mob.getTarget() == null
                    && this.mob.getNavigation().isInProgress()
                    && this.mob.distanceToSqr(
                            this.destination.getX() + 0.5D,
                            this.destination.getY(),
                            this.destination.getZ() + 0.5D
                    ) > 2.25D;
        }

        @Override
        public void start() {
            if (this.destination != null) {
                this.mob.getNavigation().moveTo(
                        this.destination.getX() + 0.5D,
                        this.destination.getY(),
                        this.destination.getZ() + 0.5D,
                        1.1D
                );
            }
        }

        @Override
        public void stop() {
            this.destination = null;
        }
    }
}

