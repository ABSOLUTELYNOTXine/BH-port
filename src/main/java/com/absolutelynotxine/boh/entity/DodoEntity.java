package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.entity.control.SmoothMoveControl;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Set;

public final class DodoEntity extends TamableAnimal {
    private static final Ingredient BREEDING_FOOD = Ingredient.of(Items.MELON_SLICE);
    private static final Set<String> CARNIVORE_SPECIES = Set.of(
            "maip", "majungasaurus", "postosuchus", "hutaraptor", "stenonichus", "thylacine"
    );
    private static final float ADULT_TAME_CHANCE = 0.15F;
    private static final float BABY_TAME_CHANCE = 0.30F;
    private static final int PASSIVE_FOOD_INTERVAL = 20;
    private static final int DIG_INTERVAL = 1200;
    private static final int DIG_LOOT_TICK = 35;
    private static final int DIG_EAT_TICK = 50;
    private static final int DIG_END_TICK = 90;
    private static final int DIG_MAX_TICKS = 200;
    private static final EntityDataAccessor<Boolean> SLEEPING =
            SynchedEntityData.defineId(DodoEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> BEDROCK_SKIN_VARIANT =
            SynchedEntityData.defineId(DodoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BEDROCK_ACTION =
            SynchedEntityData.defineId(DodoEntity.class, EntityDataSerializers.INT);

    private static final int ACTION_NONE = 0;
    private static final int ACTION_LOOK = 1;
    private static final int ACTION_DIG = 2;
    private static final int NAP_CHECK_INTERVAL = 100;
    private int nextNapCheck;
    private int sleepUntilTick;
    private int nextPassiveFoodTick;
    private int nextDigTick = DIG_INTERVAL;
    private int nextCropSearchTick;
    private int digStartTick = -1;
    private int cropStayTicks;
    private int nextLookTick;
    private int lookUntilTick = -1;
    private BlockPos cropTarget;
    private ItemStack diggingItem = ItemStack.EMPTY;
    private boolean flowerDig;
    private boolean digConsumed;
    private int eggLayTicks = -1;
    private Boolean lastBabyMovementState;

    public DodoEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        this.moveControl = new SmoothMoveControl(this, 7.0F);
        this.nextLookTick = this.tickCount + 300 + this.random.nextInt(301);
        if (!level.isClientSide) {
            this.entityData.set(BEDROCK_SKIN_VARIANT, this.random.nextInt(3));
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SLEEPING, false);
        this.entityData.define(BEDROCK_SKIN_VARIANT, 0);
        this.entityData.define(BEDROCK_ACTION, ACTION_NONE);
    }

    public boolean isSleeping() {
        return this.entityData.get(SLEEPING);
    }

    public int getBedrockSkinVariant() {
        return this.entityData.get(BEDROCK_SKIN_VARIANT);
    }

    public String getAction() {
        return switch (this.entityData.get(BEDROCK_ACTION)) {
            case ACTION_LOOK -> "mirar";
            case ACTION_DIG -> "escarbar";
            default -> "none";
        };
    }

    private void setBedrockAction(int action) {
        this.entityData.set(BEDROCK_ACTION, action);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.3F, 0.35F)
                : EntityDimensions.scalable(0.65F, 0.6F);
    }

