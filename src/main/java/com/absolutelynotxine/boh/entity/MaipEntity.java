package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

public final class MaipEntity extends GroundCreatureEntity implements PlayerRideableJumping {
    private static final EntityDataAccessor<Boolean> KNOCKED_OUT =
            SynchedEntityData.defineId(MaipEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(MaipEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ROARING =
            SynchedEntityData.defineId(MaipEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WAKING_UP =
            SynchedEntityData.defineId(MaipEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> RIDER_HIT =
            SynchedEntityData.defineId(MaipEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int BABY_GROWTH_TICKS = 1_200;
    private static final int KNOCKOUT_RECOVERY_TICKS = 600;
    private static final int WAKE_UP_TICKS = 60;
    private static final int ROAR_TICKS = 50;
    private static final int ROAR_COOLDOWN_TICKS = 120;

    private static final Set<String> BREAKABLE_BLOCKS = Set.of(
            "oak_leaves", "spruce_leaves", "birch_leaves", "jungle_leaves",
            "acacia_leaves", "dark_oak_leaves", "azalea_leaves",
            "flowering_azalea_leaves", "cherry_leaves", "mangrove_leaves",
            "bamboo", "lily_pad", "sweet_berry_bush", "tall_grass",
            "large_fern", "sunflower", "lilac", "rose_bush", "peony"
    );

    private int knockoutTicks;
    private int wakingTicks;
    private int roarTicks;
    private int roarCooldownTicks;
    private int nextBlockBreakTick;
    private int riderHitTicks;
    private boolean noAiBeforeKnockout;
    private boolean noAiBeforeWaking;
    private boolean hadTarget;
    private Boolean lastBabyState;
    private int jumpCharge;

    public MaipEntity(EntityType<? extends MaipEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(KNOCKED_OUT, false);
        this.entityData.define(VARIANT, 0);
        this.entityData.define(ROARING, false);
        this.entityData.define(WAKING_UP, false);
        this.entityData.define(RIDER_HIT, false);
    }

    public boolean isKnockedOut() {
        return this.entityData.get(KNOCKED_OUT);
    }

    private void setKnockedOut(boolean knockedOut) {
        this.entityData.set(KNOCKED_OUT, knockedOut);
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(VARIANT, Math.floorMod(variant, 2));
    }

    public void initializeHatchVariant() {
        this.setVariant(this.random.nextInt(2));
        this.lastBabyState = this.isBaby();
        this.refreshDimensions();
        this.updateMovementProfile();
    }

    public boolean isRoaring() {
        return this.entityData.get(ROARING);
    }

    private void setRoaring(boolean roaring) {
        this.entityData.set(ROARING, roaring);
    }

    public boolean isWakingUp() {
        return this.entityData.get(WAKING_UP);
    }

    private void setWakingUp(boolean wakingUp) {
        this.entityData.set(WAKING_UP, wakingUp);
    }

    public boolean isRiderHit() {
        return this.entityData.get(RIDER_HIT);
    }

    private void setRiderHit(boolean riderHit) {
        this.entityData.set(RIDER_HIT, riderHit);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 2.6D, true));
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(
                this,
                Monster.class,
                16.0F,
                1.5D,
                1.5D
        ) {
            @Override
            public boolean canUse() {
                return MaipEntity.this.isBaby()
                        && !MaipEntity.this.isKnockedOut()
                        && super.canUse();
            }
        });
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

    @Override
    protected Item[] getTemptItems() {
        return new Item[]{
                Items.RABBIT_STEW,
                ModItems.CONTENT_ITEMS.get("raw_big_beast_meat").get(),
                ModItems.CONTENT_ITEMS.get("raw_medium_beast_meat").get(),
                ModItems.CONTENT_ITEMS.get("raw_small_beast_meat").get(),
                Items.BEEF, Items.COOKED_BEEF,
                Items.PORKCHOP, Items.COOKED_PORKCHOP,
                Items.MUTTON, Items.COOKED_MUTTON,
                Items.CHICKEN, Items.COOKED_CHICKEN,
                Items.RABBIT, Items.COOKED_RABBIT,
                Items.ROTTEN_FLESH, Items.BONE
        };
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (source.getEntity() instanceof Player rider && rider.getTags().contains("boh_riding_dino")) {
            if (!this.level().isClientSide) {
                this.setRiderHit(true);
                this.riderHitTicks = 10;
            }
            return false;
        }
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && this.isAlive()
                && !this.isTame() && !this.isBaby() && !this.isKnockedOut()
                && this.getHealth() <= 30.0F) {
            this.enterKnockout();
        }
        return damaged;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (this.isKnockedOut() && !this.isTame() && stack.is(Items.RABBIT_STEW)) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (this.random.nextFloat() < 0.7F) {
                    this.tame(player);
                    this.setTarget(null);
                    this.leaveKnockoutForWakeUp();
                    this.setOrderedToSit(false);
                    this.level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    this.level().broadcastEntityEvent(this, (byte) 6);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isTame() && !this.isKnockedOut()) {
            float healing = this.getHealingAmount(stack);
            if (healing > 0.0F && this.getHealth() < this.getMaxHealth()) {
                if (!this.level().isClientSide) {
                    this.heal(healing);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
        }

        if (this.isSaddled() && stack.is(Items.SHEARS)
                && !player.isCrouching() && !this.isVehicle()) {
            if (!this.level().isClientSide) {
                stack.hurtAndBreak(1, player, entity -> entity.broadcastBreakEvent(hand));
                this.removeSaddle();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (player.getTags().contains("boh_riding_dino")) {
            if (!this.level().isClientSide) {
                this.startRoar();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.updateAgeState();
        this.updateMovementProfile();
        this.updateHuntRange();
        if (this.riderHitTicks > 0) {
            this.riderHitTicks--;
            if (this.riderHitTicks == 0) {
                this.setRiderHit(false);
            }
        }

        if (this.isKnockedOut()) {
            this.knockoutTicks++;
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            if (this.knockoutTicks >= KNOCKOUT_RECOVERY_TICKS) {
                this.leaveKnockout();
            }
            return;
        }

        if (this.isWakingUp()) {
            this.wakingTicks--;
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            if (this.wakingTicks <= 0) {
                this.wakingTicks = 0;
                this.setWakingUp(false);
                this.setNoAi(this.noAiBeforeWaking);
                this.updateMovementProfile();
            }
            return;
        }

        if (this.roarCooldownTicks > 0) {
            this.roarCooldownTicks--;
        }
        if (this.roarTicks > 0) {
            this.roarTicks--;
            if (this.roarTicks == 0) {
                this.setRoaring(false);
            }
        }

        boolean hasTarget = this.getTarget() != null;
        if (hasTarget && !this.hadTarget && !this.isTame()) {
            this.startRoar();
        }
        this.hadTarget = hasTarget;

        if (this.isRoaring()) {
            this.getNavigation().stop();
            Vec3 motion = this.getDeltaMovement();
            this.setDeltaMovement(0.0D, motion.y, 0.0D);
            return;
        }

        this.breakSourcePlants();
    }

    private void updateAgeState() {
        boolean baby = this.isBaby();
        if (this.lastBabyState == null || this.lastBabyState != baby) {
            this.refreshDimensions();
            this.lastBabyState = baby;
        }
    }

    private void updateMovementProfile() {
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement == null) {
            return;
        }
        double desired = this.isBaby() || this.isVehicle() ? 0.25D : 0.15D;
        if (Math.abs(movement.getBaseValue() - desired) > 0.0001D) {
            movement.setBaseValue(desired);
        }
    }

    private void updateHuntRange() {
        var followRange = this.getAttribute(Attributes.FOLLOW_RANGE);
        if (followRange == null) {
            return;
        }
        long timeOfDay = Math.floorMod(this.level().getDayTime(), 24_000L);
        double desired = timeOfDay >= 12_000L ? 40.0D : 18.0D;
        if (Math.abs(followRange.getBaseValue() - desired) > 0.0001D) {
            followRange.setBaseValue(desired);
        }
    }

    private void enterKnockout() {
        this.noAiBeforeKnockout = this.isNoAi();
        this.setKnockedOut(true);
        this.knockoutTicks = 0;
        this.setRoaring(false);
        this.roarTicks = 0;
        this.setTarget(null);
        this.hadTarget = false;
        this.getNavigation().stop();
        this.setNoAi(true);
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void leaveKnockout() {
        this.setKnockedOut(false);
        this.knockoutTicks = 0;
        this.setNoAi(this.noAiBeforeKnockout);
        this.updateMovementProfile();
    }

    private void leaveKnockoutForWakeUp() {
        this.setKnockedOut(false);
        this.knockoutTicks = 0;
        this.noAiBeforeWaking = this.noAiBeforeKnockout;
        this.wakingTicks = WAKE_UP_TICKS;
        this.setWakingUp(true);
        this.setNoAi(true);
        this.setRoaring(false);
        this.roarTicks = 0;
    }

    private void startRoar() {
        if (this.isKnockedOut() || this.isWakingUp() || this.isRoaring()
                || this.roarCooldownTicks > 0) {
            return;
        }
        this.setRoaring(true);
        this.roarTicks = ROAR_TICKS;
        this.roarCooldownTicks = ROAR_COOLDOWN_TICKS;
        this.getNavigation().stop();
    }

    private boolean canHunt(LivingEntity target) {
        return !this.isTame()
                && !this.isBaby()
                && !this.isKnockedOut()
                && target.isAlive()
                && target != this
                && target.getType() != this.getType()
                && !(target instanceof ArmorStand);
    }

    private float getHealingAmount(ItemStack stack) {
        if (stack.is(Items.RABBIT_STEW)) {
            return 10.0F;
        }
        if (stack.is(ModItems.CONTENT_ITEMS.get("raw_big_beast_meat").get())) {
            return 8.0F;
        }
        if (stack.is(ModItems.CONTENT_ITEMS.get("raw_medium_beast_meat").get())) {
            return 6.0F;
        }
        if (stack.is(ModItems.CONTENT_ITEMS.get("raw_small_beast_meat").get())) {
            return 4.0F;
        }
        if (stack.is(Items.BEEF) || stack.is(Items.PORKCHOP)) {
            return 8.0F;
        }
        if (stack.is(Items.COOKED_BEEF) || stack.is(Items.COOKED_PORKCHOP)) {
            return 10.0F;
        }
        if (stack.is(Items.MUTTON)) {
            return 6.0F;
        }
        if (stack.is(Items.COOKED_MUTTON)) {
            return 8.0F;
        }
        if (stack.is(Items.CHICKEN)) {
            return 4.0F;
        }
        if (stack.is(Items.COOKED_CHICKEN)) {
            return 6.0F;
        }
        if (stack.is(Items.RABBIT)) {
            return 4.0F;
        }
        if (stack.is(Items.COOKED_RABBIT)) {
            return 6.0F;
        }
        if (stack.is(Items.ROTTEN_FLESH)) {
            return 2.0F;
        }
        return 0.0F;
    }

    private void breakSourcePlants() {
        if (this.isBaby() || this.isNoAi()
                || !this.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                || this.tickCount < this.nextBlockBreakTick) {
            return;
        }

        Vec3 movement = this.getDeltaMovement();
        double horizontalSpeed = movement.x * movement.x + movement.z * movement.z;
        if (horizontalSpeed < 0.0025D) {
            return;
        }

        double length = Math.sqrt(horizontalSpeed);
        double forwardX = movement.x / length;
        double forwardZ = movement.z / length;
        double frontX = this.getX() + forwardX * 0.8D;
        double frontZ = this.getZ() + forwardZ * 0.8D;
        double lowerY = this.getY() + 0.35D;
        double upperY = this.getY() + 1.2D;

        BlockPos[] candidates = {
                BlockPos.containing(frontX, lowerY, frontZ),
                BlockPos.containing(frontX, upperY, frontZ)
        };
        for (BlockPos pos : candidates) {
            String blockId = BuiltInRegistries.BLOCK.getKey(this.level().getBlockState(pos).getBlock()).getPath();
            if (BREAKABLE_BLOCKS.contains(blockId)) {
                this.level().destroyBlock(pos, false, this);
                this.nextBlockBreakTick = this.tickCount + 4;
                return;
            }
        }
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
        this.initializeHatchVariant();
        if (reason == MobSpawnType.NATURAL && this.random.nextInt(100) < 8) {
            this.setAge(-BABY_GROWTH_TICKS);
            this.refreshDimensions();
            this.lastBabyState = true;
        }
        this.updateMovementProfile();
        return result;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.4F, 0.6F)
                : EntityDimensions.scalable(1.7F, 2.7F);
    }

    @Override
    public double getPassengersRidingOffset() {
        return 3.1D;
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return 0.25F;
    }

    @Override
    public boolean canJump() {
        return this.isSaddled()
                && this.getControllingPassenger() != null
                && this.onGround()
                && !this.isBaby()
                && !this.isKnockedOut()
                && !this.isWakingUp();
    }

    @Override
    public void handleStartJump(int jumpPower) {
        if (this.canJump()) {
            this.jumpCharge = Math.max(0, Math.min(90, jumpPower));
        }
    }

    @Override
    public void handleStopJump() {
        this.jumpCharge = 0;
    }

    @Override
    public void onPlayerJump(int jumpPower) {
        if (!this.canJump()) {
            return;
        }
        float charge = Math.max(0.0F, Math.min(90.0F, jumpPower)) / 90.0F;
        float jumpStrength = 0.4F + 0.6F * charge;
        double verticalVelocity = 0.42D + (jumpStrength - 0.4D) * 1.05D;
        Vec3 movement = this.getDeltaMovement();
        this.setDeltaMovement(movement.x, Math.max(movement.y, verticalVelocity), movement.z);
        this.hasImpulse = true;
        this.jumpCharge = 0;
    }

    @Override
    public int getJumpCooldown() {
        return 12;
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        MaipEntity child = this.getType().create(level);
        if (child != null) {
            child.initializeHatchVariant();
        }
        return child;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.15D)
                .add(Attributes.ATTACK_DAMAGE, 18.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("MaipKnockedOut", this.isKnockedOut());
        tag.putInt("MaipKnockoutTicks", this.knockoutTicks);
        tag.putInt("MaipVariant", this.getVariant());
        tag.putInt("MaipWakingTicks", this.wakingTicks);
        tag.putInt("MaipRoarTicks", this.roarTicks);
        tag.putInt("MaipRoarCooldownTicks", this.roarCooldownTicks);
        tag.putInt("MaipRiderHitTicks", this.riderHitTicks);
        tag.putBoolean("MaipNoAiBeforeKnockout", this.noAiBeforeKnockout);
        tag.putBoolean("MaipNoAiBeforeWaking", this.noAiBeforeWaking);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setKnockedOut(tag.getBoolean("MaipKnockedOut"));
        if (tag.contains("MaipVariant", 3)) {
            this.setVariant(tag.getInt("MaipVariant"));
        }
        this.knockoutTicks = Math.max(0, tag.getInt("MaipKnockoutTicks"));
        this.wakingTicks = Math.max(0, tag.getInt("MaipWakingTicks"));
        this.roarTicks = Math.max(0, tag.getInt("MaipRoarTicks"));
        this.roarCooldownTicks = Math.max(0, tag.getInt("MaipRoarCooldownTicks"));
        this.riderHitTicks = Math.max(0, tag.getInt("MaipRiderHitTicks"));
        this.setRiderHit(this.riderHitTicks > 0);
        this.noAiBeforeKnockout = tag.getBoolean("MaipNoAiBeforeKnockout");
        this.noAiBeforeWaking = tag.getBoolean("MaipNoAiBeforeWaking");
        this.setRoaring(this.roarTicks > 0);
        this.setWakingUp(this.wakingTicks > 0);
        if (this.isKnockedOut() || this.isWakingUp()) {
            this.setNoAi(true);
        }
        this.lastBabyState = this.isBaby();
        this.refreshDimensions();
        this.updateMovementProfile();
    }
}
