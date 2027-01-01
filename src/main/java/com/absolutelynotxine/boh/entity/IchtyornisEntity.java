package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Set;

public final class IchtyornisEntity extends FlyingCreatureEntity {
    private static final EntityDataAccessor<Boolean> BEDROCK_DIVING =
            SynchedEntityData.defineId(IchtyornisEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BEDROCK_EATING =
            SynchedEntityData.defineId(IchtyornisEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BEDROCK_ATTACKING =
            SynchedEntityData.defineId(IchtyornisEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BEDROCK_CALLING =
            SynchedEntityData.defineId(IchtyornisEntity.class, EntityDataSerializers.BOOLEAN);

    private static final Set<String> PREY_TYPES = Set.of(
            "cod",
            "salmon",
            "tropical_fish",
            "pufferfish",
            "palaeoniscum",
            "sabertooth_salmon",
            "sacabambaspis"
    );

    private WaterAnimal targetFish;
    private LivingEntity carriedFish;
    private int nextHuntSearch;
    private int huntingTicks;
    private int carryingTicks;
    private int eatingTicks;
    private boolean diving;
    private Boolean lastBabyMovementState;
    private int nextBabyCall = -1;
    private int babyCallUntil = -1;
    private int attackAnimationUntil = -1;

    public IchtyornisEntity(EntityType<? extends IchtyornisEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BEDROCK_DIVING, false);
        this.entityData.define(BEDROCK_EATING, false);
        this.entityData.define(BEDROCK_ATTACKING, false);
        this.entityData.define(BEDROCK_CALLING, false);
    }

    public int getBedrockState() {
        if (this.entityData.get(BEDROCK_DIVING)) return 2;
        if (!this.onGround() && !this.isInWater()
                && (this.getDeltaMovement().horizontalDistance() * 20.0D > 2.0D
                || Math.abs(this.getDeltaMovement().y * 20.0D) > 1.5D)) {
            return 1;
        }
        return 0;
    }

    public boolean isEatingFish() {
        return this.entityData.get(BEDROCK_EATING);
    }

    public boolean isAttackingFish() {
        return this.entityData.get(BEDROCK_ATTACKING);
    }

    public boolean isCalling() {
        return this.entityData.get(BEDROCK_CALLING);
    }

    private void setCalling(boolean value) {
        this.entityData.set(BEDROCK_CALLING, value);
    }

    private void tickBabyCalling() {
        if (!this.isBaby()) {
            this.nextBabyCall = -1;
            this.babyCallUntil = -1;
            this.setCalling(false);
            return;
        }
        if (this.nextBabyCall < 0) {
            this.nextBabyCall = this.tickCount + 100 + this.random.nextInt(200);
        } else if (this.tickCount >= this.nextBabyCall) {
            this.nextBabyCall = this.tickCount + 400;
            if (this.onGround() && !this.isPassenger() && this.random.nextFloat() <= 0.75F) {
                this.babyCallUntil = this.tickCount + 52;
                this.setCalling(true);
            }
        }
        if (this.isCalling() && this.tickCount >= this.babyCallUntil) {
            this.babyCallUntil = -1;
            this.setCalling(false);
        }
    }

    private void setDiving(boolean value) {
        this.diving = value;
        this.entityData.set(BEDROCK_DIVING, value);
    }

    private void triggerAttackAnimation() {
        this.attackAnimationUntil = this.tickCount + 14;
        this.entityData.set(BEDROCK_ATTACKING, true);
    }

    private void tickAttackAnimation() {
        if (this.attackAnimationUntil >= 0 && this.tickCount >= this.attackAnimationUntil) {
            this.attackAnimationUntil = -1;
            this.entityData.set(BEDROCK_ATTACKING, false);
        }
    }

    private void setEatingFish(boolean value) {
        this.entityData.set(BEDROCK_EATING, value);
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
        if (reason == MobSpawnType.NATURAL) {
            this.setAge(this.random.nextInt(100) < 8 ? -24_000 : 0);
        }
        this.updateAgeMovement();
        return result;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.4F, 0.6F)
                : EntityDimensions.scalable(0.5F, 0.9F);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    private void updateAgeMovement() {
        boolean baby = this.isBaby();
        if (this.lastBabyMovementState != null && this.lastBabyMovementState == baby) {
            return;
        }
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        var flying = this.getAttribute(Attributes.FLYING_SPEED);
        if (movement != null) {
            movement.setBaseValue(baby ? 0.2D : 0.18D);
        }
        if (flying != null) {
            flying.setBaseValue(0.2D);
        }
        this.lastBabyMovementState = baby;
    }

    @Override
    protected Item[] getBreedingItems() {
        return this.getFishFoods();
    }

    @Override
    protected Item[] getTamingItems() {
        return this.getFishFoods();
    }

    @Override
    protected Item[] getTemptItems() {
        return this.getFishFoods();
    }

    private Item[] getFishFoods() {
        return new Item[]{
                Items.COD,
                Items.SALMON,
                Items.TROPICAL_FISH,
                Items.PUFFERFISH,
                Items.COOKED_COD,
                Items.COOKED_SALMON,
                ModItems.CONTENT_ITEMS.get("raw_small_fish_meat").get(),
                ModItems.CONTENT_ITEMS.get("cooked_small_fish_meat").get(),
                ModItems.CONTENT_ITEMS.get("raw_medium_fish_meat").get(),
                ModItems.CONTENT_ITEMS.get("cooked_medium_fish_meat").get()
        };
    }

    @Override
    public void spawnChildFromBreeding(ServerLevel level, Animal partner) {
        if (!(partner instanceof IchtyornisEntity)) {
            return;
        }
        this.setAge(6000);
        partner.setAge(6000);
        this.resetLove();
        partner.resetLove();
        level.broadcastEntityEvent(this, (byte) 18);
        var egg = ModItems.CONTENT_ITEMS.get("ichtyornis_egg");
        if (egg != null) {
            this.spawnAtLocation(egg.get());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.updateAgeMovement();
        this.tickBabyCalling();
        this.tickAttackAnimation();
        if (!this.hasEffect(MobEffects.SLOW_FALLING)) {
            this.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20_000, 0, true, false, false));
        }

        if (this.tickPerching()) {
            return;
        }

        if (this.carriedFish != null) {
            this.tickCarryingFish();
            return;
        }

        if (this.isBaby() || this.isOrderedToSit() || this.isPassenger()) {
            this.cancelHunt();
            return;
        }

        if (this.targetFish != null) {
            this.tickHunt();
            return;
        }

        if (this.tickCount < this.nextHuntSearch) {
            return;
        }
        this.nextHuntSearch = this.tickCount + 20;

        if (this.isTame()) {
            LivingEntity owner = this.getOwner();
            if (owner == null || this.distanceToSqr(owner) > 1600.0D) {
                return;
            }
        }

        this.targetFish = this.findPrey();
        if (this.targetFish != null) {
            this.huntingTicks = 0;
            this.setDiving(false);
            this.getNavigation().moveTo(
                    this.targetFish.getX(),
                    this.targetFish.getY() + 3.0D,
                    this.targetFish.getZ(),
                    1.1D
            );
        } else {
            this.wanderAboveWater();
        }
    }

    private boolean tickPerching() {
        if (this.getVehicle() instanceof Player rider) {
            if (!this.isOwnedBy(rider) || !this.hasGlove(rider)) {
                this.stopRiding();
                this.moveTo(
                        rider.getX(),
                        rider.getY() + 0.3D,
                        rider.getZ(),
                        this.getYRot(),
                        this.getXRot()
                );
                this.setDeltaMovement(Vec3.ZERO);
                return false;
            }

            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            return true;
        }

        if (!this.isTame() || this.isBaby() || this.isOrderedToSit()) {
            return false;
        }

        LivingEntity owner = this.getOwner();
        if (!(owner instanceof Player player)
                || !player.isAlive()
                || !this.hasGlove(player)
                || this.distanceToSqr(player) > 100.0D
                || player.getPassengers().stream().anyMatch(passenger -> passenger instanceof IchtyornisEntity)) {
            return false;
        }

        this.cancelHunt();
        this.getNavigation().stop();
        this.startRiding(player, true);
        return this.getVehicle() == player;
    }

    private boolean hasGlove(Player player) {
        ItemStack main = player.getItemBySlot(EquipmentSlot.MAINHAND);
        ItemStack offhand = player.getItemBySlot(EquipmentSlot.OFFHAND);
        var glove = ModItems.CONTENT_ITEMS.get("clawed_glove");
        return glove != null && (main.is(glove.get()) || offhand.is(glove.get()));
    }

    private WaterAnimal findPrey() {
        return this.level().getEntitiesOfClass(
                WaterAnimal.class,
                this.getBoundingBox().inflate(20.0D),
                this::isValidPrey
        ).stream().min(Comparator.comparingDouble(fish -> this.distanceToSqr(fish))).orElse(null);
    }

    private boolean isValidPrey(WaterAnimal fish) {
        if (!fish.isAlive() || fish.getVehicle() != null) {
            return false;
        }
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(fish.getType()).getPath();
        if (!PREY_TYPES.contains(id) || fish.getMaxHealth() > 12.0F) {
            return false;
        }
        if (!this.isShallowWater(fish.blockPosition())) {
            return false;
        }
        return true;
    }

    private boolean isShallowWater(BlockPos pos) {
        for (int y = 1; y <= 6; y++) {
            BlockState above = this.level().getBlockState(pos.above(y));
            if (above.isAir()) {
                return true;
            }
            if (!above.getFluidState().is(FluidTags.WATER)) {
                return false;
            }
        }
        return false;
    }

    private void tickHunt() {
        if (this.targetFish == null || !this.targetFish.isAlive() || this.targetFish.getVehicle() != null) {
            this.cancelHunt();
            this.nextHuntSearch = this.tickCount + 300;
            return;
        }

        this.huntingTicks++;
        if (this.huntingTicks > 100) {
            this.cancelHunt();
            this.nextHuntSearch = this.tickCount + 300;
            return;
        }

        double targetX = this.targetFish.getX();
        double targetY = this.targetFish.getY();
        double targetZ = this.targetFish.getZ();

        if (!this.diving) {
            double approachY = targetY + 3.0D;
            this.getNavigation().moveTo(targetX, approachY, targetZ, 1.15D);
            if (this.distanceToSqr(targetX, approachY, targetZ) < 4.0D) {
                this.setDiving(true);
            }
            return;
        }

        this.getNavigation().moveTo(targetX, targetY, targetZ, 1.45D);
        double horizontal = Math.pow(this.getX() - targetX, 2.0D)
                + Math.pow(this.getZ() - targetZ, 2.0D);
        if (horizontal <= 6.25D && Math.abs(this.getY() - targetY) <= 2.5D) {
            if (this.targetFish.startRiding(this, true)) {
                this.triggerAttackAnimation();
                this.carriedFish = this.targetFish;
                this.targetFish = null;
                this.carryingTicks = 0;
                this.eatingTicks = 0;
                this.setDiving(false);
                this.getNavigation().stop();
            }
        }
    }

    private void tickCarryingFish() {
        if (this.carriedFish == null || !this.carriedFish.isAlive()) {
            this.finishEatingFish();
            return;
        }

        this.carryingTicks++;
        if (this.carryingTicks <= 60) {
            if (this.tickCount % 10 == 0) {
                Vec3 direction = this.getLookAngle();
                this.getNavigation().moveTo(
                        this.getX() + direction.x * 3.0D,
                        this.getY() + 2.5D,
                        this.getZ() + direction.z * 3.0D,
                        1.0D
                );
            }
            return;
        }

        this.eatingTicks++;
        this.setEatingFish(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        if (this.eatingTicks == 50) {
            this.carriedFish.stopRiding();
            this.carriedFish.discard();
            this.carriedFish = null;
            this.heal(4.0F);
            this.level().playSound(
                    null,
                    this.blockPosition(),
                    SoundEvents.GENERIC_EAT,
                    SoundSource.NEUTRAL,
                    0.8F,
                    1.2F
            );
        }
        if (this.eatingTicks >= 78) {
            this.finishEatingFish();
        }
    }

    private void finishEatingFish() {
        this.setEatingFish(false);
        if (this.carriedFish != null) {
            this.carriedFish.stopRiding();
            this.carriedFish = null;
        }
        this.carryingTicks = 0;
        this.eatingTicks = 0;
        this.huntingTicks = 0;
        this.nextHuntSearch = this.tickCount + 400;
        this.getNavigation().stop();
    }

    private void cancelHunt() {
        this.setEatingFish(false);
        this.attackAnimationUntil = -1;
        this.entityData.set(BEDROCK_ATTACKING, false);
        this.targetFish = null;
        this.huntingTicks = 0;
        this.setDiving(false);
        if (this.carriedFish != null) {
            this.carriedFish.stopRiding();
            this.carriedFish = null;
        }
        this.carryingTicks = 0;
        this.eatingTicks = 0;
    }

    private void wanderAboveWater() {
        if (this.tickCount % 40 != 0 || !this.getNavigation().isDone()) {
            return;
        }
        BlockPos origin = this.blockPosition();
        for (int attempt = 0; attempt < 8; attempt++) {
            BlockPos target = origin.offset(
                    this.random.nextInt(13) - 6,
                    this.random.nextInt(5) - 2,
                    this.random.nextInt(13) - 6
            );
            if (!this.level().isEmptyBlock(target) || !this.level().isEmptyBlock(target.above())) {
                continue;
            }
            this.getNavigation().moveTo(
                    target.getX() + 0.5D,
                    target.getY() + 0.5D,
                    target.getZ() + 0.5D,
                    0.8D
            );
            return;
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return FlyingCreatureEntity.createAttributes(10.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.18D)
                .add(Attributes.FLYING_SPEED, 0.2D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D);
    }
}
