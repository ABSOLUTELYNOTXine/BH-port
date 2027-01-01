package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.entity.control.CreatureSwimmingMoveControl;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraftforge.network.NetworkHooks;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

public final class GranAlcaEntity extends GroundCreatureEntity implements MenuProvider {
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SLEEPING =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GLIDING =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHESTED =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> EATING =
            SynchedEntityData.defineId(GranAlcaEntity.class, EntityDataSerializers.BOOLEAN);
    private final SimpleContainer chestInventory = new SimpleContainer(5) {
        @Override
        public boolean stillValid(Player player) {
            return GranAlcaEntity.this.isAlive()
                    && GranAlcaEntity.this.isChested()
                    && GranAlcaEntity.this.isOwnedBy(player)
                    && GranAlcaEntity.this.distanceToSqr(player) <= 64.0D;
        }
    };
    private static final Set<String> FISH_FAMILY_ENTITY_IDS = Set.of(
            "minecraft:cod",
            "minecraft:salmon",
            "minecraft:tropical_fish",
            "minecraft:pufferfish",
            "boh:sabertooth_salmon",
            "boh:palaeoniscum",
            "boh:sacabambaspis",
            "boh:slovenicus",
            "boh:thoracopterus",
            "boh:dunkleosteus",
            "boh:pleciosaurus",
            "boh:diplocaulus"
    );
    private static final Set<String> EXCLUDED_HUNT_PREY = Set.of(
            "boh:dunkleosteus",
            "boh:pleciosaurus",
            "boh:archelon",
            "boh:diplocaulus"
    );

    private int nextFoodSearch;
    private int nextHuntCheck;
    private int huntTicks = -1;
    private int huntDiveTick = -1;
    private int eatingUntilTick;
    private LivingEntity huntPrey;
    private boolean huntFromLand;
    private boolean noAiBeforeHunt;
    private boolean noAiBeforeEating;
    private boolean healAfterEating;
    private boolean tameAfterEating;
    private int nextSleepCheck;
    private int lastHurtTick = -10_000;
    private int fleeUntilTick;
    private int nextFleePath;
    private int nextThreatCheck;
    private int waterExitAt;
    private int nextShoreSearch;
    private int nextJumpCheck;
    private int jumpTicks = -1;
    private int jumpWetTicks = -1;
    private int slideTicks;
    private int slideDuration;
    private int slideOffIceTicks;
    private int nextSlideCheck;
    private Vec3 threatPosition;
    private BlockPos jumpTarget;
    private BlockPos shoreTarget;
    private Vec3 slideDirection;
    private boolean noAiBeforeSleep;
    private boolean noAiBeforeJump;
    private Boolean lastBabyAttributeState;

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
        this.entityData.define(CHESTED, false);
        this.entityData.define(EATING, false);
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    private void setVariant(int variant) {
        this.entityData.set(VARIANT, Math.floorMod(variant, 2));
    }

