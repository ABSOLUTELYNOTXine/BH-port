package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

@Mod.EventBusSubscriber(modid = "boh", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PostosuchusEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(PostosuchusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(PostosuchusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> WATER_RUNNING =
            SynchedEntityData.defineId(PostosuchusEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int ACTION_NONE = 0;
    private static final int ACTION_SLEEPING = 1;
    private static final int ACTION_ROARING = 2;
    private static final int ACTION_SHAKING = 3;

    private static final int BABY_GROWTH_TICKS = 1_200;
    private static final int ROAR_TICKS = 55;
    private static final int ROAR_COOLDOWN_TICKS = 600;
    private static final int SHAKE_TICKS = 30;
        private static final int BLEED_TICKS = 100;
    private static final int BLEED_INTERVAL = 20;

    private static final Set<String> BLOODLESS = Set.of(
            "skeleton", "wither_skeleton", "stray", "bogged", "skeleton_horse",
            "iron_golem", "snow_golem", "vex", "allay", "breeze", "guardian",
            "elder_guardian", "copper_golem", "creaking"
    );

    private static final int SIESTA_CHECK_INTERVAL = 10;

    private static final Set<String> LARGE_ADULT_PREY_EXCLUSIONS = Set.of(
            "boh:archelon",
            "boh:dunkleosteus",
            "boh:pleciosaurus",
            "boh:gallimimus",
            "boh:gran_alca",
            "boh:huehuecanauhtlus",
            "boh:lambeosaurus",
            "boh:maip",
            "boh:majungasaurus",
            "boh:hutaraptor",
            "minecraft:iron_golem",
            "minecraft:ravager",
            "minecraft:warden",
            "minecraft:wither",
            "minecraft:ender_dragon",
            "minecraft:ghast",
            "minecraft:elder_guardian",
            "minecraft:enderman",
            "minecraft:sniffer",
            "minecraft:camel",
            "minecraft:hoglin",
            "minecraft:zoglin",
            "minecraft:horse",
            "minecraft:donkey",
            "minecraft:mule",
            "minecraft:llama",
            "minecraft:trader_llama",
            "minecraft:polar_bear",
            "minecraft:panda"
    );

    private int actionTicks;
    private int roarCooldownTicks;
    private int nextSiestaCheckTick;
    private long lastHurtGameTime = -1_000L;
    private boolean hadTarget;
    private boolean wasWet;
    private boolean noAiBeforeAction;
    private boolean noGravityBeforeWaterRun;
    private boolean waterRunChangedGravity;
    private Boolean lastBabyState;

    public PostosuchusEntity(EntityType<? extends PostosuchusEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, 0);
        this.entityData.define(ACTION, ACTION_NONE);
        this.entityData.define(WATER_RUNNING, false);
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    private void setVariant(int variant) {
        this.entityData.set(VARIANT, Math.floorMod(variant, 3));
    }

    public boolean isSleeping() {
        return this.entityData.get(ACTION) == ACTION_SLEEPING;
    }

    public boolean isRoaring() {
        return this.entityData.get(ACTION) == ACTION_ROARING;
    }

    public boolean isShaking() {
        return this.entityData.get(ACTION) == ACTION_SHAKING;
    }

    public boolean isRunningOnWater() {
        return this.entityData.get(WATER_RUNNING);
    }

    private boolean isBusy() {
        return this.entityData.get(ACTION) != ACTION_NONE;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.removeAllGoals(goal -> goal instanceof MeleeAttackGoal
                || goal instanceof PanicGoal);
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.6D) {
            @Override
            public boolean canUse() {
                return PostosuchusEntity.this.isBaby() && super.canUse();
            }
        });
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.9D, true) {
            @Override
            public boolean canUse() {
                return !PostosuchusEntity.this.isBaby()
                        && !PostosuchusEntity.this.isBusy()
                        && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !PostosuchusEntity.this.isBaby()
                        && !PostosuchusEntity.this.isBusy()
                        && super.canContinueToUse();
            }
        });
        this.targetSelector.getAvailableGoals().stream()
                .map(WrappedGoal::getGoal)
                .filter(goal -> goal instanceof NearestAttackableTargetGoal<?>)
                .forEach(this.targetSelector::removeGoal);
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this,
                LivingEntity.class,
                10,
                true,
                false,
                this::isValidPrey
        ));
    }

    private boolean isValidPrey(LivingEntity target) {
        if (!target.isAlive() || target == this || target instanceof ArmorStand
                || target.getType() == this.getType()) {
            return false;
        }

        if (target instanceof Player player
                && (player.isCreative() || player.isSpectator())) {
            return false;
        }

        String targetId = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString();
        if (LARGE_ADULT_PREY_EXCLUSIONS.contains(targetId)) {
            return target instanceof AgeableMob ageable && ageable.isBaby();
        }

        return target instanceof Player
                || target instanceof Mob
                || target.getTags().contains("presa_postosuchus");
    }

    @Override
    protected Item[] getBreedingItems() {
        return new Item[]{
                Items.BEEF,
                Items.PORKCHOP,
                Items.MUTTON,
                Items.CHICKEN,
                Items.RABBIT
        };
    }

    @Override
    protected Item[] getTemptItems() {
        return this.getBreedingItems();
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (this.isSleeping()) {
            this.finishAction();
        }
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide) {
            this.lastHurtGameTime = this.level().getGameTime();
        }
        return damaged;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !this.level().isClientSide && target instanceof LivingEntity living) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(living.getType()).getPath();
            if (!BLOODLESS.contains(id)) {
                CompoundTag data = living.getPersistentData();
                data.putInt("BoHPostosuchusBleedTicks", BLEED_TICKS);
                data.putInt("BoHPostosuchusBleedDelay", BLEED_INTERVAL);
                if (this.level() instanceof ServerLevel server) {
                    server.sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                            living.getX(), living.getY() + living.getBbHeight() * 0.6D, living.getZ(),
                            3, 0.2D, 0.2D, 0.2D, 0.0D);
                }
            }
        }
        return hit;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.updateAgeState();

        if (this.roarCooldownTicks > 0) {
            this.roarCooldownTicks--;
        }

        if (this.isBusy()) {
            if (this.isSleeping()) {
                if (!this.isSiestaTime() || this.isInWater() || this.isUnderWater()) {
                    this.finishAction();
                }
            } else {
                this.actionTicks--;
                if (this.actionTicks <= 0) {
                    this.finishAction();
                }
            }

            if (this.isBusy()) {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                this.stopWaterRun();
                return;
            }
        }

        if (this.trySiesta()) {
            return;
        }

        boolean hasTarget = this.getTarget() != null && this.getTarget().isAlive();
        if (hasTarget && !this.hadTarget && !this.isBaby()
                && this.roarCooldownTicks <= 0 && this.onGround()
                && !this.isInWater() && !this.isUnderWater()) {
            this.beginAction(ACTION_ROARING, ROAR_TICKS);
            this.roarCooldownTicks = ROAR_COOLDOWN_TICKS;
            this.hadTarget = true;
            return;
        }
        this.hadTarget = hasTarget;

        if (this.tryRunOnWater()) {
            return;
        }

        this.stopWaterRun();
        if (this.isInWater() || this.isUnderWater()) {
            this.wasWet = true;
        } else if (this.wasWet && this.onGround() && !this.isBusy()) {
            this.wasWet = false;
            this.beginAction(ACTION_SHAKING, SHAKE_TICKS);
            return;
        }
    }

    private void updateAgeState() {
        boolean baby = this.isBaby();
        if (this.lastBabyState == null || this.lastBabyState != baby) {
            this.refreshDimensions();
            this.lastBabyState = baby;
        }

        var maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (maxHealth != null) {
            double desiredHealth = baby ? 10.0D : 34.0D;
            if (Math.abs(maxHealth.getBaseValue() - desiredHealth) > 0.0001D) {
                double oldMax = maxHealth.getBaseValue();
                maxHealth.setBaseValue(desiredHealth);
                if (this.getHealth() >= oldMax - 0.01D) {
                    this.setHealth((float) desiredHealth);
                } else {
                    this.setHealth(Math.min(this.getHealth(), (float) desiredHealth));
                }
            }
        }
        if (movement != null) {
            double desiredSpeed = baby ? 0.14D : 0.16D;
            if (Math.abs(movement.getBaseValue() - desiredSpeed) > 0.0001D) {
                movement.setBaseValue(desiredSpeed);
            }
        }
    }

    private boolean trySiesta() {
        if (this.tickCount < this.nextSiestaCheckTick) {
            return false;
        }
        this.nextSiestaCheckTick = this.tickCount + SIESTA_CHECK_INTERVAL;

        boolean siestaTime = this.isSiestaTime();
        if (this.isSleeping()) {
            if (!siestaTime || this.isInWater() || this.isUnderWater()) {
                this.finishAction();
            }
            return this.isSleeping();
        }

        boolean recentlyHurt = this.level().getGameTime() - this.lastHurtGameTime <= 400L;
        if (siestaTime && !recentlyHurt && !this.isBusy()
                && this.onGround() && !this.isInWater() && !this.isUnderWater()) {
            this.beginAction(ACTION_SLEEPING, 0);
            return true;
        }
        return false;
    }

    private boolean isSiestaTime() {
        long timeOfDay = Math.floorMod(this.level().getDayTime(), 24_000L);
        return timeOfDay >= 5_200L && timeOfDay < 6_800L;
    }

    private boolean tryRunOnWater() {
        LivingEntity target = this.getTarget();
        if (this.isBaby() || this.isBusy() || target == null || !target.isAlive()) {
            return false;
        }

        Double surfaceY = this.findNearbyWaterSurface();
        if (surfaceY == null) {
            return false;
        }

        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
        if (horizontalDistance <= 2.0D || target.getY() <= surfaceY - 1.5D) {
            return false;
        }

        if (!this.waterRunChangedGravity) {
            this.noGravityBeforeWaterRun = this.isNoGravity();
            this.waterRunChangedGravity = true;
        }
        this.setNoGravity(true);
        this.getNavigation().stop();
        this.entityData.set(WATER_RUNNING, true);

        double directionX = dx / horizontalDistance;
        double directionZ = dz / horizontalDistance;
        double vertical = Math.max(-0.2D, Math.min(0.35D, (surfaceY + 0.05D - this.getY()) * 0.5D));
        this.setDeltaMovement(directionX * 0.3D, vertical, directionZ * 0.3D);
        this.hasImpulse = true;

        float yaw = (float) (Math.atan2(-dx, dz) * 180.0D / Math.PI);
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.SPLASH,
                    this.getX(),
                    this.getY() + 0.15D,
                    this.getZ(),
                    16,
                    0.9D,
                    0.35D,
                    0.9D,
                    0.08D
            );
            if (this.tickCount % 3 == 0) {
                serverLevel.sendParticles(
                        ParticleTypes.BUBBLE,
                        this.getX() - directionX * 1.2D,
                        this.getY() + 0.1D,
                        this.getZ() - directionZ * 1.2D,
                        5,
                        0.5D,
                        0.2D,
                        0.5D,
                        0.02D
                );
            }
        }

        return true;
    }

    private Double findNearbyWaterSurface() {
        BlockPos origin = this.blockPosition();
        for (int depth = 0; depth <= 2; depth++) {
            BlockPos position = origin.below(depth);
            if (this.level().getFluidState(position).is(FluidTags.WATER)) {
                double surfaceY = position.getY() + 1.0D;
                if (Math.abs(this.getY() - surfaceY) < 1.3D) {
                    return surfaceY;
                }
            }
        }
        return null;
    }

    private void stopWaterRun() {
        if (this.waterRunChangedGravity) {
            this.setNoGravity(this.noGravityBeforeWaterRun);
            this.waterRunChangedGravity = false;
        }
        if (this.entityData.get(WATER_RUNNING)) {
            this.entityData.set(WATER_RUNNING, false);
        }
    }

    private void beginAction(int action, int duration) {
        if (this.isBusy()) {
            return;
        }
        this.stopWaterRun();
        this.noAiBeforeAction = this.isNoAi();
        this.entityData.set(ACTION, action);
        this.actionTicks = duration;
        this.setNoAi(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void finishAction() {
        this.entityData.set(ACTION, ACTION_NONE);
        this.actionTicks = 0;
        this.setNoAi(this.noAiBeforeAction);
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
        this.setVariant(this.random.nextInt(3));
        if (reason != MobSpawnType.BREEDING && this.random.nextInt(100) < 12) {
            this.setAge(-BABY_GROWTH_TICKS);
            this.setHealth(10.0F);
        }
        this.lastBabyState = this.isBaby();
        this.updateAgeState();
        return result;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.5F, 0.5F)
                : EntityDimensions.scalable(1.1F, 1.3F);
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        PostosuchusEntity child = ModEntityTypes.POSTOSUCHUS.get().create(level);
        if (child != null) {
            child.setVariant(this.random.nextInt(3));
            child.setAge(-BABY_GROWTH_TICKS);
            child.setHealth(10.0F);
            child.lastBabyState = true;
        }
        return child;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 34.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.16D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3D);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return 0.0F;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("PostosuchusVariant", this.getVariant());
        tag.putInt("PostosuchusAction", this.entityData.get(ACTION));
        tag.putInt("PostosuchusActionTicks", this.actionTicks);
        tag.putInt("PostosuchusRoarCooldown", this.roarCooldownTicks);
        tag.putLong("PostosuchusLastHurtGameTime", this.lastHurtGameTime);
        tag.putBoolean("PostosuchusWasWet", this.wasWet);
        tag.putBoolean("PostosuchusNoAiBeforeAction", this.noAiBeforeAction);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("PostosuchusVariant", 3)) {
            this.setVariant(tag.getInt("PostosuchusVariant"));
        }
        int action = tag.getInt("PostosuchusAction");
        this.entityData.set(ACTION, Math.max(ACTION_NONE, Math.min(ACTION_SHAKING, action)));
        this.actionTicks = Math.max(0, tag.getInt("PostosuchusActionTicks"));
        this.roarCooldownTicks = Math.max(0, tag.getInt("PostosuchusRoarCooldown"));
        this.lastHurtGameTime = tag.getLong("PostosuchusLastHurtGameTime");
        this.wasWet = tag.getBoolean("PostosuchusWasWet");
        this.noAiBeforeAction = tag.getBoolean("PostosuchusNoAiBeforeAction");
        this.lastBabyState = this.isBaby();
        this.stopWaterRun();
        this.setNoGravity(false);
        if (this.isBusy()) {
            this.setNoAi(true);
        }
        this.updateAgeState();
    }
    @SubscribeEvent
    public static void updateBleeding(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !entity.isAlive()) {
            return;
        }
        CompoundTag data = entity.getPersistentData();
        int remaining = data.getInt("BoHPostosuchusBleedTicks");
        if (remaining <= 0) {
            return;
        }
        int delay = data.getInt("BoHPostosuchusBleedDelay") - 1;
        if (delay <= 0) {
            entity.hurt(entity.damageSources().generic(), 1.0F);
            if (entity.level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                        entity.getX(), entity.getY() + entity.getBbHeight() * 0.6D, entity.getZ(),
                        1, 0.08D, 0.08D, 0.08D, 0.0D);
            }
            delay = BLEED_INTERVAL;
        }
        data.putInt("BoHPostosuchusBleedTicks", remaining - 1);
        data.putInt("BoHPostosuchusBleedDelay", delay);
    }

}
