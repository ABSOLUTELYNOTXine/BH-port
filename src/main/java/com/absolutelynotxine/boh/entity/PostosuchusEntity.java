package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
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
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

@Mod.EventBusSubscriber(modid = BeastsOfTheHorizon.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PostosuchusEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(PostosuchusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(PostosuchusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> RUNNING_ON_WATER =
            SynchedEntityData.defineId(PostosuchusEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int NONE = 0;
    private static final int SLEEPING = 1;
    private static final int ROARING = 2;
    private static final int SHAKING = 3;
    private static final int BABY_GROWTH_TICKS = 1_200;
    private static final int ROAR_TICKS = 55;
    private static final int ROAR_COOLDOWN_TICKS = 600;
    private static final int SHAKE_TICKS = 30;
    private static final int BLEED_TICKS = 100;
    private static final int BLEED_INTERVAL = 20;

    private static final Set<String> LARGE_ADULTS = Set.of(
            "postosuchus", "archelon", "dunkleosteus", "pleciosaurus", "gallimimus",
            "gran_alca", "huehuecanauhtlus", "lambeosaurus", "maip", "majungasaurus",
            "hutaraptor", "iron_golem", "ravager", "warden", "wither", "ender_dragon",
            "ghast", "happy_ghast", "elder_guardian", "enderman", "sniffer", "camel",
            "hoglin", "zoglin", "horse", "donkey", "mule", "llama", "trader_llama",
            "polar_bear", "panda"
    );

    private static final Set<String> BLOODLESS = Set.of(
            "skeleton", "wither_skeleton", "stray", "bogged", "skeleton_horse",
            "iron_golem", "snow_golem", "vex", "allay", "breeze", "guardian",
            "elder_guardian", "copper_golem", "creaking"
    );

    private int actionTicks;
    private int roarCooldownTicks;
    private int lastHurtTick = -1_000;
    private int nextPreyScanTick;
    private boolean wasWet;
    private boolean noAiBeforeAction;
    private boolean noGravityBeforeWaterRun;
    private Boolean lastBabyState;
    private LivingEntity trackedPrey;

    public PostosuchusEntity(EntityType<? extends PostosuchusEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, 0);
        this.entityData.define(ACTION, NONE);
        this.entityData.define(RUNNING_ON_WATER, false);
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    public void initializeHatchVariant() {
        this.setVariant(this.random.nextInt(3));
        this.lastBabyState = null;
        this.updateAgeState();
    }

    private void setVariant(int variant) {
        this.entityData.set(VARIANT, Math.floorMod(variant, 3));
    }

    public boolean isSleeping() {
        return this.entityData.get(ACTION) == SLEEPING;
    }

    public boolean isRoaring() {
        return this.entityData.get(ACTION) == ROARING;
    }

    public boolean isShaking() {
        return this.entityData.get(ACTION) == SHAKING;
    }

    public boolean isRunningOnWater() {
        return this.entityData.get(RUNNING_ON_WATER);
    }

    private boolean isBusy() {
        return this.entityData.get(ACTION) != NONE;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        for (var wrapped : this.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof MeleeAttackGoal || wrapped.getGoal() instanceof PanicGoal) {
                this.goalSelector.removeGoal(wrapped.getGoal());
            }
        }
        for (var wrapped : this.targetSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof NearestAttackableTargetGoal<?>) {
                this.targetSelector.removeGoal(wrapped.getGoal());
            }
        }
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.9D, true) {
            @Override
            public boolean canUse() {
                return !PostosuchusEntity.this.isBaby() && !PostosuchusEntity.this.isBusy()
                        && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !PostosuchusEntity.this.isBaby() && !PostosuchusEntity.this.isBusy()
                        && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(2, new PanicGoal(this, 1.6D) {
            @Override
            public boolean canUse() {
                return PostosuchusEntity.this.isBaby() && !PostosuchusEntity.this.isBusy()
                        && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return PostosuchusEntity.this.isBaby() && !PostosuchusEntity.this.isBusy()
                        && super.canContinueToUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this, LivingEntity.class, 10, true, false,
                target -> !PostosuchusEntity.this.isBaby() && PostosuchusEntity.this.isPrey(target)
        ));
    }

    private boolean isPrey(LivingEntity target) {
        if (!target.isAlive() || target == this || target instanceof ArmorStand
                || target.getType() == this.getType()) {
            return false;
        }
        if (target instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        if (!(target instanceof Mob)) {
            return false;
        }
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath();
        return !LARGE_ADULTS.contains(id) || target.isBaby();
    }

    private LivingEntity findNearestPrey() {
        AABB area = new AABB(this.blockPosition()).inflate(18.0D, 10.0D, 18.0D);
        return this.level().getEntitiesOfClass(LivingEntity.class, area, this::isPrey)
                .stream()
                .min((left, right) -> Double.compare(this.distanceToSqr(left), this.distanceToSqr(right)))
                .orElse(null);
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide) {
            this.lastHurtTick = this.tickCount;
            if (this.isSleeping()) {
                this.finishAction();
            }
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
                if (!this.isSiestaTime() || this.isInWater()) {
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
                this.setRunningOnWater(false);
                return;
            }
        }

        if (this.tickCount >= this.nextPreyScanTick) {
            this.nextPreyScanTick = this.tickCount + 10;
            boolean hadPrey = this.trackedPrey != null && this.trackedPrey.isAlive();
            this.trackedPrey = this.isBaby() ? null : this.findNearestPrey();
            if (this.trackedPrey != null && !hadPrey && this.onGround() && !this.isInWater()) {
                this.startRoar();
                if (this.isRoaring()) {
                    return;
                }
            }
        } else if (this.trackedPrey != null && !this.trackedPrey.isAlive()) {
            this.trackedPrey = null;
        }

        if (this.trySiesta()) {
            return;
        }

        if (this.updateWaterRun()) {
            return;
        }

        if (this.isInWater() && !this.isRunningOnWater()) {
            this.wasWet = true;
        } else if (this.wasWet && this.onGround() && !this.isInWater() && !this.isBusy()) {
            this.wasWet = false;
            this.beginAction(SHAKING, SHAKE_TICKS);
        }
    }

    private void updateAgeState() {
        boolean baby = this.isBaby();
        if (this.lastBabyState == null || this.lastBabyState != baby) {
            this.refreshDimensions();
            this.lastBabyState = baby;
        }
        var maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        var attack = this.getAttribute(Attributes.ATTACK_DAMAGE);
        var knockback = this.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (maxHealth != null) {
            maxHealth.setBaseValue(baby ? 10.0D : 34.0D);
            this.setHealth(Math.min(this.getHealth(), this.getMaxHealth()));
        }
        if (speed != null) {
            speed.setBaseValue(baby ? 0.14D : 0.16D);
        }
        if (attack != null) {
            attack.setBaseValue(baby ? 0.0D : 6.0D);
        }
        if (knockback != null) {
            knockback.setBaseValue(baby ? 0.0D : 0.3D);
        }
    }

    private boolean isSiestaTime() {
        long time = Math.floorMod(this.level().getDayTime(), 24_000L);
        return time >= 5_200L && time < 6_800L && this.tickCount - this.lastHurtTick > 400;
    }

    private boolean trySiesta() {
        if (!this.isSiestaTime() || this.isBusy() || !this.onGround() || this.isInWater()) {
            return false;
        }
        this.trackedPrey = null;
        this.beginAction(SLEEPING, 0);
        return true;
    }

    private void startRoar() {
        if (this.isBusy() || this.roarCooldownTicks > 0) {
            return;
        }
        this.roarCooldownTicks = ROAR_COOLDOWN_TICKS;
        this.beginAction(ROARING, ROAR_TICKS);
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

    private void finishAction() {
        this.entityData.set(ACTION, NONE);
        this.actionTicks = 0;
        this.setNoAi(this.noAiBeforeAction);
    }

    private boolean updateWaterRun() {
        LivingEntity prey = this.trackedPrey;
        if (this.isBaby() || this.isBusy() || prey == null || !prey.isAlive()) {
            this.setRunningOnWater(false);
            return false;
        }
        int surfaceY = this.getWaterSurfaceY();
        if (surfaceY == Integer.MIN_VALUE) {
            this.setRunningOnWater(false);
            return false;
        }
        double dx = prey.getX() - this.getX();
        double dz = prey.getZ() - this.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance <= 2.0D || prey.getY() <= surfaceY - 1.5D) {
            this.setRunningOnWater(false);
            return false;
        }

        if (!this.isRunningOnWater()) {
            this.noGravityBeforeWaterRun = this.isNoGravity();
        }
        this.setRunningOnWater(true);
        this.setNoGravity(true);
        this.getNavigation().stop();
        float yaw = (float) (Mth.atan2(-dx, dz) * (180.0D / Math.PI));
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        double vertical = Mth.clamp((surfaceY + 0.05D - this.getY()) * 0.5D, -0.2D, 0.35D);
        this.setDeltaMovement(dx / distance * 0.3D, vertical, dz / distance * 0.3D);
        this.hasImpulse = true;
        return true;
    }

    private int getWaterSurfaceY() {
        BlockPos pos = BlockPos.containing(this.getX(), this.getY() - 0.3D, this.getZ());
        int y = pos.getY();
        if (this.level().getFluidState(pos).is(FluidTags.WATER)) {
            for (int i = 0; i < 2 && this.isWaterAt(pos.getX(), y + 1, pos.getZ()); i++) {
                y++;
            }
            if (this.isWaterAt(pos.getX(), y + 1, pos.getZ())) {
                return Integer.MIN_VALUE;
            }
            y++;
        } else if (!this.isWaterAt(pos.getX(), y - 1, pos.getZ())) {
            return Integer.MIN_VALUE;
        }
        return Math.abs(this.getY() - y) < 1.3D ? y : Integer.MIN_VALUE;
    }

    private boolean isWaterAt(int x, int y, int z) {
        return this.level().getFluidState(new BlockPos(x, y, z)).is(FluidTags.WATER);
    }

    private void setRunningOnWater(boolean running) {
        boolean current = this.entityData.get(RUNNING_ON_WATER);
        if (current == running) {
            return;
        }
        this.entityData.set(RUNNING_ON_WATER, running);
        if (!running && this.isNoGravity()) {
            this.setNoGravity(this.noGravityBeforeWaterRun);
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
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.SPAWN_EGG) {
            this.setAge(this.random.nextInt(100) < 12 ? -BABY_GROWTH_TICKS : 0);
        }
        this.setVariant(this.random.nextInt(3));
        this.lastBabyState = null;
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
    public void spawnChildFromBreeding(ServerLevel level, net.minecraft.world.entity.animal.Animal partner) {
        if (!(partner instanceof PostosuchusEntity)) {
            return;
        }
        this.setAge(6_000);
        partner.setAge(6_000);
        this.resetLove();
        partner.resetLove();
        level.broadcastEntityEvent(this, (byte) 18);
        var egg = ModItems.CONTENT_ITEMS.get("postosuchus_egg");
        if (egg != null) {
            this.spawnAtLocation(egg.get());
        }
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 34.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.16D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 20.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3D);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("PostosuchusVariant", this.getVariant());
        tag.putInt("PostosuchusAction", this.entityData.get(ACTION));
        tag.putInt("PostosuchusActionTicks", this.actionTicks);
        tag.putInt("PostosuchusRoarCooldown", this.roarCooldownTicks);
        tag.putBoolean("PostosuchusWasWet", this.wasWet);
        tag.putBoolean("PostosuchusNoAiBeforeAction", this.noAiBeforeAction);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("PostosuchusVariant", 3)) {
            this.setVariant(tag.getInt("PostosuchusVariant"));
        }
        this.entityData.set(ACTION, Math.max(NONE, Math.min(SHAKING, tag.getInt("PostosuchusAction"))));
        this.actionTicks = Math.max(0, tag.getInt("PostosuchusActionTicks"));
        this.roarCooldownTicks = Math.max(0, tag.getInt("PostosuchusRoarCooldown"));
        this.wasWet = tag.getBoolean("PostosuchusWasWet");
        this.noAiBeforeAction = tag.getBoolean("PostosuchusNoAiBeforeAction");
        this.lastBabyState = null;
        this.updateAgeState();
        if (this.isBusy()) {
            this.setNoAi(true);
        }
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