    public void initializeHatchVariant() {
        this.setVariant(this.random.nextInt(2));
        this.lastBabyAttributeState = null;
        this.updateAgeAttributes();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.17D)
                .add(Attributes.ATTACK_DAMAGE, 3.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.3D, true));
        this.targetSelector.addGoal(2, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                LivingEntity attacker = GranAlcaEntity.this.getLastHurtByMob();
                return !GranAlcaEntity.this.isBaby()
                        && attacker != null
                        && attacker != GranAlcaEntity.this
                        && !(attacker instanceof GranAlcaEntity)
                        && attacker.getMaxHealth() <= 20.0F
                        && super.canUse();
            }
        });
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
        if (reason == MobSpawnType.NATURAL) {
            this.setAge(this.random.nextInt(100) < 10 ? -24_000 : 0);
        }
        this.updateAgeAttributes();
        return result;
    }

    private void updateAgeAttributes() {
        boolean baby = this.isBaby();
        if (this.lastBabyAttributeState != null && this.lastBabyAttributeState == baby) {
            return;
        }
        var maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (maxHealth != null) {
            maxHealth.setBaseValue(baby ? 8.0D : 24.0D);
            this.setHealth(Math.min(this.getHealth(), this.getMaxHealth()));
        }
        if (movement != null) {
            movement.setBaseValue(baby ? 0.18D : 0.17D);
        }
        this.lastBabyAttributeState = baby;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.5F, 0.6F)
                : EntityDimensions.scalable(0.9F, 1.8F);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void spawnChildFromBreeding(ServerLevel level, Animal partner) {
        if (!(partner instanceof GranAlcaEntity)) {
            return;
        }
        this.setAge(6000);
        partner.setAge(6000);
        this.resetLove();
        partner.resetLove();
        level.broadcastEntityEvent(this, (byte) 18);
        var egg = ModItems.CONTENT_ITEMS.get("gran_alca_egg");
        if (egg != null) {
            this.spawnAtLocation(egg.get());
        }
    }


    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SLEEPING, false);
        this.entityData.define(GLIDING, false);
        this.entityData.define(CHESTED, false);
        this.entityData.define(EATING, false);
    }

    public boolean isEating() {
        return this.entityData.get(EATING);
    }

    private void setEating(boolean eating) {
        this.entityData.set(EATING, eating);
    }

    public boolean isChested() {
        return this.entityData.get(CHESTED);
    }

    private void setChested(boolean chested) {
        this.entityData.set(CHESTED, chested);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.boh.gran_alca_inventory");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (!this.isChested() || !this.isOwnedBy(player)) {
            return null;
        }
        return new HopperMenu(containerId, playerInventory, this.chestInventory);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (this.isTame() && !this.isBaby() && !this.isChested() && held.is(Items.CHEST)) {
            if (!this.level().isClientSide) {
                this.setChested(true);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                this.playSound(SoundEvents.ARMOR_EQUIP_GENERIC, 1.0F, 1.0F);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isChested() && this.isTame()) {
            boolean interactionCanToggleSit = !held.is(Items.CHEST) && !this.isFishFood(held);
            if (player.isCrouching() && interactionCanToggleSit && this.isOwnedBy(player)) {
                if (!this.level().isClientSide) {
                    this.setOrderedToSit(!this.isOrderedToSit());
                    this.getNavigation().stop();
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }

            if (this.isOwnedBy(player) && !player.isCrouching()
                    && interactionCanToggleSit && !this.level().isClientSide
                    && player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer, this);
                return InteractionResult.sidedSuccess(false);
            }
        }

        return super.mobInteract(player, hand);
    }

    public boolean isSleeping() {
        return this.entityData.get(SLEEPING);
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
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.updateAgeAttributes();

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
        if (this.eatingUntilTick > this.tickCount) {
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (this.eatingUntilTick != 0) {
            this.eatingUntilTick = 0;
            this.setEating(false);
            this.setNoAi(this.noAiBeforeEating);
            this.playSound(SoundEvents.GENERIC_EAT, 0.9F, 0.9F);
            if (this.healAfterEating) {
                this.heal(4.0F);
            }
            if (this.tameAfterEating && !this.isTame()) {
                this.tryTameFromNearbyPlayer();
            }
            this.healAfterEating = false;
            this.tameAfterEating = false;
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

        if (this.tickIceSlide()) {
            return;
        }

        if (this.isOrderedToSit() && this.huntTicks >= 0) {
            this.cancelHunt();
        }
        if (this.huntTicks >= 0) {
            this.tickHunt();
            return;
        }

        if (!this.isTame() && !this.isOrderedToSit() && this.tickCount >= this.nextFoodSearch) {
            this.nextFoodSearch = this.tickCount + 10;
            boolean foundDroppedFood = this.tickForaging();
            if (!foundDroppedFood && !this.isBaby()
                    && this.tickCount >= this.nextHuntCheck
                    && (this.onGround() || this.isInWater())) {
                this.nextHuntCheck = this.tickCount + 10;
                LivingEntity prey = this.findHuntPrey();
                if (prey != null) {
                    this.startHunt(prey);
                }
            }
        }

        this.tryStartWaterJump();
        this.tryStartNightRest();
    }

    private boolean tickForaging() {
        ItemEntity food = this.level().getEntitiesOfClass(
                ItemEntity.class,
                this.getBoundingBox().inflate(8.0D),
                item -> item.isAlive() && this.isFishFood(item.getItem())
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (food == null) {
            return false;
        }
        if (this.distanceToSqr(food) > 1.44D) {
            this.getNavigation().moveTo(food, 1.0D);
            return true;
        }

        this.getNavigation().stop();
        ItemStack stack = food.getItem();
        if (stack.getCount() <= 1) {
            food.discard();
        } else {
            stack.shrink(1);
            food.setItem(stack);
        }
        this.beginEating(true, !this.isTame());
        return true;
    }

    private void beginEating(boolean healWhenFinished, boolean tryTameWhenFinished) {
        this.noAiBeforeEating = this.isNoAi();
        this.setNoAi(true);
        this.setEating(true);
        this.eatingUntilTick = this.tickCount + 30;
        this.healAfterEating = healWhenFinished;
        this.tameAfterEating = tryTameWhenFinished && !this.isTame();
        this.getNavigation().stop();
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

    private LivingEntity findHuntPrey() {
        return this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(16.0D),
                this::isHuntPrey
        ).stream()
                .filter(prey -> {
                    double dx = prey.getX() - this.getX();
                    double dz = prey.getZ() - this.getZ();
                    double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
                    return horizontalDistance < 16.0D && this.getY() - prey.getY() > -3.0D;
                })
                .min(java.util.Comparator.comparingDouble(prey -> {
                    double dx = prey.getX() - this.getX();
                    double dz = prey.getZ() - this.getZ();
                    return dx * dx + dz * dz;
                }))
                .orElse(null);
    }

    private boolean isHuntPrey(LivingEntity prey) {
        if (prey == this || !prey.isAlive() || !prey.isInWater()
                || prey.getTags().contains("ichty_taken")) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(prey.getType());
        if (id == null) {
            return false;
        }
        String key = id.toString();
        return FISH_FAMILY_ENTITY_IDS.contains(key)
                && !EXCLUDED_HUNT_PREY.contains(key)
                && prey.getHealth() > 0.0F
                && prey.getMaxHealth() <= 12.0F;
    }

    private void startHunt(LivingEntity prey) {
        if (this.isTame() || this.isBaby() || this.isOrderedToSit()
                || !this.isAlive() || this.huntTicks >= 0) {
            return;
        }
        this.huntPrey = prey;
        this.huntTicks = 0;
        this.huntDiveTick = -1;
        this.huntFromLand = false;
        this.getNavigation().moveTo(prey, 0.22D);
    }

    private void tickHunt() {
        LivingEntity prey = this.huntPrey;
        this.huntTicks++;
        if (this.huntTicks > 160 || prey == null || !this.isHuntPrey(prey)) {
            this.cancelHunt();
            return;
        }

        double dx = prey.getX() - this.getX();
        double dy = prey.getY() - this.getY();
        double dz = prey.getZ() - this.getZ();
        double flatDistance = Math.sqrt(dx * dx + dz * dz);
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (flatDistance < 1.0E-5D) {
            flatDistance = 1.0E-5D;
        }
        if (distance < 1.0E-5D) {
            distance = 1.0E-5D;
        }

        if (this.huntDiveTick < 0) {
            if (flatDistance > 9.0D) {
                this.getNavigation().moveTo(prey, 0.22D);
                return;
            }
            if (!this.isInWater() && !this.onGround()) {
                return;
            }

            this.huntDiveTick = this.huntTicks;
            this.huntFromLand = !this.isInWater();
            this.noAiBeforeHunt = this.isNoAi();
            this.setNoAi(true);
            this.setGliding(true);
            this.getNavigation().stop();
        }

        int diveProgress = this.huntTicks - this.huntDiveTick;
        if (this.huntFromLand && diveProgress <= 7 && !this.isInWater()) {
            this.setDeltaMovement(
                    dx / flatDistance * 0.32D,
                    0.45D - diveProgress * 0.055D,
                    dz / flatDistance * 0.32D
            );
        } else {
            double boost = Math.max(0.0D, 1.0D - diveProgress / 10.0D) * 0.25D;
            double speed = Math.min(0.55D, 0.3D + diveProgress * 0.012D) + boost;
            this.setDeltaMovement(
                    dx / distance * speed,
                    dy / distance * speed,
                    dz / distance * speed
            );
        }

        if (distance < 1.4D) {
            prey.discard();
            this.heal(4.0F);
            this.playSound(SoundEvents.GENERIC_EAT, 0.9F, 1.1F);
            this.cancelHunt();
            this.beginEating(false, false);
        }
    }

    private void cancelHunt() {
        if (this.huntTicks < 0) {
            return;
        }
        boolean wasDiving = this.huntDiveTick >= 0;
        this.huntTicks = -1;
        this.huntDiveTick = -1;
        this.huntPrey = null;
        this.huntFromLand = false;
        if (wasDiving) {
            this.setGliding(false);
            this.setNoAi(this.noAiBeforeHunt);
        }
        this.nextHuntCheck = this.tickCount + 600;
        this.getNavigation().stop();
    }

    private void checkForThreats() {
        if (this.isTame() || this.isOrderedToSit() || this.tickCount < this.nextThreatCheck
                || this.fleeUntilTick > this.tickCount) {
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
        if (this.isTame() || this.isOrderedToSit() || !this.isAlive()) {
            return;
        }
        this.wakeFromSleep();
        this.cancelHunt();
        this.fleeUntilTick = this.tickCount + 200;
        this.threatPosition = source;
        this.nextFleePath = 0;
        this.getNavigation().stop();
        if (alertNearby) {
            for (GranAlcaEntity other : this.level().getEntitiesOfClass(
                    GranAlcaEntity.class,
                    this.getBoundingBox().inflate(24.0D),
                    entity -> entity != this && entity.isAlive()
                            && !entity.isTame() && !entity.isOrderedToSit()
            )) {
                other.beginAlarm(source, false);
            }
        }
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
        this.cancelHunt();
        this.jumpTarget = target.immutable();
        this.jumpTicks = 0;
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
        this.jumpTicks = -1;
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
                || this.fleeUntilTick > this.tickCount || this.jumpTicks >= 0 || this.huntTicks >= 0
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
            if (!this.isTame() && !this.isOrderedToSit() && attacker != null
                    && (attacker.getMaxHealth() > 20.0F || this.getHealth() < 10.0F || this.isBaby())) {
                this.beginAlarm(attacker.position(), true);
            }
        }
        return hurt;
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        if (this.isChested()) {
            this.spawnAtLocation(Items.CHEST);
            this.setChested(false);
        }
        for (ItemStack stack : this.chestInventory.removeAllItems()) {
            if (!stack.isEmpty()) {
                this.spawnAtLocation(stack);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.huntTicks >= 0 && this.huntDiveTick >= 0) {
            tag.putBoolean("NoAI", this.noAiBeforeHunt);
        } else if (this.eatingUntilTick > this.tickCount) {
            tag.putBoolean("NoAI", this.noAiBeforeEating);
        }
        tag.putInt("GranAlcaVariant", this.getVariant());
        tag.putBoolean("GranAlcaSleeping", this.isSleeping());
        tag.putBoolean("GranAlcaChested", this.isChested());
        CompoundTag inventoryTag = new CompoundTag();
        for (int slot = 0; slot < this.chestInventory.getContainerSize(); slot++) {
            ItemStack stack = this.chestInventory.getItem(slot);
            if (!stack.isEmpty()) {
                inventoryTag.put("Slot" + slot, stack.save(new CompoundTag()));
            }
        }
        tag.put("GranAlcaInventory", inventoryTag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("GranAlcaVariant", 3)) {
            this.setVariant(tag.getInt("GranAlcaVariant"));
        }
        this.setSleeping(tag.getBoolean("GranAlcaSleeping"));
        this.setChested(tag.getBoolean("GranAlcaChested"));
        if (tag.contains("GranAlcaInventory", 10)) {
            CompoundTag inventoryTag = tag.getCompound("GranAlcaInventory");
            for (int slot = 0; slot < this.chestInventory.getContainerSize(); slot++) {
                String slotKey = "Slot" + slot;
                ItemStack stack = inventoryTag.contains(slotKey, 10)
                        ? ItemStack.of(inventoryTag.getCompound(slotKey))
                        : ItemStack.EMPTY;
                this.chestInventory.setItem(slot, stack);
            }
        }
        if (this.isSleeping()) {
            this.noAiBeforeSleep = false;
            this.setNoAi(true);
        }
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        AmphibiousPathNavigation navigation = new AmphibiousPathNavigation(this, level);
        navigation.setCanFloat(true);
        return navigation;
    }
}
