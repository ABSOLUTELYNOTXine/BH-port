package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModEntityTypes;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.entity.ai.goal.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

public final class LambeosaurusEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(LambeosaurusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(LambeosaurusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> RIDER_HIT =
            SynchedEntityData.defineId(LambeosaurusEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int ACTION_NONE = 0;
    private static final int ACTION_SLEEPING = 1;
    private static final int ACTION_EATING = 2;
    private static final int ACTION_SHAKING = 3;
    private static final int ACTION_ROARING = 4;

    private static final int BABY_GROWTH_TICKS = 1_200;
    private static final int EATING_TICKS = 40;
    private static final int SHAKING_TICKS = 45;
    private static final int ROAR_TICKS = 70;
    private static final int ROAR_COOLDOWN_TICKS = 100;
    private static final int NAP_CHECK_INTERVAL = 100;

    private static final Set<String> SOURCE_PLANTS = Set.of(
            "short_grass",
            "tall_grass",
            "fern",
            "large_fern"
    );

    private int actionTicks;
    private int napCooldownTicks;
    private int roarCooldownTicks;
    private int nextGrazeTick;
    private int pickupCooldownTicks;
    private int riderHitTicks;
    private int nextNapCheckTick;
    private boolean noAiBeforeAction;
    private boolean hadTarget;
    private Boolean lastBabyState;

    public LambeosaurusEntity(EntityType<? extends LambeosaurusEntity> type, Level level) {
        super(type, level);
        this.setCanPickUpLoot(true);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, 0);
        this.entityData.define(ACTION, ACTION_NONE);
        this.entityData.define(RIDER_HIT, false);
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    private void setVariant(int variant) {
        this.entityData.set(VARIANT, Math.max(0, Math.min(2, variant)));
    }

    public void initializeHatchVariant() {
        float temperature = this.level().getBiome(this.blockPosition()).value().getBaseTemperature();
        this.setVariant(temperature >= 1.0F ? 1 : temperature <= 0.2F ? 2 : 0);
        this.lastBabyState = this.isBaby();
        this.refreshDimensions();
    }

    public boolean isSleeping() {
        return this.entityData.get(ACTION) == ACTION_SLEEPING;
    }

    public boolean isEating() {
        return this.entityData.get(ACTION) == ACTION_EATING;
    }

    public boolean isShaking() {
        return this.entityData.get(ACTION) == ACTION_SHAKING;
    }

    public boolean isRoaring() {
        return this.entityData.get(ACTION) == ACTION_ROARING;
    }

    public boolean isRiderHit() {
        return this.entityData.get(RIDER_HIT);
    }

    private void setRiderHit(boolean riderHit) {
        this.entityData.set(RIDER_HIT, riderHit);
    }

    private boolean isBusy() {
        return this.entityData.get(ACTION) != ACTION_NONE;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.removeAllGoals(goal -> goal instanceof PanicGoal || goal instanceof net.minecraft.world.entity.ai.goal.EatBlockGoal);
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 3.5D, true));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
    }

    @Override
    protected Item[] getTemptItems() {
        return new Item[]{Items.POTATO, Items.WHEAT, Items.APPLE, ModItems.CONTENT_ITEMS.get("apple_on_a_stick").get()};
    }

    @Override
    protected Item[] getBreedingItems() {
        return new Item[]{Items.CARROT, Items.WHEAT, Items.APPLE};
    }

    @Override
    protected Item[] getTamingItems() {
        return new Item[]{Items.APPLE, Items.GOLDEN_APPLE, Items.BEETROOT};
    }

    @Override
    @Override
    protected Item[] getTemptItems() {
        return new Item[]{
                Items.POTATO,
                Items.WHEAT,
                Items.APPLE,
                ModItems.CONTENT_ITEMS.get("apple_on_a_stick").get()
        };
    }

    @Override
    public boolean wantsToPickUp(ItemStack stack) {
        return this.pickupCooldownTicks <= 0
                && (stack.is(Items.APPLE) || stack.is(Items.WHEAT) || stack.is(Items.CARROT));
    }

    @Override
    protected void pickUpItem(ItemEntity itemEntity) {
        super.pickUpItem(itemEntity);
        ItemStack held = this.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!held.isEmpty() && this.wantsToPickUp(held) && !this.isBusy()) {
            this.beginAction(ACTION_EATING, EATING_TICKS);
        }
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
        if (this.isSleeping()) {
            this.finishAction();
        }
        boolean damaged = super.hurt(source, amount);
        if (damaged) {
            this.pickupCooldownTicks = 20;
        }
        return damaged;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (this.isTame() && !this.isBaby() && !this.isVehicle()
                && this.isSaddled() && stack.is(Items.SHEARS) && !player.isCrouching()) {
            if (!this.level().isClientSide) {
                stack.hurtAndBreak(1, player, entity -> entity.broadcastBreakEvent(hand));
                this.removeSaddle();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (!this.isBusy() && stack.is(Items.PITCHER_PLANT) && !player.isCrouching()) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                this.beginAction(ACTION_SHAKING, SHAKING_TICKS);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (player.getTags().contains("boh_riding_dino")) {
            if (!this.level().isClientSide) {
                this.startRoar();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isTame() && !this.isBusy()) {
            float heal = this.getHealingAmount(stack);
            if (heal > 0.0F && this.getHealth() < this.getMaxHealth()) {
                if (!this.level().isClientSide) {
                    this.heal(heal);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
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
        if (this.pickupCooldownTicks > 0) {
            this.pickupCooldownTicks--;
        }
        if (this.riderHitTicks > 0) {
            this.riderHitTicks--;
            if (this.riderHitTicks == 0) {
                this.setRiderHit(false);
            }
        }

        if (this.roarCooldownTicks > 0) {
            this.roarCooldownTicks--;
        }
        if (this.napCooldownTicks > 0) {
            this.napCooldownTicks--;
        }

        if (this.isBusy()) {
            if (this.isSleeping()) {
                if (!this.isNapStillValid()) {
                    this.finishAction();
                }
            } else {
                this.actionTicks--;
                if (this.actionTicks <= 0) {
                    this.finishTimedAction();
                }
            }

            if (this.isBusy()) {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                return;
            }
        }

        if (this.getTarget() != null && !this.hadTarget) {
            this.startRoar();
            this.hadTarget = true;
        } else if (this.getTarget() == null) {
            this.hadTarget = false;
        }

        if (this.tryNap()) {
            return;
        }

        this.tryGraze();
        if (!this.isBusy()) {
            this.eatHeldFood();
        }
    }

    private void updateAgeState() {
        boolean baby = this.isBaby();
        if (this.lastBabyState == null || this.lastBabyState != baby) {
            this.refreshDimensions();
            this.lastBabyState = baby;
        }
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) {
            double desired = this.isVehicle() ? 0.20D : 0.15D;
            if (Math.abs(movement.getBaseValue() - desired) > 0.0001D) {
                movement.setBaseValue(desired);
            }
        }
    }

    private boolean tryNap() {
        if (this.tickCount < this.nextNapCheckTick || this.napCooldownTicks > 0) {
            return false;
        }
        this.nextNapCheckTick = this.tickCount + NAP_CHECK_INTERVAL;
        if (!this.isNight() || this.isInWater() || !this.onGround()
                || this.getTarget() != null || this.level().isThundering()
                || this.hasNearbyLivingEntity()) {
            return false;
        }
        this.beginAction(ACTION_SLEEPING, 0);
        this.napCooldownTicks = NAP_CHECK_INTERVAL;
        return true;
    }

    private boolean isNapStillValid() {
        return this.isNight() && !this.isInWater() && this.onGround()
                && this.getTarget() == null && !this.level().isThundering()
                && !this.hasNearbyLivingEntity();
    }

    private boolean isNight() {
        long time = Math.floorMod(this.level().getDayTime(), 24_000L);
        return time >= 13_000L && time < 23_000L;
    }

    private boolean hasNearbyLivingEntity() {
        AABB area = new AABB(this.blockPosition()).inflate(3.0D, 4.0D, 3.0D);
        return !this.level().getEntitiesOfClass(
                LivingEntity.class,
                area,
                entity -> entity != this && entity.isAlive()
        ).isEmpty();
    }

    private void tryGraze() {
        if (this.tickCount < this.nextGrazeTick) {
            return;
        }
        this.nextGrazeTick = this.tickCount + 2;
        if (!this.onGround() || this.isBaby() && this.random.nextFloat() > 0.02F
                || !this.isBaby() && this.random.nextFloat() > 0.001F
                || !this.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return;
        }

        BlockPos below = this.blockPosition().below();
        BlockState ground = this.level().getBlockState(below);
        if (ground.is(Blocks.GRASS_BLOCK)) {
            this.level().setBlock(below, Blocks.DIRT.defaultBlockState(), 3);
            this.beginAction(ACTION_EATING, EATING_TICKS);
            return;
        }

        Vec3 forward = this.getLookAngle().scale(0.85D);
        BlockPos plantPos = BlockPos.containing(
                this.getX() + forward.x,
                this.getY(),
                this.getZ() + forward.z
        );
        BlockState plant = this.level().getBlockState(plantPos);
        String name = BuiltInRegistries.BLOCK.getKey(plant.getBlock()).getPath();
        if (SOURCE_PLANTS.contains(name)) {
            this.level().destroyBlock(plantPos, false, this);
            this.beginAction(ACTION_EATING, EATING_TICKS);
        }
    }

    private void eatHeldFood() {
        if (this.isBusy()) {
            return;
        }
        ItemStack held = this.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!held.isEmpty() && this.wantsToPickUp(held) && this.tickCount % 20 == 0) {
            held.shrink(1);
            this.beginAction(ACTION_EATING, EATING_TICKS);
        }
    }

    private void beginAction(int action, int duration) {
        if (this.isBusy()) {
            return;
        }
        this.noAiBeforeAction = this.isNoAi();
        this.entityData.set(ACTION, action);
        this.actionTicks = duration;
        this.setNoAi(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void finishTimedAction() {
        int action = this.entityData.get(ACTION);
        if (action == ACTION_SHAKING) {
            Item scale = ModItems.CONTENT_ITEMS.get("lambeosaurus_scale").get();
            this.spawnAtLocation(new ItemStack(scale));
        }
        this.finishAction();
    }

    private void finishAction() {
        this.entityData.set(ACTION, ACTION_NONE);
        this.actionTicks = 0;
        this.setNoAi(this.noAiBeforeAction);
    }

    private void startRoar() {
        if (this.isBusy() || this.roarCooldownTicks > 0) {
            return;
        }
        this.beginAction(ACTION_ROARING, ROAR_TICKS);
        this.roarCooldownTicks = ROAR_COOLDOWN_TICKS;
    }

    private float getHealingAmount(ItemStack stack) {
        if (stack.is(Items.APPLE)) {
            return 2.0F;
        }
        if (stack.is(Items.GOLDEN_APPLE)) {
            return 5.0F;
        }
        if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            return 7.0F;
        }
        return 0.0F;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !target.isAlive()) {
            this.startRoar();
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
        if (reason == MobSpawnType.NATURAL && this.random.nextInt(100) < 5) {
            this.setAge(-BABY_GROWTH_TICKS);
            this.refreshDimensions();
            this.lastBabyState = true;
        }

        float temperature = level.getBiome(this.blockPosition()).value().getBaseTemperature();
        this.setVariant(temperature >= 1.0F ? 1 : temperature <= 0.2F ? 2 : 0);
        return result;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.5F, 0.8F)
                : EntityDimensions.scalable(2.2F, 3.1F);
    }

    @Override
    public double getPassengersRidingOffset() {
        return 3.1D;
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return 0.20F;
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        LambeosaurusEntity child = ModEntityTypes.LAMBEOSAURUS.get().create(level);
        if (child != null) {
            child.setVariant(this.getVariant());
        }
        return child;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("LambeosaurusVariant", this.getVariant());
        tag.putInt("LambeosaurusAction", this.entityData.get(ACTION));
        tag.putInt("LambeosaurusActionTicks", this.actionTicks);
        tag.putInt("LambeosaurusNapCooldown", this.napCooldownTicks);
        tag.putInt("LambeosaurusGrazeDelay", Math.max(0, this.nextGrazeTick - this.tickCount));
        tag.putInt("LambeosaurusPickupCooldown", this.pickupCooldownTicks);
        tag.putInt("LambeosaurusRiderHitTicks", this.riderHitTicks);
        tag.putInt("LambeosaurusRoarCooldown", this.roarCooldownTicks);
        tag.putBoolean("LambeosaurusNoAiBeforeAction", this.noAiBeforeAction);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("LambeosaurusVariant", 3)) {
            this.setVariant(tag.getInt("LambeosaurusVariant"));
        }
        this.entityData.set(ACTION, Math.max(ACTION_NONE, Math.min(ACTION_ROARING, tag.getInt("LambeosaurusAction"))));
        this.actionTicks = Math.max(0, tag.getInt("LambeosaurusActionTicks"));
        this.napCooldownTicks = Math.max(0, tag.getInt("LambeosaurusNapCooldown"));
        this.nextGrazeTick = this.tickCount + Math.max(0, tag.getInt("LambeosaurusGrazeDelay"));
        this.pickupCooldownTicks = Math.max(0, tag.getInt("LambeosaurusPickupCooldown"));
        this.riderHitTicks = Math.max(0, tag.getInt("LambeosaurusRiderHitTicks"));
        this.setRiderHit(this.riderHitTicks > 0);
        this.roarCooldownTicks = Math.max(0, tag.getInt("LambeosaurusRoarCooldown"));
        this.noAiBeforeAction = tag.getBoolean("LambeosaurusNoAiBeforeAction");
        this.lastBabyState = this.isBaby();
        this.refreshDimensions();
        if (this.isBusy()) {
            this.setNoAi(true);
        }
        this.setCanPickUpLoot(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.15D)
                .add(Attributes.ATTACK_DAMAGE, 18.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }
}
