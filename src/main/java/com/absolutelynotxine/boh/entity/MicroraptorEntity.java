package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

public final class MicroraptorEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(MicroraptorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(MicroraptorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ATTACHED =
            SynchedEntityData.defineId(MicroraptorEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int ACTION_NONE = 0;
    private static final int ACTION_SLEEPING = 1;
    private static final int ACTION_EATING = 2;
    private static final int ACTION_ROARING = 3;

    private static final int BABY_GROWTH_TICKS = 1_200;
    private static final int EATING_TICKS = 24;
    private static final int ROAR_TICKS = 52;
    private static final int NAP_CHECK_INTERVAL = 100;
    private static final int NAP_COOLDOWN_TICKS = 100;
    private static final int PICKUP_ATTACK_COOLDOWN = 20;
    private static final double MAX_GLIDE_HORIZONTAL_SPEED = 0.35D;
    private static final Item[] SEED_FOODS = {
            Items.WHEAT_SEEDS,
            Items.PUMPKIN_SEEDS,
            Items.BEETROOT_SEEDS,
            Items.MELON_SEEDS,
            Items.TORCHFLOWER_SEEDS,
            Items.PITCHER_POD
    };

    private int actionTicks;
    private int chirpTicks;
    private int napCooldownTicks;
    private int nextNapCheckTick;
    private int pickupCooldownTicks;
    private boolean noAiBeforeSleep;
    private boolean noAiBeforeEating;
    private boolean noAiBeforeAttach;
    private UUID attachedOwner;
    private Boolean lastBabyState;

    public MicroraptorEntity(EntityType<? extends MicroraptorEntity> type, Level level) {
        super(type, level);
        this.setCanPickUpLoot(true);
        this.setVariant(this.random.nextInt(4));
        this.chirpTicks = this.nextChirpDelay();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, 0);
        this.entityData.define(ACTION, ACTION_NONE);
        this.entityData.define(ATTACHED, false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        List<Goal> remove = this.goalSelector.getAvailableGoals().stream()
                .map(WrappedGoal::getGoal)
                .filter(goal -> goal instanceof PanicGoal
                        || goal instanceof TemptGoal
                        || goal instanceof WaterAvoidingRandomStrollGoal)
                .toList();
        remove.forEach(this.goalSelector::removeGoal);

        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(
                this,
                Mob.class,
                16.0F,
                2.5D,
                2.5D
        ));
        this.goalSelector.addGoal(1, new PanicGoal(this, 2.5D));
        this.goalSelector.addGoal(2, new TemptGoal(this, 1.2D, net.minecraft.world.item.crafting.Ingredient.of(SEED_FOODS), false));
        this.goalSelector.addGoal(7, new PerchJumpGoal(this));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 1.2D));
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    private void setVariant(int variant) {
        this.entityData.set(VARIANT, Math.floorMod(variant, 4));
    }

    public boolean isSleeping() {
        return this.entityData.get(ACTION) == ACTION_SLEEPING;
    }

    public boolean isEating() {
        return this.entityData.get(ACTION) == ACTION_EATING;
    }

    public boolean isRoaring() {
        return this.entityData.get(ACTION) == ACTION_ROARING;
    }

    public boolean isAttached() {
        return this.entityData.get(ATTACHED);
    }

    public boolean isGliding() {
        Vec3 motion = this.getDeltaMovement();
        double horizontalSpeed = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        return !this.isBaby()
                && !this.isAttached()
                && !this.isSleeping()
                && !this.isInWater()
                && !this.isUnderWater()
                && !this.isInLava()
                && !this.onGround()
                && motion.y < -0.01D
                && horizontalSpeed < MAX_GLIDE_HORIZONTAL_SPEED;
    }

    public boolean isClimbing() {
        return !this.isBaby() && this.horizontalCollision && this.onClimbable();
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    public boolean onClimbable() {
        if (!this.isBaby() && !this.isInWater() && !this.isInLava() && this.horizontalCollision) {
            BlockPos origin = this.blockPosition();
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                for (int height = 0; height <= 1; height++) {
                    BlockState state = this.level().getBlockState(origin.relative(direction).above(height));
                    if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) {
                        return true;
                    }
                }
            }
        }
        return super.onClimbable();
    }

    public void initializeHatchVariant() {
        this.setVariant(this.random.nextInt(4));
        if (this.isBaby()) {
            this.setAge(-BABY_GROWTH_TICKS);
        }
        this.lastBabyState = this.isBaby();
        this.refreshDimensions();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.15D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    protected Item[] getBreedingItems() {
        return SEED_FOODS;
    }

    @Override
    protected Item[] getTamingItems() {
        return SEED_FOODS;
    }

    @Override
    protected Item[] getTemptItems() {
        return SEED_FOODS;
    }

    @Override
    protected float getTameChance() {
        return 0.7F;
    }

    @Override
    public boolean wantsToPickUp(ItemStack stack) {
        return this.pickupCooldownTicks <= 0
                && !this.isAttached()
                && this.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()
                && this.isSeedFood(stack);
    }

    @Override
    protected void pickUpItem(ItemEntity itemEntity) {
        super.pickUpItem(itemEntity);
        this.consumeCarriedSeed();
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (this.isSleeping()) {
            this.wakeUp();
        }
        if (this.isAttached()) {
            this.detachFromPlayer(null);
        }
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide) {
            this.pickupCooldownTicks = PICKUP_ATTACK_COOLDOWN;
        }
        return damaged;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (this.isTame() && this.isOwnedBy(player) && stack.isEmpty()
                && !player.isCrouching() && !this.isAttached()) {
            if (!this.level().isClientSide) {
                this.attachToPlayer(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isTame() && !this.isAttached()) {
            int healing = this.getHealingAmount(stack);
            if (healing > 0 && this.getHealth() < this.getMaxHealth()) {
                if (!this.level().isClientSide) {
                    this.heal(healing);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
        }

        return super.mobInteract(player, hand);
    }

    private boolean isSeedFood(ItemStack stack) {
        for (Item item : SEED_FOODS) {
            if (stack.is(item)) {
                return true;
            }
        }
        return false;
    }

    private int getHealingAmount(ItemStack stack) {
        if (stack.is(Items.PITCHER_POD) || stack.is(Items.TORCHFLOWER_SEEDS)) return 9;
        if (stack.is(Items.MELON_SEEDS) || stack.is(Items.PUMPKIN_SEEDS)) return 4;
        if (stack.is(Items.BEETROOT_SEEDS) || stack.is(Items.WHEAT_SEEDS)) return 6;
        return 0;
    }

    private void consumeCarriedSeed() {
        if (this.isBusy()) {
            return;
        }
        ItemStack carried = this.getItemBySlot(EquipmentSlot.MAINHAND);
        if (carried.isEmpty() || !this.isSeedFood(carried)) {
            return;
        }
        carried.shrink(1);
        if (carried.isEmpty()) {
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        this.beginEating();
    }

    private void beginEating() {
        if (this.isBusy()) {
            return;
        }
        this.noAiBeforeEating = this.isNoAi();
        this.entityData.set(ACTION, ACTION_EATING);
        this.actionTicks = EATING_TICKS;
        this.setNoAi(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void finishEating() {
        this.entityData.set(ACTION, ACTION_NONE);
        this.actionTicks = 0;
        this.setNoAi(this.noAiBeforeEating);
    }

    private void startRoar() {
        if (this.isBusy() || this.isSleeping() || this.isAttached()) {
            return;
        }
        this.entityData.set(ACTION, ACTION_ROARING);
        this.actionTicks = ROAR_TICKS;
    }

    private int nextChirpDelay() {
        return 300 + this.random.nextInt(601);
    }

    private boolean tryNap() {
        if (this.tickCount < this.nextNapCheckTick || this.napCooldownTicks > 0) {
            return false;
        }
        this.nextNapCheckTick = this.tickCount + NAP_CHECK_INTERVAL;

        if (!this.isNight() || !this.onGround() || this.isInWater() || this.isUnderWater()
                || this.getTarget() != null || this.level().isThundering()
                || this.hasNearbyLivingEntity() || this.isAttached() || this.isBusy()) {
            return false;
        }

        this.noAiBeforeSleep = this.isNoAi();
        this.entityData.set(ACTION, ACTION_SLEEPING);
        this.setNoAi(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.napCooldownTicks = NAP_COOLDOWN_TICKS;
        return true;
    }

    private void wakeUp() {
        this.entityData.set(ACTION, ACTION_NONE);
        this.actionTicks = 0;
        this.setNoAi(this.noAiBeforeSleep);
    }

    private boolean isNight() {
        long time = Math.floorMod(this.level().getDayTime(), 24_000L);
        return time >= 13_000L && time < 23_000L;
    }

    private boolean hasNearbyLivingEntity() {
        return !this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(3.0D, 4.0D, 3.0D),
                entity -> entity != this && entity.isAlive()
        ).isEmpty();
    }

    private void updateGlide() {
        if (this.isBaby() || this.isAttached() || this.isSleeping()
                || this.isInWater() || this.isUnderWater() || this.isInLava() || this.onGround()) {
            return;
        }

        Vec3 velocity = this.getDeltaMovement();
        if (velocity.y >= -0.01D) {
            return;
        }

        double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        if (horizontalSpeed >= MAX_GLIDE_HORIZONTAL_SPEED) {
            return;
        }

        Vec3 look = this.getLookAngle();
        this.setDeltaMovement(
                velocity.x + look.x * 0.04D,
                velocity.y,
                velocity.z + look.z * 0.04D
        );
        this.hasImpulse = true;
    }

    private void attachToPlayer(Player player) {
        this.attachedOwner = player.getUUID();
        player.getPersistentData().putUUID("boh_microraptor_shoulder", this.getUUID());
        this.entityData.set(ATTACHED, true);
        this.setOrderedToSit(false);
        this.noAiBeforeAttach = this.isNoAi();
        this.setNoAi(true);
        this.setNoGravity(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.positionAtShoulder(player);
    }

    private void positionAtShoulder(Player player) {
        Vec3 look = player.getLookAngle();
        this.setPos(
                player.getX() - look.z * 0.25D,
                player.getY() + 1.35D,
                player.getZ() + look.x * 0.25D
        );
        this.setYRot(player.getYRot());
        this.yRotO = player.getYRot();
    }

    private void detachFromPlayer(Player player) {
        if (player != null) {
            CompoundTag data = player.getPersistentData();
            if (data.hasUUID("boh_microraptor_shoulder")
                    && data.getUUID("boh_microraptor_shoulder").equals(this.getUUID())) {
                data.remove("boh_microraptor_shoulder");
            }
            Vec3 look = player.getLookAngle();
            this.setPos(
                    player.getX() - look.x * 1.5D,
                    player.getY() + 0.1D,
                    player.getZ() - look.z * 1.5D
            );
        }
        this.attachedOwner = null;
        this.entityData.set(ATTACHED, false);
        this.setNoAi(this.noAiBeforeAttach);
        this.setNoGravity(false);
        this.setOrderedToSit(false);
    }

    private void tickAttached() {
        if (this.attachedOwner == null || !(this.level() instanceof ServerLevel serverLevel)) {
            this.detachFromPlayer(null);
            return;
        }
        Entity entity = serverLevel.getEntity(this.attachedOwner);
        if (!(entity instanceof Player player) || !player.isAlive() || player.level() != this.level()) {
            this.detachFromPlayer(null);
            return;
        }
        if (player.isCrouching() || player.isInWater()) {
            this.detachFromPlayer(player);
            return;
        }
        this.positionAtShoulder(player);
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void updateAgeState() {
        boolean baby = this.isBaby();
        if (this.lastBabyState == null || this.lastBabyState != baby) {
            this.refreshDimensions();
            this.lastBabyState = baby;
        }
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) {
            double speed = baby ? 0.1D : 0.15D;
            if (Math.abs(movement.getBaseValue() - speed) > 0.0001D) {
                movement.setBaseValue(speed);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.updateAgeState();

        if (this.attachedOwner != null || this.isAttached()) {
            this.tickAttached();
            return;
        }

        if (this.pickupCooldownTicks > 0) {
            this.pickupCooldownTicks--;
        }
        if (this.napCooldownTicks > 0) {
            this.napCooldownTicks--;
        }

        if (this.isSleeping()) {
            if (!this.isNight() || this.isInWater() || this.isUnderWater()
                    || this.getTarget() != null || this.level().isThundering()
                    || this.hasNearbyLivingEntity()) {
                this.wakeUp();
            }
            if (this.isSleeping()) {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                return;
            }
        }

        if (this.isEating()) {
            this.actionTicks--;
            if (this.actionTicks <= 0) {
                this.finishEating();
            }
            if (this.isBusy()) {
                return;
            }
        } else if (this.isRoaring()) {
            this.actionTicks--;
            if (this.actionTicks <= 0) {
                this.entityData.set(ACTION, ACTION_NONE);
                this.actionTicks = 0;
                this.chirpTicks = this.nextChirpDelay();
            }
        } else {
            if (this.getTarget() != null && this.getTarget().isAlive()) {
                this.chirpTicks = this.nextChirpDelay();
            } else if (--this.chirpTicks <= 0) {
                this.startRoar();
                this.chirpTicks = this.nextChirpDelay();
            }
        }

        if (this.tryNap()) {
            return;
        }

        this.consumeCarriedSeed();
        if (!this.isBaby()) {
            this.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, true, false, false));
        }
        this.updateGlide();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.3F, 0.4F)
                : EntityDimensions.scalable(0.5F, 0.6F);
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
        this.setVariant(this.random.nextInt(4));
        if (reason != MobSpawnType.BREEDING && this.random.nextInt(100) < 8) {
            this.setAge(-BABY_GROWTH_TICKS);
        }
        this.lastBabyState = this.isBaby();
        this.refreshDimensions();
        this.updateAgeState();
        return result;
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        MicroraptorEntity child = ModEntityTypes.MICRORAPTOR.get().create(level);
        if (child != null) {
            child.setVariant(this.random.nextInt(4));
            child.setAge(-BABY_GROWTH_TICKS);
            child.refreshDimensions();
            child.lastBabyState = true;
        }
        return child;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("MicroraptorVariant", this.getVariant());
        tag.putInt("MicroraptorAction", this.entityData.get(ACTION));
        tag.putInt("MicroraptorActionTicks", this.actionTicks);
        tag.putInt("MicroraptorChirpTicks", this.chirpTicks);
        tag.putInt("MicroraptorNapCooldown", this.napCooldownTicks);
        tag.putInt("MicroraptorPickupCooldown", this.pickupCooldownTicks);
        tag.putBoolean("MicroraptorWasSleeping", this.isSleeping());
        tag.putBoolean("MicroraptorNoAiBeforeSleep", this.noAiBeforeSleep);
        tag.putBoolean("MicroraptorNoAiBeforeEating", this.noAiBeforeEating);
        tag.putBoolean("MicroraptorNoAiBeforeAttach", this.noAiBeforeAttach);
        tag.putBoolean("MicroraptorWasAttached", this.isAttached());
        if (this.attachedOwner != null) {
            tag.putUUID("MicroraptorAttachedOwner", this.attachedOwner);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("MicroraptorVariant", 3)) {
            this.setVariant(tag.getInt("MicroraptorVariant"));
        }
        this.entityData.set(ACTION, Math.max(ACTION_NONE, Math.min(ACTION_ROARING, tag.getInt("MicroraptorAction"))));
        this.actionTicks = Math.max(0, tag.getInt("MicroraptorActionTicks"));
        this.chirpTicks = Math.max(0, tag.getInt("MicroraptorChirpTicks"));
        this.napCooldownTicks = Math.max(0, tag.getInt("MicroraptorNapCooldown"));
        this.pickupCooldownTicks = Math.max(0, tag.getInt("MicroraptorPickupCooldown"));
        this.noAiBeforeSleep = tag.getBoolean("MicroraptorNoAiBeforeSleep");
        this.noAiBeforeEating = tag.getBoolean("MicroraptorNoAiBeforeEating");
        this.noAiBeforeAttach = tag.getBoolean("MicroraptorNoAiBeforeAttach");
        this.lastBabyState = this.isBaby();
        this.refreshDimensions();
        if (tag.getBoolean("MicroraptorWasAttached") && tag.hasUUID("MicroraptorAttachedOwner")) {
            this.attachedOwner = tag.getUUID("MicroraptorAttachedOwner");
            this.entityData.set(ATTACHED, true);
            this.setNoAi(true);
            this.setNoGravity(true);
        } else {
            this.attachedOwner = null;
            this.entityData.set(ATTACHED, false);
        }
        if (this.isSleeping()) {
            this.setNoAi(true);
        } else if (this.isEating()) {
            this.setNoAi(true);
        } else if (!this.isAttached()) {
            this.setNoAi(false);
        }
        this.setCanPickUpLoot(true);
    }

    private final class PerchJumpGoal extends Goal {
        private BlockPos perchTarget;
        private int cooldownTicks;
        private int airborneTicks;

        private PerchJumpGoal(MicroraptorEntity mob) {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (this.cooldownTicks > 0) {
                this.cooldownTicks--;
                return false;
            }
            if (MicroraptorEntity.this.isBaby() || MicroraptorEntity.this.isSleeping()
                    || MicroraptorEntity.this.isAttached() || MicroraptorEntity.this.isBusy()
                    || MicroraptorEntity.this.isInWater() || !MicroraptorEntity.this.onGround()
                    || MicroraptorEntity.this.getTarget() != null
                    || MicroraptorEntity.this.random.nextFloat() > 0.08F) {
                return false;
            }
            this.perchTarget = this.findPerchBlock();
            return this.perchTarget != null;
        }

        @Override
        public void start() {
            this.cooldownTicks = 100 + MicroraptorEntity.this.random.nextInt(101);
            this.airborneTicks = 20;
            Vec3 destination = new Vec3(
                    this.perchTarget.getX() + 0.5D,
                    this.perchTarget.getY() + 1.0D,
                    this.perchTarget.getZ() + 0.5D
            );
            Vec3 direction = destination.subtract(MicroraptorEntity.this.position());
            double horizontal = Math.sqrt(direction.x * direction.x + direction.z * direction.z);
            if (horizontal > 0.0D) {
                double x = direction.x / horizontal * 0.42D;
                double z = direction.z / horizontal * 0.42D;
                double y = Math.min(0.85D, 0.48D + Math.max(0.0D, direction.y) * 0.08D);
                MicroraptorEntity.this.setDeltaMovement(
                        MicroraptorEntity.this.getDeltaMovement().x + x,
                        Math.max(MicroraptorEntity.this.getDeltaMovement().y, y),
                        MicroraptorEntity.this.getDeltaMovement().z + z
                );
                MicroraptorEntity.this.hasImpulse = true;
            }
        }

        @Override
        public boolean canContinueToUse() {
            return this.airborneTicks > 0 && !MicroraptorEntity.this.onGround()
                    && !MicroraptorEntity.this.isSleeping() && !MicroraptorEntity.this.isAttached();
        }

        @Override
        public void tick() {
            if (this.airborneTicks > 0) {
                this.airborneTicks--;
            }
        }

        private BlockPos findPerchBlock() {
            BlockPos origin = MicroraptorEntity.this.blockPosition();
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    for (int y = 1; y <= 4; y++) {
                        BlockPos position = origin.offset(x, y, z);
                        BlockState state = MicroraptorEntity.this.level().getBlockState(position);
                        if (!state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)) {
                            continue;
                        }
                        if (!MicroraptorEntity.this.level().isEmptyBlock(position.above())) {
                            continue;
                        }
                        double dx = position.getX() + 0.5D - MicroraptorEntity.this.getX();
                        double dy = position.getY() + 0.5D - MicroraptorEntity.this.getY();
                        double dz = position.getZ() + 0.5D - MicroraptorEntity.this.getZ();
                        double distance = dx * dx + dy * dy + dz * dz;
                        if (distance < 1.0D || distance > 64.0D || distance >= bestDistance) {
                            continue;
                        }
                        best = position.immutable();
                        bestDistance = distance;
                    }
                }
            }
            return best;
        }
    }

    private boolean isBusy() {
        return this.entityData.get(ACTION) != ACTION_NONE;
    }
}
