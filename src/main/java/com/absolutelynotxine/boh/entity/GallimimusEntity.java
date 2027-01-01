package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Set;

public final class GallimimusEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> BURROW_PHASE =
            SynchedEntityData.defineId(GallimimusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BEDROCK_ACTION =
            SynchedEntityData.defineId(GallimimusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BEDROCK_WET =
            SynchedEntityData.defineId(GallimimusEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int BEDROCK_ACTION_NONE = 0;
    private static final int BEDROCK_ACTION_ALERT = 1;
    private static final int BEDROCK_ACTION_SHAKE = 2;
    private static final int BEDROCK_ACTION_ROAR = 3;

    private static final Set<String> SOFT_GROUND = Set.of(
            "grass_block",
            "dirt",
            "coarse_dirt",
            "rooted_dirt",
            "podzol",
            "mycelium",
            "dirt_path",
            "farmland",
            "sand",
            "red_sand",
            "gravel",
            "clay",
            "mud",
            "moss_block",
            "pale_moss_block",
            "soul_sand",
            "soul_soil",
            "snow",
            "snow_block"
    );

    private static final Set<String> MOD_PREDATORS = Set.of(
            "maip",
            "majungasaurus",
            "postosuchus",
            "hutaraptor",
            "stenonichus",
            "thylacine"
    );

    private int burrowPhase;
    private int burrowPhaseEndsAt;
    private int nextBurrowTick;
    private Vec3 burrowEscapeDirection = Vec3.ZERO;
    private int fleeingUntil;
    private int nextFleeTick;
    private int wetTicks;
    private int wetDryTicks;
    private int shakeTicks;
    private int roarTicks;
    private int nextRoarCheck;
    private double fallPeakY = Double.NEGATIVE_INFINITY;
    private boolean wasInWater;
    private boolean flapping;
    private LivingEntity counterTarget;
    private int counterHitAt = -1;
    private int counterEndsAt = -1;
    private boolean counterHitDone;

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BURROW_PHASE, 0);
        this.entityData.define(BEDROCK_ACTION, BEDROCK_ACTION_NONE);
        this.entityData.define(BEDROCK_WET, false);
    }

    public int getBurrowPhase() {
        return this.entityData.get(BURROW_PHASE);
    }

    public boolean isBurrowed() {
        return this.getBurrowPhase() != 0;
    }

    public int getMarkVariant() {
        int phase = this.getBurrowPhase();
        if (phase == 1) return 4;
        if (phase >= 2) return 5;
        return this.entityData.get(BEDROCK_ACTION) == BEDROCK_ACTION_ALERT ? 3 : 0;
    }

    public boolean isWet() {
        return this.entityData.get(BEDROCK_WET);
    }

    private void setWet(boolean wet) {
        this.entityData.set(BEDROCK_WET, wet);
    }

    public String getBedrockAction() {
        return switch (this.entityData.get(BEDROCK_ACTION)) {
            case BEDROCK_ACTION_ALERT -> "alert";
            case BEDROCK_ACTION_SHAKE -> "shake";
            case BEDROCK_ACTION_ROAR -> "roar";
            default -> "none";
        };
    }

    private void refreshBedrockAction() {
        int action = this.shakeTicks > 0
                ? BEDROCK_ACTION_SHAKE
                : this.roarTicks > 0
                        ? BEDROCK_ACTION_ROAR
                        : this.fleeingUntil > this.tickCount ? BEDROCK_ACTION_ALERT : BEDROCK_ACTION_NONE;
        this.entityData.set(BEDROCK_ACTION, action);
    }

    private void setBurrowPhase(int phase) {
        this.entityData.set(BURROW_PHASE, phase);
    }

    public GallimimusEntity(EntityType<? extends GallimimusEntity> type, Level level) {
        super(type, level);
        this.nextRoarCheck = this.tickCount + 100;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.tickWaterState();
        if (this.roarTicks > 0) this.roarTicks--;
        if (this.tickCount >= this.nextRoarCheck) {
            this.nextRoarCheck = this.tickCount + 100;
            boolean noCurrentAction = this.shakeTicks <= 0
                    && this.roarTicks <= 0
                    && this.fleeingUntil <= this.tickCount;
            boolean eligible = !this.isBaby()
                    && this.burrowPhase == 0
                    && !this.isPassenger()
                    && !this.isInWater()
                    && !this.isWet()
                    && !this.isOrderedToSit()
                    && noCurrentAction
                    && this.getDeltaMovement().horizontalDistance() <= 0.02D;
            if (eligible && this.random.nextFloat() < 0.02F) this.roarTicks = 40;
        }
        this.refreshBedrockAction();
        this.tickFallGlide();
        if (this.getControllingPassenger() instanceof Player rider) {
            rider.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 10, 0, false, false));
        }
        this.tickCounterAttack();

        if (this.counterEndsAt > this.tickCount) {
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }

        if (this.burrowPhase != 0) {
            this.tickBurrowing();
            return;
        }

        if (this.isTame() || this.isBaby() || this.isInWater() || this.isPassenger()) {
            return;
        }

        if (this.tickCount >= this.nextFleeTick) {
            this.nextFleeTick = this.tickCount + 10;
            LivingEntity predator = this.findNearbyPredator();
            if (predator != null) {
                this.reactToPredator(predator);
            }
        }

        if (this.tickCount >= this.nextBurrowTick
                && this.onGround()
                && this.isSoftGround(this.blockPosition().below())
                && this.getTarget() == null
                && this.random.nextInt(100) < 8) {
            this.beginBurrowing(null);
        }
    }

    private void tickWaterState() {
        if (this.isInWater()) {
            this.wetTicks++;
            this.wasInWater = true;
            this.wetDryTicks = 10;
            this.setWet(true);
            return;
        }

        boolean justExitedWater = false;
        if (this.wasInWater) {
            this.wasInWater = false;
            if (this.wetTicks >= 20) {
                this.shakeTicks = 44;
                this.level().playSound(
                        null,
                        this.blockPosition(),
                        SoundEvents.GENERIC_SPLASH,
                        SoundSource.NEUTRAL,
                        0.6F,
                        1.0F
                );
            }
            this.wetTicks = 0;
            this.wetDryTicks = 10;
            this.setWet(true);
            justExitedWater = true;
        }

        if (!justExitedWater && this.wetDryTicks > 0) {
            this.wetDryTicks--;
            if (this.wetDryTicks == 0) {
                this.setWet(false);
            }
        }

        if (this.shakeTicks > 0) {
            this.shakeTicks--;
            if (this.tickCount % 2 == 0) {
                for (int i = 0; i < 3; i++) {
                    this.level().addParticle(
                            ParticleTypes.SPLASH,
                            this.getX() + (this.random.nextDouble() - 0.5D) * 1.8D,
                            this.getY() + 0.4D + this.random.nextDouble() * 1.2D,
                            this.getZ() + (this.random.nextDouble() - 0.5D) * 1.8D,
                            0.0D,
                            0.05D,
                            0.0D
                    );
                }
            }
        }
    }

    private void tickFallGlide() {
        if (this.onGround() || this.isInWater()) {
            this.fallPeakY = Double.NEGATIVE_INFINITY;
            this.flapping = false;
            return;
        }

        double y = this.getY();
        this.fallPeakY = Math.max(this.fallPeakY, y);
        double fallDistance = this.fallPeakY - y;
        if (this.getDeltaMovement().y < 0.0D && fallDistance >= 3.0D) {
            this.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 10, 0, false, false));
            if (!this.flapping) {
                this.flapping = true;
                this.level().playSound(
                        null,
                        this.blockPosition(),
                        SoundEvents.ELYTRA_FLYING,
                        SoundSource.NEUTRAL,
                        0.25F,
                        1.5F
                );
            }
        }
    }

    private LivingEntity findNearbyPredator() {
        return this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(9.0D),
                entity -> entity != this
                        && entity.isAlive()
                        && !(entity instanceof Player)
                        && this.isPredator(entity)
        ).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private boolean isPredator(LivingEntity entity) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        if (entity instanceof TamableAnimal tameable && tameable.isTame()) {
            return false;
        }
        return entity instanceof Monster || MOD_PREDATORS.contains(id) || id.equals("wolf");
    }

    private void reactToPredator(LivingEntity predator) {
        if (this.isTame() || this.isBaby() || this.isPassenger() || this.isInWater()) {
            return;
        }

        if (this.onGround()
                && this.isSoftGround(this.blockPosition().below())
                && this.tickCount >= this.nextBurrowTick) {
            this.beginBurrowing(predator);
            return;
        }

        if (this.tickCount >= this.fleeingUntil) {
            this.fleeingUntil = this.tickCount + 80;
        }
        this.refreshBedrockAction();

        Vec3 away = this.position().subtract(predator.position());
        away = new Vec3(away.x, 0.0D, away.z);
        if (away.lengthSqr() < 1.0E-6D) {
            away = new Vec3(this.random.nextDouble() - 0.5D, 0.0D, this.random.nextDouble() - 0.5D);
        }
        away = away.normalize();
        Vec3 destination = this.position().add(away.scale(10.0D));
        this.getNavigation().moveTo(destination.x, this.getY(), destination.z, 1.7D);
    }

    private void startCounterAttack(LivingEntity attacker) {
        if (this.isTame() || this.isBaby() || this.isPassenger()
                || this.counterEndsAt > this.tickCount || attacker instanceof GallimimusEntity) {
            return;
        }
        this.counterTarget = attacker;
        this.counterHitAt = this.tickCount + 6;
        this.counterEndsAt = this.tickCount + 14;
        this.counterHitDone = false;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void tickCounterAttack() {
        if (this.counterEndsAt < 0) {
            return;
        }
        if (!this.counterHitDone && this.tickCount >= this.counterHitAt) {
            this.counterHitDone = true;
            LivingEntity target = this.counterTarget;
            if (target != null && target.isAlive()
                    && target.level() == this.level()
                    && this.distanceToSqr(target) <= 16.0D) {
                target.hurt(this.damageSources().mobAttack(this), 6.0F);
            }
        }
        if (this.tickCount >= this.counterEndsAt) {
            LivingEntity target = this.counterTarget;
            this.counterTarget = null;
            this.counterHitAt = -1;
            this.counterEndsAt = -1;
            this.counterHitDone = false;
            if (target != null && target.isAlive() && target.level() == this.level()) {
                this.fleeFrom(target, 120);
            }
        }
    }

    private void fleeFrom(LivingEntity threat, int durationTicks) {
        this.fleeingUntil = Math.max(this.fleeingUntil, this.tickCount + durationTicks);
        this.refreshBedrockAction();
        Vec3 away = this.position().subtract(threat.position());
        away = new Vec3(away.x, 0.0D, away.z);
        if (away.lengthSqr() < 1.0E-6D) {
            away = new Vec3(this.random.nextDouble() - 0.5D, 0.0D, this.random.nextDouble() - 0.5D);
        }
        away = away.normalize();
        Vec3 destination = this.position().add(away.scale(10.0D));
        this.getNavigation().moveTo(destination.x, this.getY(), destination.z, 1.7D);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.burrowPhase != 0) {
            if (!(source.getEntity() instanceof Player player)) {
                return false;
            }
            this.finishBurrowEarly();
            boolean damaged = super.hurt(source, amount);
            if (damaged) {
                this.fleeFrom(player, 120);
            }
            return damaged;
        }

        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && source.getEntity() instanceof LivingEntity attacker) {
            if (this.isTame() || this.isBaby()) {
                this.fleeFrom(attacker, 120);
            } else {
                this.startCounterAttack(attacker);
            }
        }
        return damaged;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.5F, 0.9F)
                : EntityDimensions.scalable(1.0F, 2.5F);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isSaddled() && stack.is(Items.SHEARS) && !player.isCrouching() && !this.isVehicle()) {
            if (!this.level().isClientSide) {
                stack.hurtAndBreak(1, player, entity -> entity.broadcastBreakEvent(hand));
                this.removeSaddle();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    private void beginBurrowing(LivingEntity threat) {
        if (this.isTame() || this.isBaby() || this.isInWater() || !this.onGround()
                || !this.isSoftGround(this.blockPosition().below()) || this.burrowPhase != 0) {
            return;
        }

        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.setNoAi(true);
        this.burrowPhase = 1;
        this.setBurrowPhase(1);
        this.burrowPhaseEndsAt = this.tickCount + 13;
        this.burrowEscapeDirection = threat == null
                ? new Vec3(this.random.nextDouble() - 0.5D, 0.0D, this.random.nextDouble() - 0.5D)
                : this.position().subtract(threat.position()).multiply(1.0D, 0.0D, 1.0D);
        if (this.burrowEscapeDirection.lengthSqr() < 1.0E-6D) {
            this.burrowEscapeDirection = new Vec3(1.0D, 0.0D, 0.0D);
        }
        this.burrowEscapeDirection = this.burrowEscapeDirection.normalize();
        this.level().playSound(
                null,
                this.blockPosition(),
                SoundEvents.GRAVEL_BREAK,
                SoundSource.NEUTRAL,
                0.6F,
                0.8F + this.random.nextFloat() * 0.3F
        );
    }

    private void tickBurrowing() {
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        if (this.tickCount < this.burrowPhaseEndsAt) {
            return;
        }

        if (this.burrowPhase == 1) {
            this.burrowPhase = 2;
            this.setBurrowPhase(2);
            this.burrowPhaseEndsAt = this.tickCount + 200;
            return;
        }
        if (this.burrowPhase == 2) {
            this.burrowPhase = 3;
            this.setBurrowPhase(3);
            this.burrowPhaseEndsAt = this.tickCount + 23;
            return;
        }

        this.burrowPhase = 0;
        this.setBurrowPhase(0);
        this.burrowPhaseEndsAt = 0;
        this.setNoAi(false);
        this.nextBurrowTick = this.tickCount + 120;
        Vec3 destination = this.position().add(this.burrowEscapeDirection.scale(10.0D));
        this.getNavigation().moveTo(destination.x, this.getY(), destination.z, 1.7D);
        this.fleeingUntil = this.tickCount + 120;
        this.refreshBedrockAction();
        this.burrowEscapeDirection = Vec3.ZERO;
    }

    private void finishBurrowEarly() {
        this.burrowPhase = 0;
        this.burrowPhaseEndsAt = 0;
        this.setNoAi(false);
        this.nextBurrowTick = this.tickCount + 120;
        this.burrowEscapeDirection = Vec3.ZERO;
    }

    private boolean isSoftGround(BlockPos pos) {
        String path = BuiltInRegistries.BLOCK.getKey(this.level().getBlockState(pos).getBlock()).getPath();
        return SOFT_GROUND.contains(path);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        float base = super.getRiddenSpeed(player);
        var feather = ModItems.CONTENT_ITEMS.get("gallimimus_feather");
        if (feather == null) {
            return base;
        }

        ItemStack main = player.getItemBySlot(EquipmentSlot.MAINHAND);
        ItemStack off = player.getItemBySlot(EquipmentSlot.OFFHAND);
        return main.is(feather.get()) || off.is(feather.get()) ? base * 1.65F : base;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BurrowPhase", this.burrowPhase);
        tag.putInt("BurrowPhaseRemainingTicks", Math.max(0, this.burrowPhaseEndsAt - this.tickCount));
        tag.putInt("NextBurrowDelayTicks", Math.max(0, this.nextBurrowTick - this.tickCount));
        tag.putDouble("BurrowEscapeX", this.burrowEscapeDirection.x);
        tag.putDouble("BurrowEscapeZ", this.burrowEscapeDirection.z);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.burrowPhase = Math.max(0, Math.min(3, tag.getInt("BurrowPhase")));
        this.setBurrowPhase(this.burrowPhase);
        this.burrowPhaseEndsAt = this.tickCount + Math.max(0, tag.getInt("BurrowPhaseRemainingTicks"));
        this.nextBurrowTick = this.tickCount + Math.max(0, tag.getInt("NextBurrowDelayTicks"));
        this.burrowEscapeDirection = new Vec3(
                tag.getDouble("BurrowEscapeX"), 0.0D, tag.getDouble("BurrowEscapeZ")
        );
        this.setNoAi(this.burrowPhase != 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.42D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }
}
