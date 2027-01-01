package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import com.absolutelynotxine.boh.entity.control.CreatureSwimmingMoveControl;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;
import java.util.Set;

public final class DunkleosteusEntity extends Cod {
    private static final int GRAB_DURATION = 120;
    private static final int GRAB_DAMAGE_INTERVAL = 20;
    private static final int TAME_ITEM_RADIUS = 16;
    private static final int TAME_MIN_DISTANCE = 5;
    private static final int FOOD_SEARCH_RADIUS = 10;
    private static final int BABY_GROWTH_TICKS = 24_000;
    private static final int GRAB_COOLDOWN_TICKS = 240;
    private static final float TAME_CHANCE = 0.7F;
    private static final EntityDataAccessor<Boolean> BABY_FORM =
            SynchedEntityData.defineId(DunkleosteusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> BEDROCK_SKIN_VARIANT =
            SynchedEntityData.defineId(DunkleosteusEntity.class, EntityDataSerializers.INT);

    private static final Set<String> TARGET_ENTITY_IDS = Set.of(
            "minecraft:cod",
            "minecraft:salmon",
            "minecraft:tropical_fish",
            "minecraft:squid",
            "minecraft:nautilus",
            "minecraft:drowned",
            "minecraft:dolphin",
            "minecraft:guardian",
            "minecraft:elder_guardian",
            "minecraft:axolotl"
    );

    private int grabTicks;
    private int grabDamageTicks;
    private int grabCooldownUntil;
    private int tameSearchTick;
    private int loveTicks;
    private int breedingCooldownUntil;
    private boolean lastBabyState;
    private int babyAgeTicks;

    public DunkleosteusEntity(EntityType<? extends Cod> type, Level level) {
        super(type, level);
        this.moveControl = new CreatureSwimmingMoveControl(this, 85, 10, 0.1F, 0.1F, true, 3.5F);
        this.lastBabyState = false;
        if (!level.isClientSide) {
            this.entityData.set(BEDROCK_SKIN_VARIANT, this.random.nextInt(2));
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BABY_FORM, false);
        this.entityData.define(BEDROCK_SKIN_VARIANT, 0);
    }

    public int getBedrockSkinVariant() {
        return this.entityData.get(BEDROCK_SKIN_VARIANT);
    }

    @Override
    public boolean isBaby() {
        return this.entityData.get(BABY_FORM);
    }

    private void setBabyForm(boolean baby) {
        this.entityData.set(BABY_FORM, baby);
        this.lastBabyState = baby;
        this.refreshDimensions();
    }

    private void tickBabyGrowth() {
        if (!this.isBaby() || this.babyAgeTicks <= 0) {
            return;
        }
        this.babyAgeTicks--;
        if (this.babyAgeTicks == 0) {
            this.setBabyForm(false);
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
        if (reason == MobSpawnType.NATURAL) {
            boolean baby = this.random.nextInt(100) < 5;
            this.setBabyForm(baby);
            this.babyAgeTicks = baby ? BABY_GROWTH_TICKS : 0;
        }
        this.lastBabyState = this.isBaby();
        return result;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.8F, 0.5F)
                : EntityDimensions.scalable(2.0F, 1.8F);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0D, true));
        this.goalSelector.addGoal(2, new TemptGoal(
                this,
                1.4D,
                Ingredient.of(this.getTemptItems()),
                false
        ));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this,
                LivingEntity.class,
                12,
                true,
                false,
                this::canHunt
        ));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.2D)
                .add(Attributes.ATTACK_DAMAGE, 10.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.WATER_BUCKET) && !this.isBaby()) {
            return InteractionResult.PASS;
        }
        if (!this.isBaby() && stack.is(Items.BONE) && this.tickCount >= this.breedingCooldownUntil) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                this.loveTicks = 600;
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        if (!this.isTamed() && this.isBaby() && this.isTamingFood(stack)) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (this.random.nextFloat() < TAME_CHANCE) {
                    this.tame(player);
                } else {
                    this.level().broadcastEntityEvent(this, (byte) 6);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        int healing = this.getHealAmount(stack);
        if (this.isTamed() && this.isOwnedBy(player) && healing > 0) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                this.heal(healing);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (!hit || this.level().isClientSide || this.isTamed() || !this.isInWater()
                || !this.getPassengers().isEmpty() || target.getVehicle() != null) {
            return hit;
        }

        if (target.startRiding(this, true)) {
            this.grabTicks = GRAB_DURATION;
            this.grabDamageTicks = GRAB_DAMAGE_INTERVAL;
            this.grabCooldownUntil = this.tickCount + GRAB_COOLDOWN_TICKS;
        }
        return hit;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.updateGrab();
        this.tickBabyGrowth();
        this.updateBabyDimensions();
        this.tickBreeding();

        if (this.isTamed()) {
            this.followOwner();
            return;
        }

        this.searchThrownFood();
    }

    private void updateGrab() {
        if (this.grabTicks <= 0) {
            return;
        }

        this.grabTicks--;
        this.grabDamageTicks--;
        if (this.grabDamageTicks <= 0) {
            this.grabDamageTicks = GRAB_DAMAGE_INTERVAL;
            for (Entity passenger : List.copyOf(this.getPassengers())) {
                if (passenger instanceof LivingEntity living) {
                    living.hurt(this.damageSources().mobAttack(this), 3.0F);
                }
            }
        }

        if (this.grabTicks <= 0) {
            this.ejectPassengers();
        }
    }

    private void searchThrownFood() {
        if (!this.isBaby() || this.isTamed() || !this.isInWater()) {
            return;
        }
        if (this.tickCount < this.tameSearchTick) {
            return;
        }
        this.tameSearchTick = this.tickCount + 10;

        Player owner = this.level().getEntitiesOfClass(
                Player.class,
                this.getBoundingBox().inflate(TAME_ITEM_RADIUS),
                player -> player.isAlive()
                        && !player.isSpectator()
                        && this.distanceToSqr(player) >= TAME_MIN_DISTANCE * TAME_MIN_DISTANCE
                        && this.distanceToSqr(player) <= TAME_ITEM_RADIUS * TAME_ITEM_RADIUS
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (owner == null) {
            return;
        }

        ItemEntity food = this.level().getEntitiesOfClass(
                ItemEntity.class,
                this.getBoundingBox().inflate(FOOD_SEARCH_RADIUS),
                item -> this.isTamingFood(item.getItem())
                        && item.distanceToSqr(this) <= FOOD_SEARCH_RADIUS * FOOD_SEARCH_RADIUS
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (food == null) {
            return;
        }

        if (food.distanceToSqr(this) > 2.25D) {
            Vec3 direction = food.position().subtract(this.position()).normalize();
            this.setDeltaMovement(this.getDeltaMovement().scale(0.65D).add(direction.scale(0.077D)));
            return;
        }

        ItemStack stack = food.getItem();
        if (stack.getCount() > 1) {
            stack.shrink(1);
            food.setItem(stack);
        } else {
            food.discard();
        }
        if (this.random.nextFloat() < TAME_CHANCE) {
            this.tame(owner);
        }
    }

    private Item[] getTemptItems() {
        return new Item[]{
                Items.PUFFERFISH,
                ModItems.CONTENT_ITEMS.get("raw_fish_skewers_with_cod").get(),
                ModItems.CONTENT_ITEMS.get("cooked_fish_skewers_with_cod").get(),
                ModItems.CONTENT_ITEMS.get("raw_fish_skewers_with_tropical_fish").get(),
                ModItems.CONTENT_ITEMS.get("cooked_fish_skewers_with_tropical_fish").get(),
                Items.COD,
                Items.SALMON,
                Items.TROPICAL_FISH,
                Items.BONE
        };
    }

    private boolean isTamingFood(ItemStack stack) {
        return this.isFishFood(stack) || stack.is(Items.BONE);
    }

    private boolean isFishFood(ItemStack stack) {
        return stack.is(Items.COD)
                || stack.is(Items.SALMON)
                || stack.is(Items.TROPICAL_FISH)
                || stack.is(Items.PUFFERFISH)
                || stack.is(ModItems.CONTENT_ITEMS.get("raw_fish_skewers_with_cod").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("cooked_fish_skewers_with_cod").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("raw_fish_skewers_with_tropical_fish").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("cooked_fish_skewers_with_tropical_fish").get());
    }

    private int getHealAmount(ItemStack stack) {
        if (stack.is(Items.COD)) {
            return 6;
        }
        if (stack.is(Items.PUFFERFISH)
                || stack.is(Items.SALMON)
                || stack.is(Items.TROPICAL_FISH)
                || stack.is(ModItems.CONTENT_ITEMS.get("raw_fish_skewers_with_cod").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("cooked_fish_skewers_with_cod").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("raw_fish_skewers_with_tropical_fish").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("cooked_fish_skewers_with_tropical_fish").get())) {
            return 4;
        }
        return 0;
    }

    private boolean canHunt(LivingEntity target) {
        if (this.isTamed() || this.tickCount < this.grabCooldownUntil
                || !target.isAlive() || target == this) {
            return false;
        }
        if (target instanceof Player) {
            return true;
        }
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString();
        return TARGET_ENTITY_IDS.contains(id);
    }

    private void updateBabyDimensions() {
        boolean baby = this.isBaby();
        if (this.lastBabyState != baby) {
            this.lastBabyState = baby;
            this.refreshDimensions();
        }
    }

    private void tickBreeding() {
        if (this.loveTicks > 0) {
            this.loveTicks--;
        }
        if (this.isBaby() || this.loveTicks <= 0
                || this.tickCount < this.breedingCooldownUntil) {
            return;
        }

        DunkleosteusEntity partner = this.level().getEntitiesOfClass(
                DunkleosteusEntity.class,
                this.getBoundingBox().inflate(8.0D),
                other -> other != this
                        && !other.isBaby()
                        && other.loveTicks > 0
                        && other.tickCount >= other.breedingCooldownUntil
        ).stream().filter(other -> this.getId() < other.getId())
                .min(java.util.Comparator.comparingDouble(this::distanceToSqr))
                .orElse(null);
        if (partner == null) {
            return;
        }

        DunkleosteusEntity child = (DunkleosteusEntity) this.getType().create(this.level());
        if (child == null) {
            return;
        }
        child.setBabyForm(true);
        child.babyAgeTicks = BABY_GROWTH_TICKS;
        child.moveTo(
                (this.getX() + partner.getX()) * 0.5D,
                (this.getY() + partner.getY()) * 0.5D,
                (this.getZ() + partner.getZ()) * 0.5D,
                this.random.nextFloat() * 360.0F,
                0.0F
        );
        this.level().addFreshEntity(child);
        this.loveTicks = 0;
        partner.loveTicks = 0;
        this.breedingCooldownUntil = this.tickCount + 6000;
        partner.breedingCooldownUntil = partner.tickCount + 6000;
        this.playSound(SoundEvents.GENERIC_EAT, 0.8F, 1.2F);
    }

    private void tame(Player owner) {
        this.getPersistentData().putUUID("Owner", owner.getUUID());
        this.setTarget(null);
        this.setPersistenceRequired();
        this.navigation.stop();
    }

    private boolean isTamed() {
        return this.getPersistentData().hasUUID("Owner");
    }

    private boolean isOwnedBy(Player player) {
        return this.isTamed() && this.getPersistentData().getUUID("Owner").equals(player.getUUID());
    }

    private void followOwner() {
        UUID ownerId = this.getPersistentData().getUUID("Owner");
        Player owner = this.level().getPlayerByUUID(ownerId);
        if (owner == null || owner.isSpectator()) {
            this.navigation.stop();
            return;
        }

        double distance = this.distanceToSqr(owner);
        if (distance > 100.0D) {
            this.getNavigation().moveTo(owner, 1.0D);
        } else if (distance < 6.25D) {
            this.getNavigation().stop();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.getPersistentData().hasUUID("Owner")) {
            tag.putUUID("Owner", this.getPersistentData().getUUID("Owner"));
        }
        tag.putBoolean("BabyForm", this.isBaby());
        tag.putInt("BedrockSkinVariant", this.getBedrockSkinVariant());
        tag.putInt("BabyAgeRemaining", this.babyAgeTicks);
        tag.putInt("GrabCooldownRemaining", Math.max(0, this.grabCooldownUntil - this.tickCount));
        tag.putInt("LoveTicks", this.loveTicks);
        tag.putInt("BreedingCooldownRemaining", Math.max(0, this.breedingCooldownUntil - this.tickCount));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) {
            this.getPersistentData().putUUID("Owner", tag.getUUID("Owner"));
        }
        this.setBabyForm(tag.getBoolean("BabyForm"));
        this.entityData.set(BEDROCK_SKIN_VARIANT, Math.floorMod(tag.getInt("BedrockSkinVariant"), 2));
        this.babyAgeTicks = this.isBaby()
                ? Math.max(0, tag.getInt("BabyAgeRemaining"))
                : 0;
        this.grabCooldownUntil = this.tickCount + Math.max(0, tag.getInt("GrabCooldownRemaining"));
        this.loveTicks = Math.max(0, tag.getInt("LoveTicks"));
        this.breedingCooldownUntil = this.tickCount + Math.max(0, tag.getInt("BreedingCooldownRemaining"));
        this.updateBabyDimensions();
    }
}
