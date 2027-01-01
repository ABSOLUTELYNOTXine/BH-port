package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.entity.control.SmoothFlyingMoveControl;
import com.absolutelynotxine.boh.entity.control.SmoothMoveControl;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public final class AraEntity extends FlyingCreatureEntity {
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(AraEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ARMOR_LEVEL =
            SynchedEntityData.defineId(AraEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> AIR_MODE =
            SynchedEntityData.defineId(AraEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SLEEPING =
            SynchedEntityData.defineId(AraEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ATTACHED =
            SynchedEntityData.defineId(AraEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> MISSILE =
            SynchedEntityData.defineId(AraEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int BABY_GROWTH_TICKS = 1_200;
    private static final int AIR_MIN_TICKS = 200;
    private static final int AIR_MAX_TICKS = 300;
    private static final int GROUND_MIN_TICKS = 200;
    private static final int GROUND_MAX_TICKS = 400;
    private static final int NAP_CHECK_INTERVAL = 100;
    private static final int NAP_COOLDOWN_TICKS = 100;

    private int nextModeChange;
    private int nextNapCheck;
    private int napCooldown;
    private boolean noAiBeforeSleep;
    private UUID attachedOwner;
    private Boolean lastBabyState;
    private UUID missileOwner;
    private int missileTicks;
    private boolean missileReturning;
    private boolean noAiBeforeMissile;

    public AraEntity(EntityType<? extends AraEntity> type, Level level) {
        super(type, level);
        this.entityData.set(AIR_MODE, true);
        this.switchFlightMode(false);
        this.setCanPickUpLoot(false);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, 0);
        this.entityData.define(ARMOR_LEVEL, 0);
        this.entityData.define(AIR_MODE, false);
        this.entityData.define(SLEEPING, false);
        this.entityData.define(ATTACHED, false);
        this.entityData.define(MISSILE, false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8D) {
            @Override
            public boolean canUse() {
                return !AraEntity.this.isAirMode()
                        && !AraEntity.this.isSleeping()
                        && !AraEntity.this.isAttached()
                        && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !AraEntity.this.isAirMode()
                        && !AraEntity.this.isSleeping()
                        && !AraEntity.this.isAttached()
                        && super.canContinueToUse();
            }
        });
    }

    @Override
    protected Item[] getBreedingItems() {
        return this.getSeedFoods();
    }

    @Override
    protected Item[] getTamingItems() {
        return this.getSeedFoods();
    }

    @Override
    protected Item[] getTemptItems() {
        return this.getSeedFoods();
    }

    private Item[] getSeedFoods() {
        return new Item[]{
                Items.WHEAT_SEEDS,
                Items.PUMPKIN_SEEDS,
                Items.BEETROOT_SEEDS,
                Items.MELON_SEEDS,
                Items.TORCHFLOWER_SEEDS,
                Items.PITCHER_POD
        };
    }

    @Override
    protected float getTameChance() {
        return 0.33F;
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    private void setVariant(int variant) {
        this.entityData.set(VARIANT, Math.floorMod(variant, 5));
    }

    public int getArmorLevel() {
        return this.entityData.get(ARMOR_LEVEL);
    }

    private void setArmorLevel(int armorLevel) {
        this.entityData.set(ARMOR_LEVEL, Math.max(0, Math.min(5, armorLevel)));
    }

    public boolean isAirMode() {
        return this.entityData.get(AIR_MODE);
    }

    public boolean isSleeping() {
        return this.entityData.get(SLEEPING);
    }

    public boolean isAttached() {
        return this.entityData.get(ATTACHED);
    }

    public boolean isMissile() {
        return this.entityData.get(MISSILE);
    }

    public boolean launchMissile(Player rider) {
        if (this.level().isClientSide
                || !this.isAlive()
                || this.isBaby()
                || this.isAttached()
                || this.isSleeping()
                || rider.getVehicle() != this
                || this.missileOwner != null) {
            return false;
        }

        Vec3 look = rider.getLookAngle().normalize();
        Vec3 launchPosition = rider.position().add(look.scale(1.5D)).add(0.0D, 1.0D, 0.0D);
        rider.stopRiding();
        this.setPos(launchPosition.x, launchPosition.y, launchPosition.z);
        this.setDeltaMovement(
                look.x * 1.8D,
                look.y + 0.3D,
                look.z * 1.8D
        );
        this.setNoGravity(true);
        this.noAiBeforeMissile = this.isNoAi();
        this.setNoAi(true);
        this.missileOwner = rider.getUUID();
        this.missileTicks = 0;
        this.missileReturning = false;
        this.entityData.set(MISSILE, true);
        return true;
    }

    private void tickMissile() {
        if (!(this.level() instanceof ServerLevel serverLevel) || this.missileOwner == null) {
            this.finishMissile();
            return;
        }

        Player owner = serverLevel.getPlayerByUUID(this.missileOwner);
        if (owner == null || !owner.isAlive() || ++this.missileTicks > 120) {
            this.finishMissile();
            return;
        }

        if (!this.missileReturning) {
            LivingEntity target = this.level().getEntitiesOfClass(
                    LivingEntity.class,
                    this.getBoundingBox().inflate(1.5D),
                    entity -> entity != this
                            && entity != owner
                            && entity.isAlive()
                            && this.distanceToSqr(entity) <= 2.25D
            ).stream().findFirst().orElse(null);

            if (target != null) {
                int damage = switch (this.getArmorLevel()) {
                    case 1 -> 4;
                    case 2 -> 6;
                    case 3 -> 8;
                    case 4 -> 10;
                    case 5 -> 14;
                    default -> 2;
                };
                target.hurt(owner.damageSources().playerAttack(owner), damage);
                this.beginMissileReturn();
            } else {
                BlockPos collision = this.blockPosition();
                var blockState = this.level().getBlockState(collision);
                if (!blockState.isAir()
                        && blockState.getFluidState().isEmpty()
                        && !blockState.getCollisionShape(this.level(), collision).isEmpty()) {
                    this.beginMissileReturn();
                } else if (this.missileTicks > 20) {
                    this.beginMissileReturn();
                }
            }
        }

        if (this.missileReturning) {
            Vec3 toOwner = owner.position().add(0.0D, 0.8D, 0.0D).subtract(this.position());
            double distance = toOwner.length();
            if (distance < 2.0D) {
                this.finishMissile();
                return;
            }
            Vec3 impulse = toOwner.normalize().scale(0.1D).add(0.0D, 0.03D, 0.0D);
            this.setDeltaMovement(impulse);
        }
    }

    private void beginMissileReturn() {
        this.missileReturning = true;
        this.entityData.set(MISSILE, false);
    }

    private void finishMissile() {
        this.missileOwner = null;
        this.missileTicks = 0;
        this.missileReturning = false;
        this.entityData.set(MISSILE, false);
        this.setDeltaMovement(Vec3.ZERO);
        this.setNoGravity(this.isAirMode());
        this.setNoAi(this.noAiBeforeMissile);
        this.scheduleModeChange();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.FLYING_SPEED, 0.6D)
                .add(Attributes.FOLLOW_RANGE, 24.0D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D);
    }

    public void initializeHatchVariant() {
        this.setVariant(this.random.nextInt(5));
        if (this.isBaby()) {
            this.setAge(-BABY_GROWTH_TICKS);
        }
        this.lastBabyState = this.isBaby();
        this.refreshDimensions();
        this.switchFlightMode(false);
        this.scheduleModeChange();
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
        this.setVariant(this.random.nextInt(5));
        if (reason == MobSpawnType.NATURAL && this.random.nextInt(100) < 8) {
            this.setAge(-BABY_GROWTH_TICKS);
            this.refreshDimensions();
        }
        this.lastBabyState = this.isBaby();
        this.switchFlightMode(false);
        this.scheduleModeChange();
        return result;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.4F, 0.6F)
                : EntityDimensions.scalable(0.5F, 0.9F);
    }

    private void switchFlightMode(boolean airMode) {
        if (this.entityData.get(AIR_MODE) == airMode && this.navigation != null) {
            return;
        }
        this.entityData.set(AIR_MODE, airMode);
        this.getNavigation().stop();
        if (airMode) {
            this.navigation = new FlyingPathNavigation(this, this.level());
            this.moveControl = new SmoothFlyingMoveControl(this, 12, true, 7.0F);
            this.setNoGravity(true);
        } else {
            this.navigation = new GroundPathNavigation(this, this.level());
            this.moveControl = new SmoothMoveControl(this, 7.0F);
            this.setNoGravity(false);
        }
    }

    private void scheduleModeChange() {
        int duration = this.isAirMode()
                ? AIR_MIN_TICKS + this.random.nextInt(AIR_MAX_TICKS - AIR_MIN_TICKS + 1)
                : GROUND_MIN_TICKS + this.random.nextInt(GROUND_MAX_TICKS - GROUND_MIN_TICKS + 1);
        this.nextModeChange = this.tickCount + duration;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        int helmetLevel = this.getHelmetLevel(stack);
        if (this.isTame() && this.isOwnedBy(player) && helmetLevel > 0
                && this.getArmorLevel() == 0 && !player.isCrouching()) {
            if (!this.level().isClientSide) {
                this.setItemSlot(EquipmentSlot.HEAD, stack.copyWithCount(1));
                this.setArmorLevel(helmetLevel);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isTame() && this.isOwnedBy(player) && stack.is(Items.SHEARS)
                && this.getArmorLevel() > 0 && !player.isCrouching()) {
            if (!this.level().isClientSide) {
                ItemStack helmet = this.getItemBySlot(EquipmentSlot.HEAD);
                if (!helmet.isEmpty()) {
                    this.spawnAtLocation(helmet.copy());
                    this.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                }
                this.setArmorLevel(0);
                stack.hurtAndBreak(1, player, entity -> entity.broadcastBreakEvent(hand));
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
            if (stack.is(Items.COOKIE)) {
                if (!this.level().isClientSide) {
                    this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.POISON,
                            1_000,
                            0
                    ));
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
        }

        if (this.isTame() && this.isOwnedBy(player) && stack.isEmpty()
                && !player.isCrouching() && !this.isAttached()) {
            if (!this.level().isClientSide) {
                this.attachToPlayer(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    private int getHelmetLevel(ItemStack stack) {
        if (stack.is(ModItems.CONTENT_ITEMS.get("copper_ara_helmet").get())) return 1;
        if (stack.is(ModItems.CONTENT_ITEMS.get("gold_ara_helmet").get())) return 2;
        if (stack.is(ModItems.CONTENT_ITEMS.get("iron_ara_helmet").get())) return 3;
        if (stack.is(ModItems.CONTENT_ITEMS.get("diamond_ara_helmet").get())) return 4;
        if (stack.is(ModItems.CONTENT_ITEMS.get("netherite_ara_helmet").get())) return 5;
        return 0;
    }

    private int getHealingAmount(ItemStack stack) {
        if (stack.is(Items.PITCHER_POD) || stack.is(Items.TORCHFLOWER_SEEDS)) return 9;
        if (stack.is(Items.MELON_SEEDS) || stack.is(Items.PUMPKIN_SEEDS)) return 4;
        if (stack.is(Items.BEETROOT_SEEDS) || stack.is(Items.WHEAT_SEEDS)) return 6;
        return 0;
    }

    private void attachToPlayer(Player player) {
        this.attachedOwner = player.getUUID();
        player.getPersistentData().putUUID("boh_ara_shoulder", this.getUUID());
        this.entityData.set(ATTACHED, true);
        this.setOrderedToSit(false);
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
                player.getY() + 1.45D,
                player.getZ() + look.x * 0.25D
        );
        this.setYRot(player.getYRot());
        this.yRotO = player.getYRot();
    }

    private void detachFromPlayer(Player player) {
        if (player != null) {
            CompoundTag data = player.getPersistentData();
            if (data.hasUUID("boh_ara_shoulder")
                    && data.getUUID("boh_ara_shoulder").equals(this.getUUID())) {
                data.remove("boh_ara_shoulder");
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
        this.setOrderedToSit(false);
        this.setNoAi(false);
        this.setNoGravity(this.isAirMode());
        this.scheduleModeChange();
    }

    private void tickAttached() {
        if (this.attachedOwner == null || !(this.level() instanceof ServerLevel serverLevel)) {
            this.detachFromPlayer(null);
            return;
        }
        Entity entity = serverLevel.getEntity(this.attachedOwner);
        if (!(entity instanceof Player player) || !player.isAlive()
                || player.level() != this.level()) {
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

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, true, false, false));
        if (this.isInLava()) {
            this.hurt(this.damageSources().lava(), 4.0F);
        }

        if (this.missileOwner != null) {
            this.tickMissile();
            return;
        }

        if (this.isAttached()) {
            this.tickAttached();
            return;
        }

        this.updateAgeState();

        if (this.isSleeping()) {
            if (!this.isNight() || this.isInWater() || this.isUnderWater()
                    || this.hasNearbyLivingEntity()) {
                this.wakeUp();
            }
            if (this.isSleeping()) {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                return;
            }
        }

        if (this.napCooldown > 0) {
            this.napCooldown--;
        }
        if (this.tickNap()) {
            return;
        }

        if (this.tickCount >= this.nextModeChange) {
            this.switchFlightMode(!this.isAirMode());
            this.scheduleModeChange();
        }

        if (this.isAirMode() && !this.isNoAi() && this.getTarget() == null
                && this.getNavigation().isDone() && this.tickCount % 80 == 0) {
            BlockPos target = this.blockPosition().offset(
                    this.random.nextInt(17) - 8,
                    this.random.nextInt(7) - 3,
                    this.random.nextInt(17) - 8
            );
            int y = Math.max(this.level().getMinBuildHeight() + 2,
                    Math.min(this.level().getMaxBuildHeight() - 2, target.getY()));
            this.getNavigation().moveTo(target.getX() + 0.5D, y + 0.5D, target.getZ() + 0.5D, 1.2D);
        }
    }

    private void updateAgeState() {
        boolean baby = this.isBaby();
        if (this.lastBabyState == null || this.lastBabyState != baby) {
            this.refreshDimensions();
            this.lastBabyState = baby;
        }
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        var flying = this.getAttribute(Attributes.FLYING_SPEED);
        if (movement != null) {
            movement.setBaseValue(baby ? 0.2D : 0.3D);
        }
        if (flying != null) {
            flying.setBaseValue(0.6D);
        }
    }

    private boolean tickNap() {
        if (this.tickCount < this.nextNapCheck || this.napCooldown > 0) {
            return false;
        }
        this.nextNapCheck = this.tickCount + NAP_CHECK_INTERVAL;
        if (!this.isNight() || !this.onGround() || this.isInWater() || this.isUnderWater()
                || this.getTarget() != null || this.level().isThundering()
                || this.hasNearbyLivingEntity()) {
            return false;
        }
        this.noAiBeforeSleep = this.isNoAi();
        this.entityData.set(SLEEPING, true);
        this.setNoAi(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.napCooldown = NAP_COOLDOWN_TICKS;
        return true;
    }

    private void wakeUp() {
        this.entityData.set(SLEEPING, false);
        this.setNoAi(this.noAiBeforeSleep);
        this.scheduleModeChange();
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

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("AraVariant", this.getVariant());
        tag.putInt("AraArmorLevel", this.getArmorLevel());
        tag.putBoolean("AraAirMode", this.isAirMode());
        tag.putBoolean("AraSleeping", this.isSleeping());
        tag.putInt("AraNextModeChange", Math.max(0, this.nextModeChange - this.tickCount));
        tag.putInt("AraNapCooldown", this.napCooldown);
        tag.putBoolean("AraWasAttached", this.isAttached());
        if (this.attachedOwner != null) {
            tag.putUUID("AraAttachedOwner", this.attachedOwner);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setVariant(tag.getInt("AraVariant"));
        this.setArmorLevel(tag.getInt("AraArmorLevel"));
        this.lastBabyState = this.isBaby();
        this.refreshDimensions();
        this.nextModeChange = this.tickCount + Math.max(0, tag.getInt("AraNextModeChange"));
        this.napCooldown = Math.max(0, tag.getInt("AraNapCooldown"));
        this.switchFlightMode(tag.getBoolean("AraAirMode"));
        if (tag.getBoolean("AraWasAttached") && tag.hasUUID("AraAttachedOwner")) {
            this.attachedOwner = tag.getUUID("AraAttachedOwner");
            this.entityData.set(ATTACHED, true);
            this.setNoAi(true);
            this.setNoGravity(true);
        } else {
            this.attachedOwner = null;
            this.entityData.set(ATTACHED, false);
        }
        this.entityData.set(SLEEPING, tag.getBoolean("AraSleeping"));
        if (this.isAttached() || this.isSleeping()) {
            this.setNoAi(true);
        } else {
            this.setNoAi(false);
        }
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        AraEntity child = ModEntityTypes.ARA.get().create(level);
        if (child != null) {
            child.setVariant(this.random.nextInt(5));
            child.setAge(-BABY_GROWTH_TICKS);
            child.refreshDimensions();
            child.lastBabyState = true;
        }
        return child;
    }
}
