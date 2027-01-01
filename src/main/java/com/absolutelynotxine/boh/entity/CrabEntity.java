package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Set;

public final class CrabEntity extends GroundCreatureEntity {
    private static final int BABY_GROWTH_TICKS = 24_000;

    private static final EntityDataAccessor<Integer> BURROW_STATE =
            SynchedEntityData.defineId(CrabEntity.class, EntityDataSerializers.INT);

    private static final int UNBURIED = 0;
    private static final int BURIED = 1;
    private static final int PEEKING = 2;
    private static final int RELAXING = 3;
    private static final int EMERGING = 4;
    private static final int SEEKING_HIDE = 5;

    private static final Set<String> VALID_FLOOR = Set.of(
            "sand",
            "red_sand",
            "gravel",
            "mud",
            "clay",
            "dirt",
            "coarse_dirt",
            "rooted_dirt",
            "grass_block",
            "podzol",
            "mycelium"
    );

    private int stateTicks;
    private int nextThreatCheck;
    private int nextBurrowSearch;
    private int seekTicks;
    private BlockPos seekTarget;

    public CrabEntity(EntityType<? extends CrabEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BURROW_STATE, UNBURIED);
    }

    private void setBurrowState(int state) {
        this.entityData.set(BURROW_STATE, state);
        this.refreshDimensions();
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
            this.setAge(this.random.nextInt(100) < 10 ? -BABY_GROWTH_TICKS : 0);
        }
        return result;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        if (this.isBuried()) {
            return EntityDimensions.fixed(0.0F, 0.0F);
        }
        return this.isBaby()
                ? EntityDimensions.scalable(0.3F, 0.2F)
                : EntityDimensions.scalable(0.8F, 0.3F);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 6.0F, 1.2D, 1.7D));
    }

    public int getBurrowState() {
        return this.entityData.get(BURROW_STATE);
    }

    public boolean isBuried() {
        int state = this.getBurrowState();
        return state == BURIED || state == PEEKING || state == RELAXING || state == EMERGING;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.isBuried()) {
            this.tickBuriedState();
            return;
        }

        if (this.getBurrowState() == SEEKING_HIDE) {
            this.tickSeekingHide();
            return;
        }

        if (this.isBaby() || this.isPassenger() || !this.onGround()) {
            return;
        }

        if (this.tickCount < this.nextThreatCheck) {
            return;
        }
        this.nextThreatCheck = this.tickCount + 10;

        LivingEntity threat = this.findThreat(7.0D, 2.0D);
        if (threat == null) {
            return;
        }

        if (this.canBurrowHere(this.blockPosition().below())) {
            this.enterBurrow();
        } else {
            this.beginSeekingHide();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isBuried()) {
            return false;
        }

        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && !this.isBaby() && !this.isDeadOrDying()) {
            if (this.canBurrowHere(this.blockPosition().below())) {
                this.enterBurrow();
            } else {
                this.beginSeekingHide();
            }
        }
        return damaged;
    }

    private void beginSeekingHide() {
        if (this.getBurrowState() != UNBURIED) {
            return;
        }
        this.setBurrowState(SEEKING_HIDE);
        this.seekTicks = 0;
        this.seekTarget = null;
        this.stateTicks = 160;
        this.nextBurrowSearch = 0;
    }

    private void tickSeekingHide() {
        this.seekTicks++;
        if (this.seekTicks >= 160) {
            this.finishSeekingHide();
            return;
        }

        if (this.seekTarget != null && this.canBurrowHere(this.seekTarget)) {
            double distance = this.distanceToSqr(
                    this.seekTarget.getX() + 0.5D,
                    this.seekTarget.getY() + 1.0D,
                    this.seekTarget.getZ() + 0.5D
            );
            if (distance <= 2.25D) {
                this.enterBurrow();
                return;
            }
            this.getNavigation().moveTo(
                    this.seekTarget.getX() + 0.5D,
                    this.seekTarget.getY() + 1.0D,
                    this.seekTarget.getZ() + 0.5D,
                    1.25D
            );
            return;
        }

        this.seekTarget = null;
        if (this.tickCount < this.nextBurrowSearch) {
            return;
        }
        this.nextBurrowSearch = this.tickCount + 10;
        this.seekTarget = this.findValidBurrowSpot();
    }

    private void enterBurrow() {
        this.setBurrowState(BURIED);
        this.stateTicks = 400 + this.random.nextInt(301);
        this.seekTarget = null;
        this.seekTicks = 0;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.setInvisible(true);
        this.setNoAi(true);
        this.setNoGravity(true);
    }

    private void tickBuriedState() {
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        if (!this.canBurrowHere(this.blockPosition().below())) {
            this.beginEmerging();
            return;
        }

        LivingEntity threat = this.findThreat(7.0D, 2.0D);
        int state = this.getBurrowState();

        if (threat != null) {
            if (state == RELAXING || state == EMERGING) {
                this.entityData.set(BURROW_STATE, BURIED);
                this.stateTicks = 400 + this.random.nextInt(301);
                this.setInvisible(true);
                return;
            }

            if (state == BURIED) {
                if (--this.stateTicks <= 0) {
                    this.setBurrowState(PEEKING);
                    this.stateTicks = 40;
                    this.setInvisible(false);
                }
                return;
            }

            if (state == PEEKING && --this.stateTicks <= 0) {
                this.entityData.set(BURROW_STATE, BURIED);
                this.stateTicks = 400 + this.random.nextInt(301);
                this.setInvisible(true);
            }
            return;
        }

        if (state == BURIED || state == PEEKING) {
            this.setBurrowState(RELAXING);
            this.stateTicks = 80;
            this.setInvisible(true);
            return;
        }

        if (state == RELAXING && --this.stateTicks <= 0) {
            this.beginEmerging();
            return;
        }

        if (state == EMERGING && --this.stateTicks <= 0) {
            this.finishEmerging();
        }
    }

    private void beginEmerging() {
        this.setBurrowState(EMERGING);
        this.stateTicks = 20;
        this.setInvisible(false);
        this.setNoGravity(false);
    }

    private void finishEmerging() {
        this.setBurrowState(UNBURIED);
        this.stateTicks = 0;
        this.setInvisible(false);
        this.setNoAi(false);
        this.setNoGravity(false);
        this.nextThreatCheck = this.tickCount + 20;
    }

    private void finishSeekingHide() {
        this.entityData.set(BURROW_STATE, UNBURIED);
        this.seekTicks = 0;
        this.seekTarget = null;
        this.getNavigation().stop();
        this.nextThreatCheck = this.tickCount + 40;
    }

    private LivingEntity findThreat(double horizontalRange, double verticalRange) {
        return this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(horizontalRange, verticalRange, horizontalRange),
                entity -> entity != this
                        && entity.isAlive()
                        && (entity instanceof Monster
                        || entity instanceof Player player && !player.isCreative() && !player.isSpectator())
        ).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private BlockPos findValidBurrowSpot() {
        BlockPos origin = this.blockPosition();
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                for (int y = -1; y <= 1; y++) {
                    BlockPos pos = origin.offset(x, y, z);
                    if (!this.canBurrowHere(pos)) {
                        continue;
                    }
                    double distance = this.distanceToSqr(
                            pos.getX() + 0.5D,
                            pos.getY() + 1.0D,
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

    private boolean canBurrowHere(BlockPos floor) {
        String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getKey(this.level().getBlockState(floor).getBlock()).getPath();
        return VALID_FLOOR.contains(path);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BurrowState", this.getBurrowState());
        tag.putInt("StateTicks", this.stateTicks);
        tag.putInt("SeekTicks", this.seekTicks);
        tag.putInt("NextThreatCheck", this.nextThreatCheck);
        if (this.seekTarget != null) {
            tag.putLong("SeekTarget", this.seekTarget.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setBurrowState(tag.getInt("BurrowState"));
        this.stateTicks = tag.getInt("StateTicks");
        this.seekTicks = tag.getInt("SeekTicks");
        this.nextThreatCheck = tag.getInt("NextThreatCheck");
        this.seekTarget = tag.contains("SeekTarget") ? BlockPos.of(tag.getLong("SeekTarget")) : null;
        if (this.isBuried()) {
            this.setInvisible(true);
            this.setNoAi(true);
            this.setNoGravity(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return GroundCreatureEntity.createAttributes(40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.12D);
    }
}