    private void updateMovementMode() {
        boolean baby = this.isBaby();
        if (this.lastBabyMovementState != null && this.lastBabyMovementState == baby) {
            return;
        }
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement == null) {
            return;
        }
        this.lastBabyMovementState = baby;
        movement.setBaseValue(baby ? 0.12D : 0.2D);
    }

    private void setSleeping(boolean sleeping) {
        this.entityData.set(SLEEPING, sleeping);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(
                this, Wolf.class, 6.0F, 1.6D, 1.6D
        ));
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(
                this, Player.class, 2.0F, 1.4D, 1.4D, this::shouldAvoidPlayer
        ));
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(
                this, LivingEntity.class, 12.0F, 1.6D, 1.6D, this::isCarnivore
        ));
        this.goalSelector.addGoal(3, new PanicGoal(this, 2.0D));
        this.goalSelector.addGoal(3, new BreedGoal(this, 1.0D));
        this.goalSelector.addGoal(4, new TemptGoal(this, 1.1D, BREEDING_FOOD, false));
        this.goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.1D, 10.0F, 2.0F, false));
        this.goalSelector.addGoal(6, new FollowParentGoal(this, 1.1D));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.9D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    private boolean shouldAvoidPlayer(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();
        return !this.isTamingFood(mainHand) && !this.isTamingFood(offHand);
    }

    private boolean isTamingFood(ItemStack stack) {
        return stack.is(Items.MELON_SLICE) || stack.is(Items.GLISTERING_MELON_SLICE);
    }

    private boolean isCarnivore(LivingEntity entity) {
        if (entity == this || !entity.isAlive() || entity instanceof Player) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return id != null && CARNIVORE_SPECIES.contains(id.getPath());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.2D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.updateMovementMode();
        this.tickLookAction();

        if (this.eggLayTicks > 0) {
            this.getNavigation().stop();
            this.eggLayTicks--;
        } else if (this.eggLayTicks == 0) {
            FertileDodoEggEntity egg = new FertileDodoEggEntity(
                    ModEntityTypes.FERTILE_DODO_EGG.get(),
                    this.level()
            );
            egg.moveTo(this.getX(), this.getY() + 0.1D, this.getZ(), this.getYRot(), 0.0F);
            this.level().addFreshEntity(egg);
            this.playSound(SoundEvents.CHICKEN_EGG, 0.8F, 1.0F);
            this.eggLayTicks = -1;
        }

        if (this.isSleeping()) {
            if (this.shouldWakeFromNap()) {
                this.wakeFromNap();
            } else {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                return;
            }
        }

        if (!this.isTame() && this.tickCount >= this.nextPassiveFoodTick) {
            this.nextPassiveFoodTick = this.tickCount + PASSIVE_FOOD_INTERVAL;
            this.tryPassiveTamingFromGroundFood();
        }

        if (this.digStartTick >= 0) {
            this.tickDigging();
            return;
        }

        if (this.isBaby() || this.isOrderedToSit() || this.isInWater() || !this.onGround()) {
            this.cropTarget = null;
            this.cropStayTicks = 0;
            return;
        }

        this.tickCropForaging();
        if (!this.isInWater() && this.onGround() && !this.isOrderedToSit()
                && this.tickCount >= this.nextDigTick && this.isDiggableGround(this.blockPosition().below())) {
            this.startDigging(false);
        }

        this.tryStartNightNap();
    }

    private void tickLookAction() {
        if (this.tickCount >= this.nextLookTick) {
            this.nextLookTick = this.tickCount + 300 + this.random.nextInt(301);
            boolean eligible = !this.isBaby()
                    && this.onGround()
                    && !this.isInWater()
                    && this.getTarget() == null
                    && !this.isSleeping()
                    && !this.isPassenger()
                    && !this.isOrderedToSit()
                    && this.digStartTick < 0;
            if (eligible) {
                this.lookUntilTick = this.tickCount + 58;
                this.setBedrockAction(ACTION_LOOK);
            }
        }
        if (this.lookUntilTick <= this.tickCount) {
            this.lookUntilTick = -1;
            if (this.entityData.get(BEDROCK_ACTION) == ACTION_LOOK) {
                this.setBedrockAction(ACTION_NONE);
            }
        }
    }

    private void tryPassiveTamingFromGroundFood() {
        ItemEntity food = this.level().getEntitiesOfClass(
                ItemEntity.class,
                this.getBoundingBox().inflate(2.5D),
                item -> item.isAlive() && item.getItem().is(Items.GLISTERING_MELON_SLICE)
        ).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (food == null) {
            return;
        }

        Player owner = this.level().getEntitiesOfClass(
                Player.class,
                this.getBoundingBox().inflate(5.0D),
                player -> player.isAlive() && !player.isSpectator()
        ).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (owner == null) {
            return;
        }

        ItemStack foodStack = food.getItem();
        if (foodStack.getCount() <= 1) {
            food.discard();
        } else {
            foodStack.shrink(1);
            food.setItem(foodStack);
        }

        this.playSound(SoundEvents.GENERIC_EAT, 0.8F, 1.0F);
        float chance = this.isBaby() ? BABY_TAME_CHANCE : ADULT_TAME_CHANCE;
        if (this.random.nextFloat() < chance) {
            this.tame(owner);
            this.navigation.stop();
            this.setTarget(null);
            this.setOrderedToSit(true);
            this.level().broadcastEntityEvent(this, (byte) 7);
        }
    }

    private void tickCropForaging() {
        if (this.isTame()) {
            this.cropTarget = null;
            this.cropStayTicks = 0;
            return;
        }

        if (this.cropTarget != null && !this.isCrop(this.cropTarget)) {
            this.cropTarget = null;
            this.cropStayTicks = 0;
        }

        if (this.cropTarget == null && this.tickCount >= this.nextCropSearchTick) {
            this.nextCropSearchTick = this.tickCount + 40;
            this.cropTarget = this.findNearestCrop();
        }

        if (this.cropTarget == null) {
            return;
        }

        double x = this.cropTarget.getX() + 0.5D;
        double y = this.cropTarget.getY();
        double z = this.cropTarget.getZ() + 0.5D;
        if (this.distanceToSqr(x, this.getY(), z) > 2.56D) {
            this.cropStayTicks = 0;
            this.getNavigation().moveTo(x, y, z, 1.5D);
            return;
        }

        this.getNavigation().stop();
        this.cropStayTicks++;
        if (this.cropStayTicks >= 40) {
            if (this.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                    && this.isCrop(this.cropTarget)) {
                this.level().destroyBlock(this.cropTarget, true, this);
            }
            this.cropTarget = null;
            this.cropStayTicks = 0;
            this.nextCropSearchTick = this.tickCount + 40;
        }
    }

    private BlockPos findNearestCrop() {
        BlockPos origin = this.blockPosition();
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (int x = -16; x <= 16; x++) {
            for (int z = -16; z <= 16; z++) {
                for (int y = -1; y <= 3; y++) {
                    BlockPos pos = origin.offset(x, y, z);
                    if (!this.isCrop(pos)) {
                        continue;
                    }
                    double distance = this.distanceToSqr(
                            pos.getX() + 0.5D,
                            pos.getY(),
                            pos.getZ() + 0.5D
                    );
                    if (distance < nearestDistance) {
                        nearestDistance = distance;
                        nearest = pos.immutable();
                    }
                }
            }
        }
        return nearest;
    }

    private boolean isCrop(BlockPos pos) {
        var block = this.level().getBlockState(pos).getBlock();
        return block == Blocks.MELON
                || block == Blocks.WHEAT
                || block == Blocks.CARROTS
                || block == Blocks.POTATOES
                || block == Blocks.BEETROOTS;
    }

    private boolean isDiggableGround(BlockPos pos) {
        var block = this.level().getBlockState(pos).getBlock();
        return block == Blocks.GRASS_BLOCK
                || block == Blocks.DIRT
                || block == Blocks.COARSE_DIRT
                || block == Blocks.ROOTED_DIRT
                || block == Blocks.PODZOL
                || block == Blocks.FARMLAND
                || block == Blocks.MUD;
    }

    private void startDigging(boolean flowerDig) {
        if (!this.onGround() || this.isInWater() || this.isBaby() || this.isOrderedToSit()
                || !this.isDiggableGround(this.blockPosition().below())) {
            return;
        }
        this.flowerDig = flowerDig;
        this.digStartTick = this.tickCount;
        this.setBedrockAction(ACTION_DIG);
        this.digConsumed = false;
        this.diggingItem = ItemStack.EMPTY;
        this.cropTarget = null;
        this.cropStayTicks = 0;
        this.navigation.stop();
        this.nextDigTick = this.tickCount + DIG_INTERVAL;
    }

    private void tickDigging() {
        int elapsed = this.tickCount - this.digStartTick;
        if (elapsed > DIG_MAX_TICKS || this.isInWater() || !this.onGround()) {
            this.finishDigging();
            return;
        }

        if (elapsed >= DIG_LOOT_TICK && this.diggingItem.isEmpty()) {
            if (this.flowerDig) {
                this.diggingItem = new ItemStack(
                        this.random.nextBoolean() ? Items.TORCHFLOWER_SEEDS : Items.PITCHER_POD
                );
            } else {
                this.diggingItem = new ItemStack(switch (this.random.nextInt(3)) {
                    case 0 -> Items.WHEAT;
                    case 1 -> Items.BEETROOT;
                    default -> Items.CARROT;
                });
            }
            this.setItemSlot(EquipmentSlot.MAINHAND, this.diggingItem.copy());
        }

        if (elapsed >= DIG_EAT_TICK && !this.digConsumed && !this.diggingItem.isEmpty()) {
            this.digConsumed = true;
            if (this.flowerDig) {
                this.spawnItemInFront(this.diggingItem.copy());
                this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                this.diggingItem = ItemStack.EMPTY;
                this.playSound(SoundEvents.ITEM_PICKUP, 0.6F, 1.1F);
            } else {
                this.playSound(SoundEvents.GENERIC_EAT, 0.8F, 1.0F);
            }
        }

        if (elapsed >= DIG_END_TICK) {
            this.finishDigging();
        }
    }

    private void finishDigging() {
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.diggingItem = ItemStack.EMPTY;
        this.digStartTick = -1;
        this.setBedrockAction(ACTION_NONE);
        this.flowerDig = false;
        this.digConsumed = false;
        this.nextDigTick = this.tickCount + DIG_INTERVAL;
    }

    private void spawnItemInFront(ItemStack stack) {
        var direction = this.getLookAngle();
        var location = this.position().add(direction.x * 0.8D, 0.5D, direction.z * 0.8D);
        this.level().addFreshEntity(new ItemEntity(
                this.level(),
                location.x,
                location.y,
                location.z,
                stack
        ));
    }

    private void tryStartNightNap() {
        if (this.tickCount < this.nextNapCheck) {
            return;
        }
        this.nextNapCheck = this.tickCount + NAP_CHECK_INTERVAL;

        if (this.isTame()
                || this.getTarget() != null
                || !this.onGround()
                || this.isInWater()
                || this.isPassenger()
                || this.isOrderedToSit()
                || this.digStartTick >= 0
                || !this.isNight()
                || this.hasNearbyThreat()) {
            return;
        }

        if (this.random.nextFloat() < 0.15F) {
            this.sleepUntilTick = this.tickCount + 1200 + this.random.nextInt(1201);
            this.setSleeping(true);
            this.setNoAi(true);
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    private boolean shouldWakeFromNap() {
        return this.isTame()
                || !this.isNight()
                || !this.onGround()
                || this.isInWater()
                || this.getTarget() != null
                || this.tickCount >= this.sleepUntilTick
                || this.hasNearbyThreat();
    }

    private boolean isNight() {
        long time = Math.floorMod(this.level().getDayTime(), 24000L);
        return time >= 13000L && time < 23000L;
    }

    private boolean hasNearbyThreat() {
        Player player = this.level().getNearestPlayer(this, 3.0D);
        if (player != null && player.isAlive() && !player.isSpectator()) {
            return true;
        }
        return !this.level().getEntitiesOfClass(
                Monster.class,
                this.getBoundingBox().inflate(3.0D),
                Monster::isAlive
        ).isEmpty();
    }

    private void wakeFromNap() {
        if (!this.isSleeping()) {
            return;
        }
        this.setSleeping(false);
        if (this.entityData.get(BEDROCK_ACTION) == ACTION_LOOK) {
            this.setBedrockAction(ACTION_NONE);
        }
        this.setNoAi(false);
        this.sleepUntilTick = 0;
        this.nextNapCheck = this.tickCount + NAP_CHECK_INTERVAL;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        this.wakeFromNap();
        return super.hurt(source, amount);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Sleeping", this.isSleeping());
        tag.putInt("BedrockSkinVariant", this.getBedrockSkinVariant());
        tag.putInt("SleepUntilTick", this.sleepUntilTick);
        tag.putInt("EggLayTicks", this.eggLayTicks);
        tag.putInt("NextNapCheck", this.nextNapCheck);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setSleeping(tag.getBoolean("Sleeping"));
        this.entityData.set(BEDROCK_SKIN_VARIANT, Math.floorMod(tag.getInt("BedrockSkinVariant"), 3));
        this.sleepUntilTick = tag.getInt("SleepUntilTick");
        this.eggLayTicks = tag.contains("EggLayTicks") ? tag.getInt("EggLayTicks") : -1;
        this.nextNapCheck = tag.getInt("NextNapCheck");
        this.setNoAi(this.isSleeping());
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.level().isClientSide) {
            this.wakeFromNap();
        }

        if (this.isTame()
                && this.isOwnedBy(player)
                && !this.isBaby()
                && stack.is(Items.GLISTERING_MELON_SLICE)) {
            if (!this.level().isClientSide) {
                if (!this.isDiggableGround(this.blockPosition().below())) {
                    return InteractionResult.CONSUME;
                }
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                this.startDigging(true);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (!this.isTame() && stack.is(Items.GLISTERING_MELON_SLICE)) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }

                float chance = this.isBaby() ? BABY_TAME_CHANCE : ADULT_TAME_CHANCE;
                if (this.random.nextFloat() < chance) {
                    this.tame(player);
                    this.navigation.stop();
                    this.setTarget(null);
                    this.setOrderedToSit(true);
                    this.level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    this.level().broadcastEntityEvent(this, (byte) 6);
                }
            }

            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isOwnedBy(player) && player.getItemInHand(hand).isEmpty()) {
            if (!this.level().isClientSide) {
                this.setOrderedToSit(!this.isOrderedToSit());
                this.navigation.stop();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return BREEDING_FOOD.test(stack);
    }

    @Override
    public void spawnChildFromBreeding(ServerLevel level, Animal partner) {
        if (!(partner instanceof DodoEntity) || this.eggLayTicks >= 0) {
            return;
        }
        this.eggLayTicks = 40;
        this.navigation.stop();
        if (level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
            ExperienceOrb.award(level, this.position(), this.random.nextInt(1, 8));
        }
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }
}

