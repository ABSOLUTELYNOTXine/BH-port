package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.entity.control.CreatureSwimmingMoveControl;
import com.absolutelynotxine.boh.registry.ModItems;
import com.absolutelynotxine.boh.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvent;

public final class GranAlcaEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SLEEPING =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GLIDING =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ROARING =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DIVING =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> EATING =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SLIDING =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHESTED =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.BOOLEAN);

    private int nextFoodSearch;
    private int nextSleepCheck;
    private int lastHurtTick = -10_000;
    private int fleeUntilTick;
    private int nextFleePath;
    private int nextThreatCheck;
    private int waterExitAt;
    private int nextShoreSearch;
    private int nextJumpCheck;
    private int nextHuntCheck;
    private int nextHuntAt;
    private int roarUntilTick;
    private int roarAlertAt;
    private int huntTicks;
    private int huntDivingTicks;
    private int eatingUntilTick;
    private int eatingStartedTick;
    private int roarStartedTick;
    private int landStartedTick = -1;
    private int jumpAnimationStartedTick = -1;
    private boolean huntStartedOnLand;
    private boolean tameAfterEating;
    private boolean noAiBeforeEating;
    private int jumpTicks = -1;
    private int jumpWetTicks = -1;
    private int slideTicks;
    private int slideDuration;
    private int slideOffIceTicks;
    private int nextSlideCheck;
    private Vec3 threatPosition;
    private Vec3 pendingAlarmSource;
    private LivingEntity huntTarget;
    private BlockPos jumpTarget;
    private BlockPos shoreTarget;
    private Vec3 slideDirection;
    private boolean noAiBeforeSleep;
    private boolean noAiBeforeJump;
    private boolean noAiBeforeRoar;
    private boolean noAiBeforeHunt;
    private Boolean lastBabyState;
    private final SimpleContainer cargo = new SimpleContainer(5);

    public GranAlcaEntity(EntityType<? extends GranAlcaEntity> type, Level level) {
        super(type, level);
        this.moveControl = new CreatureSwimmingMoveControl(this, 45, 7, 0.95F, 0.8F, true, 5.0F);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, 0);
        this.entityData.define(SLEEPING, false);
        this.entityData.define(GLIDING, false);
        this.entityData.define(ROARING, false);
        this.entityData.define(DIVING, false);
        this.entityData.define(EATING, false);
        this.entityData.define(SLIDING, false);
        this.entityData.define(CHESTED, false);
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    public void initializeHatchVariant() {
        this.setVariant(this.random.nextInt(2));
        this.lastBabyState = null;
        this.applyAgeAttributes();
    }

    private void setVariant(int variant) {
        this.entityData.set(VARIANT, Math.floorMod(variant, 2));
    }

    public boolean isRoaring() {
        return this.entityData.get(ROARING);
    }

    public boolean isDiving() {
        return this.entityData.get(DIVING);
    }

    public boolean isEating() {
        return this.entityData.get(EATING);
    }

    public boolean isSliding() {
        return this.entityData.get(SLIDING);
    }

    public boolean isChested() {
        return this.entityData.get(CHESTED);
    }

    private void setChested(boolean value) {
        this.entityData.set(CHESTED, value);
    }

    private void setRoaring(boolean value) {
        this.entityData.set(ROARING, value);
    }

    private void setDiving(boolean value) {
        this.entityData.set(DIVING, value);
    }

    private void setEating(boolean value) {
        this.entityData.set(EATING, value);
    }

    private void setSliding(boolean value) {
        this.entityData.set(SLIDING, value);
    }

    private void applyAgeAttributes() {
        boolean baby = this.isBaby();
        if (baby && this.getAge() < -1200) {
            this.setAge(-1200);
        }
        if (this.lastBabyState != null && this.lastBabyState == baby) {
            return;
        }
        this.lastBabyState = baby;
        double maxHealth = baby ? 8.0D : 24.0D;
        var health = this.getAttribute(Attributes.MAX_HEALTH);
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        var attackDamage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (health != null) {
            health.setBaseValue(maxHealth);
            this.setHealth((float) Math.min(this.getHealth(), maxHealth));
        }
        if (speed != null) {
            speed.setBaseValue(baby ? 0.18D : 0.17D);
        }
        if (attackDamage != null) {
            attackDamage.setBaseValue(baby ? 0.0D : 3.0D);
        }
        this.refreshDimensions();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3D, true));
        this.goalSelector.addGoal(3, new BreedGoal(this, 1.0D));
        this.goalSelector.addGoal(4, new FollowParentGoal(this, 1.1D));
        this.goalSelector.addGoal(5, new TemptGoal(
                this, 1.0D, Ingredient.of(this.getTemptItems()), false
        ));
        this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.3D, 6.0F, 2.0F, false));
        this.goalSelector.addGoal(7, new RandomSwimmingGoal(this, 1.0D, 40));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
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
        this.setVariant(this.random.nextInt(2));
        if (reason == MobSpawnType.NATURAL && this.random.nextInt(10) == 0) {
            this.setBaby(true);
        }
        this.applyAgeAttributes();
        return result;
    }

    @Override
    public void spawnChildFromBreeding(ServerLevel level, net.minecraft.world.entity.animal.Animal mate) {
        if (!(mate instanceof GranAlcaEntity)) {
            super.spawnChildFromBreeding(level, mate);
            return;
        }

        this.setAge(300);
        mate.setAge(300);
        this.resetLove();
        mate.resetLove();

        ItemStack eggStack = new ItemStack(ModItems.CONTENT_ITEMS.get("gran_alca_egg").get());
        ItemEntity egg = new ItemEntity(
                level,
                this.getX(),
                this.getY() + 0.5D,
                this.getZ(),
                eggStack
        );
        egg.setDefaultPickUpDelay();
        level.addFreshEntity(egg);
        level.broadcastEntityEvent(this, (byte) 18);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.5F, 0.6F)
                : EntityDimensions.scalable(0.9F, 1.8F);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public int getMaxAirSupply() {
        return 60;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.17D)
                .add(Attributes.ATTACK_DAMAGE, 3.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    public boolean isSleeping() {
        return this.entityData.get(SLEEPING);
    }

    public boolean isWaterJumping() {
        return this.jumpTicks >= 0;
    }

    public boolean isLanding() {
        return this.landStartedTick >= 0 && this.tickCount - this.landStartedTick < 12;
    }

    public float getRoarAnimationSeconds(float partialTick) {
        return Math.max(0.0F, (this.tickCount - this.roarStartedTick + partialTick) / 20.0F);
    }

    public float getLandAnimationSeconds(float partialTick) {
        return Math.max(0.0F, (this.tickCount - this.landStartedTick + partialTick) / 20.0F);
    }

    public float getJumpAnimationSeconds(float partialTick) {
        return Math.max(0.0F, (this.tickCount - this.jumpAnimationStartedTick + partialTick) / 20.0F);
    }

    public float getEatingAnimationSeconds(float partialTick) {
        return Math.max(0.0F, (this.tickCount - this.eatingStartedTick + partialTick) / 20.0F);
    }

    private void setSleeping(boolean sleeping) {
        this.entityData.set(SLEEPING, sleeping);
    }

    public boolean isGliding() {
        return this.entityData.get(GLIDING);
    }

    private void setGliding(boolean gliding) {
        this.entityData.set(GLIDING, gliding);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.GRAN_ALCA_IDLE.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 200 + this.random.nextInt(300);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.GRAN_ALCA_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.GRAN_ALCA_DEATH.get();
    }

    @Override
    public float getVoicePitch() {
        return this.isBaby() ? 1.6F : 0.95F + this.random.nextFloat() * 0.1F;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            this.playSound(ModSounds.GRAN_ALCA_ATTACK.get(), 1.0F, this.getVoicePitch());
        }
        return hit;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.applyAgeAttributes();
        if (this.isEating()) {
            if (this.tickCount >= this.eatingUntilTick) {
                this.setEating(false);
                this.setNoAi(this.noAiBeforeEating);
                if (this.tameAfterEating && !this.isTame()) {
                    this.tryTameFromNearbyPlayer();
                }
                this.tameAfterEating = false;
            } else {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                return;
            }
        }
        if (this.landStartedTick >= 0 && this.tickCount - this.landStartedTick >= 12) {
            this.landStartedTick = -1;
        }
        if (this.isRoaring()) {
            this.tickRoar();
            if (this.isRoaring()) {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                return;
            }
        }

        if (this.isSleeping()) {
            if (!this.isNight() || this.isInWater() || !this.onGround()
                    || this.tickCount - this.lastHurtTick < 300
                    || this.fleeUntilTick > this.tickCount) {
                this.wakeFromSleep();
            } else {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                return;
            }
        }

        if (this.jumpTicks >= 0) {
            this.tickWaterJump();
            return;
        }

        this.updateWaterExit();
        this.checkForThreats();

        if (this.fleeUntilTick > this.tickCount) {
            this.tickFlee();
            return;
        }
        if (this.fleeUntilTick != 0) {
            this.fleeUntilTick = 0;
            this.threatPosition = null;
            this.shoreTarget = null;
        }

        if (this.huntTarget != null && this.tickHunt()) {
            return;
        }

        if (!this.isTame() && !this.isBaby() && !this.isOrderedToSit()
                && this.tickCount >= this.nextHuntCheck && this.tickCount >= this.nextHuntAt) {
            this.nextHuntCheck = this.tickCount + 20;
            LivingEntity prey = this.findPrey();
            if (prey != null) {
                this.startHunt(prey);
                return;
            }
        }

        if (this.tickIceSlide()) {
            return;
        }

        if (!this.isOrderedToSit() && this.tickCount >= this.nextFoodSearch) {
            this.nextFoodSearch = this.tickCount + 10;
            this.tickForaging();
        }

        this.tryStartWaterJump();
        this.tryStartNightRest();
    }

    private void tickForaging() {
        ItemEntity food = this.level().getEntitiesOfClass(
                ItemEntity.class,
                this.getBoundingBox().inflate(8.0D),
                item -> item.isAlive() && this.isFishFood(item.getItem())
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (food == null) {
            return;
        }
        if (this.distanceToSqr(food) > 1.44D) {
            this.getNavigation().moveTo(food, 1.0D);
            return;
        }

        this.getNavigation().stop();
        ItemStack stack = food.getItem();
        if (stack.getCount() <= 1) {
            food.discard();
        } else {
            stack.shrink(1);
            food.setItem(stack);
        }
        this.heal(4.0F);
        this.noAiBeforeEating = this.isNoAi();
        this.setNoAi(true);
        this.setEating(true);
        this.eatingStartedTick = this.tickCount;
        this.eatingUntilTick = this.tickCount + 31;
        this.tameAfterEating = !this.isTame();
    }

    private void tryTameFromNearbyPlayer() {
        Player owner = this.level().getEntitiesOfClass(
                Player.class,
                this.getBoundingBox().inflate(16.0D),
                player -> player.isAlive() && !player.isSpectator()
                        && this.distanceToSqr(player) >= 25.0D
                        && this.distanceToSqr(player) <= 256.0D
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (owner != null && this.random.nextFloat() < (1.0F / 6.0F)) {
            this.tame(owner);
            this.setTarget(null);
            this.setOrderedToSit(true);
            this.level().broadcastEntityEvent(this, (byte) 7);
        }
    }

    private LivingEntity findPrey() {
        return this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(16.0D),
                this::isPrey
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private boolean isPrey(LivingEntity prey) {
        if (prey == this || !prey.isAlive() || !prey.isInWater() || !(prey instanceof AbstractFish)) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(prey.getType());
        if (id == null || id.getPath().equals("dunkleosteus")
                || id.getPath().equals("pleciosaurus")
                || id.getPath().equals("archelon")
                || id.getPath().equals("diplocaulus")) {
            return false;
        }
        var maxHealth = prey.getAttribute(Attributes.MAX_HEALTH);
        return (maxHealth == null || maxHealth.getValue() <= 12.0D)
                && prey.getY() <= this.getY() + 3.0D;
    }

    private void startHunt(LivingEntity prey) {
        this.huntTarget = prey;
        this.huntTicks = 0;
        this.huntDivingTicks = 0;
        this.huntStartedOnLand = !this.isInWater();
        this.nextHuntAt = this.tickCount + 600;
        this.setTarget(null);
        this.getNavigation().moveTo(prey, 1.0D);
    }

    private boolean tickHunt() {
        LivingEntity prey = this.huntTarget;
        this.huntTicks++;
        if (prey == null || !this.isAlive() || !this.isPrey(prey) || this.huntTicks > 160) {
            this.endHunt(false);
            return false;
        }

        double dx = prey.getX() - this.getX();
        double dy = prey.getY() - this.getY();
        double dz = prey.getZ() - this.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (!this.isDiving()) {
            if (flat > 9.0D) {
                this.getNavigation().moveTo(prey, 1.0D);
                return true;
            }
            if (!this.isInWater() && !this.onGround()) {
                return true;
            }
            this.noAiBeforeHunt = this.isNoAi();
            this.setNoAi(true);
            this.getNavigation().stop();
            this.setDiving(true);
            this.huntDivingTicks = 0;
        }

        this.huntDivingTicks++;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(yaw);
        this.setYHeadRot(yaw);

        if (this.huntStartedOnLand && !this.isInWater() && this.huntDivingTicks <= 7) {
            double horizontal = Math.max(0.0D, Math.min(0.32D, flat / 16.0D));
            double safeFlat = Math.max(flat, 1.0E-5D);
            this.setDeltaMovement(
                    dx / safeFlat * horizontal,
                    0.45D - this.huntDivingTicks * 0.055D,
                    dz / safeFlat * horizontal
            );
        } else {
            double safeDistance = Math.max(distance, 1.0E-5D);
            double boost = Math.max(0.0D, 1.0D - this.huntDivingTicks / 10.0D) * 0.25D;
            double speed = Math.min(0.55D, 0.3D + this.huntDivingTicks * 0.012D) + boost;
            this.setDeltaMovement(
                    dx / safeDistance * speed,
                    dy / safeDistance * speed,
                    dz / safeDistance * speed
            );
        }
        this.hasImpulse = true;

        if (distance < 1.4D) {
            prey.discard();
            this.heal(4.0F);
            this.endHunt(true);
        }
        return true;
    }

    private void endHunt(boolean ate) {
        boolean wasDiving = this.isDiving();
        this.huntTarget = null;
        this.huntTicks = 0;
        this.huntDivingTicks = 0;
        this.setDiving(false);
        if (wasDiving) {
            this.setNoAi(this.noAiBeforeHunt);
        }
        this.nextHuntAt = this.tickCount + 600;
        this.getNavigation().stop();
        if (ate) {
            this.noAiBeforeEating = this.isNoAi();
            this.setNoAi(true);
            this.setEating(true);
            this.eatingStartedTick = this.tickCount;
            this.eatingUntilTick = this.tickCount + 31;
            this.tameAfterEating = false;
        }
    }

    private boolean isFishFood(ItemStack stack) {
        return stack.is(Items.COD)
                || stack.is(Items.SALMON)
                || stack.is(Items.TROPICAL_FISH)
                || stack.is(Items.PUFFERFISH)
                || stack.is(Items.COOKED_COD)
                || stack.is(Items.COOKED_SALMON)
                || stack.is(ModItems.CONTENT_ITEMS.get("raw_small_fish_meat").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("cooked_small_fish_meat").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("raw_medium_fish_meat").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("cooked_medium_fish_meat").get());
    }

    private void checkForThreats() {
        if (this.isTame() || this.isOrderedToSit() || this.isRoaring()
                || this.tickCount < this.nextThreatCheck || this.fleeUntilTick > this.tickCount) {
            return;
        }
        this.nextThreatCheck = this.tickCount + 10;
        LivingEntity threat = this.findThreat();
        if (threat != null) {
            this.beginAlarm(threat.position(), true);
        }
    }

    private LivingEntity findThreat() {
        Vec3 view = this.getLookAngle();
        return this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(12.0D),
                entity -> {
                    if (entity == this || !entity.isAlive() || !this.isThreat(entity)) {
                        return false;
                    }
                    if (entity instanceof TamableAnimal tameable && tameable.isTame()) {
                        return false;
                    }
                    double dx = entity.getX() - this.getX();
                    double dz = entity.getZ() - this.getZ();
                    double distance = Math.sqrt(dx * dx + dz * dz);
                    return distance <= 4.0D || distance <= 12.0D
                            && (dx * view.x + dz * view.z) / Math.max(distance, 1.0E-6D) > -0.2D;
                }
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private boolean isThreat(LivingEntity entity) {
        if (entity instanceof Monster) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (id == null || (!id.getNamespace().equals("boh") && !id.getNamespace().equals("minecraft"))) {
            return false;
        }
        return switch (id.getPath()) {
            case "polar_bear", "wolf", "maip", "majungasaurus", "hutaraptor", "stenonichus", "thylacine" -> true;
            default -> false;
        };
    }

    private void beginAlarm(Vec3 source, boolean alertNearby) {
        if (this.isTame() || this.isOrderedToSit() || !this.isAlive() || this.isRoaring()
                || this.fleeUntilTick > this.tickCount) {
            return;
        }
        this.wakeFromSleep();
        if (this.huntTarget != null) {
            this.endHunt(false);
        }
        this.pendingAlarmSource = source;
        this.roarStartedTick = this.tickCount;
        this.roarUntilTick = this.tickCount + 25;
        this.roarAlertAt = alertNearby ? this.tickCount + 10 : Integer.MAX_VALUE;
        this.noAiBeforeRoar = this.isNoAi();
        this.setRoaring(true);
        this.playSound(ModSounds.GRAN_ALCA_ROAR.get(), 2.0F, this.getVoicePitch());
        this.setNoAi(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void tickRoar() {
        if (this.pendingAlarmSource == null) {
            this.setRoaring(false);
            this.setNoAi(this.noAiBeforeRoar);
            return;
        }

        if (this.tickCount >= this.roarAlertAt) {
            Vec3 source = this.pendingAlarmSource;
            this.roarAlertAt = Integer.MAX_VALUE;
            for (GranAlcaEntity other : this.level().getEntitiesOfClass(
                    GranAlcaEntity.class,
                    this.getBoundingBox().inflate(24.0D),
                    entity -> entity != this && entity.isAlive()
                            && !entity.isTame() && !entity.isOrderedToSit()
            )) {
                other.beginFlee(source);
            }
        }

        if (this.tickCount >= this.roarUntilTick) {
            Vec3 source = this.pendingAlarmSource;
            this.pendingAlarmSource = null;
            this.setRoaring(false);
            this.setNoAi(this.noAiBeforeRoar);
            this.beginFlee(source);
        }
    }

    private void beginFlee(Vec3 source) {
        if (this.isTame() || this.isOrderedToSit() || !this.isAlive()) {
            return;
        }
        this.wakeFromSleep();
        if (this.huntTarget != null) {
            this.endHunt(false);
        }
        this.fleeUntilTick = this.tickCount + 200;
        this.threatPosition = source;
        this.nextFleePath = 0;
        this.getNavigation().stop();
    }

    private void tickFlee() {
        if (this.tickCount < this.nextFleePath) {
            return;
        }
        this.nextFleePath = this.tickCount + 10;

        if (this.isInWater()) {
            Vec3 away = this.position().subtract(
                    this.threatPosition == null ? this.position().add(1, 0, 0) : this.threatPosition
            );
            if (away.lengthSqr() < 1.0E-6D) {
                away = new Vec3(this.random.nextDouble() - 0.5D, 0.0D, this.random.nextDouble() - 0.5D);
            }
            away = away.normalize().scale(8.0D);
            this.getNavigation().moveTo(this.getX() + away.x, this.getY(), this.getZ() + away.z, 1.5D);
            return;
        }

        BlockPos water = this.findWaterTarget(16, true);
        if (water == null) {
            water = this.findWaterTarget(16, false);
        }
        if (water != null) {
            double distance = this.distanceToSqr(Vec3.atCenterOf(water));
            if (!this.isBaby() && this.onGround() && distance <= 36.0D
                    && this.tickCount >= this.nextJumpCheck) {
                this.startWaterJump(water);
            } else {
                this.getNavigation().moveTo(water.getX() + 0.5D, water.getY(), water.getZ() + 0.5D, 1.8D);
            }
            return;
        }

        Vec3 away = this.position().subtract(
                this.threatPosition == null ? this.position().add(1, 0, 0) : this.threatPosition
        );
        if (away.lengthSqr() < 1.0E-6D) {
            away = new Vec3(this.random.nextDouble() - 0.5D, 0.0D, this.random.nextDouble() - 0.5D);
        }
        away = away.normalize().scale(8.0D);
        this.getNavigation().moveTo(this.getX() + away.x, this.getY(), this.getZ() + away.z, 1.9D);
    }

    private BlockPos findWaterTarget(int range, boolean deep) {
        BlockPos origin = this.blockPosition();
        for (int radius = 1; radius <= range; radius++) {
            for (int step = 0; step < 16; step++) {
                double angle = step * (Math.PI / 8.0D);
                int x = (int) Math.floor(this.getX() + Math.cos(angle) * radius);
                int z = (int) Math.floor(this.getZ() + Math.sin(angle) * radius);
                for (int dy = 0; dy >= -5; dy--) {
                    BlockPos water = new BlockPos(x, origin.getY() + dy, z);
                    if (!this.level().getFluidState(water).is(FluidTags.WATER)
                            || !this.level().getBlockState(water.above()).isAir()) {
                        continue;
                    }
                    if (deep && !this.level().getFluidState(water.below()).is(FluidTags.WATER)) {
                        continue;
                    }
                    return water.above();
                }
            }
        }
        return null;
    }

    private BlockPos findShore(int range) {
        BlockPos origin = this.blockPosition();
        for (int radius = 1; radius <= range; radius++) {
            for (int step = 0; step < 16; step++) {
                double angle = step * (Math.PI / 8.0D);
                int x = (int) Math.floor(this.getX() + Math.cos(angle) * radius);
                int z = (int) Math.floor(this.getZ() + Math.sin(angle) * radius);
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos ground = new BlockPos(x, origin.getY() + dy, z);
                    BlockState groundState = this.level().getBlockState(ground);
                    if (groundState.getCollisionShape(this.level(), ground).isEmpty()
                            || !this.level().getBlockState(ground.above()).isAir()) {
                        continue;
                    }
                    return ground.above();
                }
            }
        }
        return null;
    }

    private void updateWaterExit() {
        if (!this.isInWater()) {
            if (this.onGround()) {
                this.waterExitAt = 0;
                this.shoreTarget = null;
            }
            return;
        }
        if (this.waterExitAt == 0) {
            this.waterExitAt = this.tickCount + 200 + this.random.nextInt(300);
        }
        if (this.isTame() || this.fleeUntilTick > this.tickCount) {
            return;
        }
        long dayTime = Math.floorMod(this.level().getDayTime(), 24000L);
        boolean night = dayTime >= 13000L && dayTime <= 23000L;
        if (this.tickCount >= this.waterExitAt || night) {
            if (this.shoreTarget == null || this.tickCount >= this.nextShoreSearch) {
                this.nextShoreSearch = this.tickCount + 20;
                this.shoreTarget = this.findShore(20);
            }
            if (this.shoreTarget != null) {
                this.getNavigation().moveTo(
                        this.shoreTarget.getX() + 0.5D, this.shoreTarget.getY(),
                        this.shoreTarget.getZ() + 0.5D, 1.2D
                );
            }
        }
    }

    private void tryStartWaterJump() {
        if (this.isBaby() || !this.onGround() || this.isInWater()
                || this.isPassenger() || this.isOrderedToSit()
                || this.tickCount < this.nextJumpCheck || this.random.nextFloat() >= 0.1F) {
            return;
        }
        this.nextJumpCheck = this.tickCount + 600;
        BlockPos water = this.findWaterTarget(6, true);
        if (water != null) {
            this.startWaterJump(water);
        }
    }

    private void startWaterJump(BlockPos target) {
        if (this.jumpTicks >= 0 || this.isBaby() || this.isInWater()) {
            return;
        }
        this.jumpTarget = target.immutable();
        this.jumpTicks = 0;
        this.jumpAnimationStartedTick = this.tickCount;
        this.jumpWetTicks = -1;
        this.noAiBeforeJump = this.isNoAi();
        this.setNoAi(true);
        this.setGliding(false);
        this.getNavigation().stop();
        this.nextJumpCheck = this.tickCount + 600;
    }

    private void tickWaterJump() {
        this.jumpTicks++;
        if (this.jumpTarget == null || this.jumpTicks > 70) {
            this.endWaterJump();
            return;
        }
        if (this.isInWater()) {
            if (this.jumpWetTicks < 0) {
                this.jumpWetTicks = 0;
                this.setGliding(false);
                this.waterExitAt = this.tickCount + 200 + this.random.nextInt(300);
            } else {
                this.jumpWetTicks++;
            }
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.65D, 0.35D, 0.65D));
            if (this.jumpWetTicks >= 10) {
                this.endWaterJump();
            }
            return;
        }

        double dx = this.jumpTarget.getX() + 0.5D - this.getX();
        double dz = this.jumpTarget.getZ() + 0.5D - this.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (flat < 1.0E-5D) {
            flat = 1.0E-5D;
        }
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(yaw);
        this.setYHeadRot(yaw);

        if (this.jumpTicks <= 5) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }

        int riseTick = this.jumpTicks - 5;
        double dirX = dx / flat;
        double dirZ = dz / flat;
        double horizontalSpeed = Math.max(0.2D, Math.min(0.42D, flat / 16.0D));
        if (riseTick <= 8) {
            this.setDeltaMovement(dirX * horizontalSpeed, 0.45D - riseTick * 0.055D, dirZ * horizontalSpeed);
            return;
        }

        this.setGliding(true);
        int diveTick = riseTick - 8;
        double speed = Math.min(0.6D, 0.34D + diveTick * 0.025D)
                + Math.max(0.0D, 1.0D - diveTick / 8.0D) * 0.2D;
        double targetY = this.jumpTarget.getY() - 1.0D - this.getY();
        double distance = Math.sqrt(dx * dx + targetY * targetY + dz * dz);
        double horizontal = Math.min(speed * 0.6D, flat * 0.5D + 0.08D);
        double vertical = Math.min(-0.12D, targetY / Math.max(distance, 1.0E-5D) * speed);
        BlockPos below = BlockPos.containing(
                this.getX() + dirX * 0.8D, this.getY() - 0.4D, this.getZ() + dirZ * 0.8D
        );
        BlockState belowState = this.level().getBlockState(below);
        if (!belowState.isAir() && !this.level().getFluidState(below).is(FluidTags.WATER)) {
            vertical = 0.1D;
        }
        this.setDeltaMovement(dirX * horizontal, vertical, dirZ * horizontal);
        if (this.onGround() && diveTick > 2) {
            this.endWaterJump();
        }
    }

    private void endWaterJump() {
        if (!this.isInWater() && this.onGround()) {
            this.landStartedTick = this.tickCount;
        }
        this.jumpTicks = -1;
        this.jumpAnimationStartedTick = -1;
        this.jumpWetTicks = -1;
        this.jumpTarget = null;
        this.setGliding(false);
        this.setNoAi(this.noAiBeforeJump);
    }

    private boolean tickIceSlide() {
        if (this.slideTicks > 0) {
            this.slideTicks++;
            this.slideOffIceTicks = this.isOnIce() ? 0 : this.slideOffIceTicks + 1;
            if (this.slideTicks >= this.slideDuration || this.slideOffIceTicks > 5
                    || this.isInWater() || this.slideDirection == null) {
                this.slideTicks = 0;
                this.slideDirection = null;
                return false;
            }
            this.getNavigation().stop();
            double speed = 0.42D * (1.0D - (double) this.slideTicks / this.slideDuration) + 0.14D;
            Vec3 current = this.getDeltaMovement();
            this.setDeltaMovement(this.slideDirection.x * speed, current.y, this.slideDirection.z * speed);
            return true;
        }

        if (this.tickCount < this.nextSlideCheck || !this.onGround() || !this.isOnIce()) {
            return false;
        }
        this.nextSlideCheck = this.tickCount + 10;
        Vec3 velocity = this.getDeltaMovement();
        double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        if (horizontal < 0.03D || this.random.nextFloat() >= 0.3F) {
            return false;
        }
        this.slideDirection = new Vec3(velocity.x / horizontal, 0.0D, velocity.z / horizontal);
        this.slideTicks = 1;
        this.slideDuration = 40 + this.random.nextInt(30);
        this.slideOffIceTicks = 0;
        this.getNavigation().stop();
        return true;
    }

    private boolean isOnIce() {
        BlockState below = this.level().getBlockState(this.blockPosition().below());
        return below.is(Blocks.ICE) || below.is(Blocks.PACKED_ICE)
                || below.is(Blocks.BLUE_ICE) || below.is(Blocks.FROSTED_ICE);
    }

    private void tryStartNightRest() {
        if (this.tickCount < this.nextSleepCheck) {
            return;
        }
        this.nextSleepCheck = this.tickCount + 100;
        if (this.isTame() || this.isInWater() || !this.onGround()
                || this.isPassenger() || this.isOrderedToSit()
                || this.fleeUntilTick > this.tickCount || this.jumpTicks >= 0
                || this.tickCount - this.lastHurtTick < 300
                || !this.isNight() || this.findThreat() != null) {
            return;
        }
        this.noAiBeforeSleep = this.isNoAi();
        this.setSleeping(true);
        this.setNoAi(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
    }

    private boolean isNight() {
        if (this.level().dimension() != Level.OVERWORLD) {
            return false;
        }
        long dayTime = Math.floorMod(this.level().getDayTime(), 24000L);
        return dayTime >= 13000L && dayTime < 23000L;
    }

    private void wakeFromSleep() {
        if (!this.isSleeping()) {
            return;
        }
        this.setSleeping(false);
        this.setNoAi(this.noAiBeforeSleep);
        this.nextSleepCheck = this.tickCount + 100;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide) {
            this.wakeFromSleep();
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide && this.isAlive()) {
            this.lastHurtTick = this.tickCount;
            LivingEntity attacker = source.getEntity() instanceof LivingEntity living ? living : null;
            if (!this.isTame() && !this.isOrderedToSit() && attacker != null) {
                if (attacker.getMaxHealth() > 20.0F || this.getHealth() < 10.0F || this.isBaby()) {
                    this.beginAlarm(attacker.position(), true);
                } else if (attacker != this && attacker.isAlive()) {
                    this.setTarget(attacker);
                }
            }
        }
        return hurt;
    }

    @Override
    public net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (this.isTame() && this.isOwnedBy(player) && !this.isBaby()
                && !this.isChested() && stack.is(Items.CHEST)) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                this.setChested(true);
                this.playSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_GENERIC, 0.8F, 1.0F);
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isOwnedBy(player)) {
            if (player.isShiftKeyDown() && !this.isFishFood(stack) && !stack.is(Items.CHEST)) {
                if (!this.level().isClientSide) {
                    this.setOrderedToSit(!this.isOrderedToSit());
                    this.getNavigation().stop();
                }
                return net.minecraft.world.InteractionResult.sidedSuccess(this.level().isClientSide);
            }

            if (!player.isShiftKeyDown() && this.isChested()) {
                if (!this.level().isClientSide) {
                    player.openMenu(new SimpleMenuProvider(
                            (containerId, inventory, user) -> new HopperMenu(containerId, inventory, this.cargo),
                            Component.translatable("container.hopper")
                    ));
                }
                return net.minecraft.world.InteractionResult.sidedSuccess(this.level().isClientSide);
            }

            if (stack.isEmpty()) {
                return net.minecraft.world.InteractionResult.sidedSuccess(this.level().isClientSide);
            }
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("GranAlcaVariant", this.getVariant());
        tag.putBoolean("GranAlcaSleeping", this.isSleeping());
        tag.putBoolean("GranAlcaChested", this.isChested());
        ContainerHelper.saveAllItems(tag, this.copyCargoItems());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setVariant(tag.getInt("GranAlcaVariant"));
        this.lastBabyState = null;
        this.applyAgeAttributes();
        this.setChested(tag.getBoolean("GranAlcaChested"));
        NonNullList<ItemStack> loadedItems = NonNullList.withSize(5, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, loadedItems);
        for (int slot = 0; slot < this.cargo.getContainerSize(); slot++) {
            this.cargo.setItem(slot, loadedItems.get(slot));
        }
        this.setSleeping(tag.getBoolean("GranAlcaSleeping"));
        if (this.isSleeping()) {
            this.noAiBeforeSleep = false;
            this.setNoAi(true);
        }
    }

    private NonNullList<ItemStack> copyCargoItems() {
        NonNullList<ItemStack> items = NonNullList.withSize(this.cargo.getContainerSize(), ItemStack.EMPTY);
        for (int slot = 0; slot < this.cargo.getContainerSize(); slot++) {
            items.set(slot, this.cargo.getItem(slot).copy());
        }
        return items;
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        if (this.isChested()) {
            this.spawnAtLocation(Items.CHEST);
            this.setChested(false);
        }
        if (!this.isBaby()) {
            this.spawnAtLocation(new ItemStack(Items.FEATHER, this.random.nextInt(3) + 1));
            this.spawnAtLocation(new ItemStack(
                    ModItems.CONTENT_ITEMS.get("raw_small_beast_meat").get(),
                    this.random.nextInt(2) + 1
            ));
        }
        for (int slot = 0; slot < this.cargo.getContainerSize(); slot++) {
            ItemStack stack = this.cargo.removeItemNoUpdate(slot);
            if (!stack.isEmpty()) {
                this.spawnAtLocation(stack);
            }
        }
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        AmphibiousPathNavigation navigation = new AmphibiousPathNavigation(this, level);
        navigation.setCanFloat(true);
        return navigation;
    }
}
