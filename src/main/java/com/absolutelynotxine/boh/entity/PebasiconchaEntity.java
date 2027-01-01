package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

public final class PebasiconchaEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> SHELL_STATE =
            SynchedEntityData.defineId(PebasiconchaEntity.class, EntityDataSerializers.INT);

    private static final int SHELL_ENTERING = 1;
    private static final int SHELL_IN = 2;
    private static final int SHELL_PEEKING = 3;
    private static final int SHELL_EXITING = 4;

    private int shellTimer;
    private int threatFreeTicks;
    private int threatTicks;
    private int nextThreatCheck;
    private int nextTrailTick;
    private int recentDamageUntil;

    public PebasiconchaEntity(EntityType<? extends PebasiconchaEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SHELL_STATE, 0);
    }

    public int getShellState() {
        return this.entityData.get(SHELL_STATE);
    }

    public boolean isShelled() {
        return this.getShellState() == SHELL_IN || this.getShellState() == SHELL_PEEKING;
    }

    public boolean isPeeking() {
        return this.getShellState() == SHELL_PEEKING;
    }

    private void setShellState(int state) {
        this.entityData.set(SHELL_STATE, state);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isShelled()) {
            return false;
        }

        if (this.getShellState() == SHELL_ENTERING || this.getShellState() == SHELL_EXITING) {
            amount *= 0.25F;
        }

        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && !this.isDeadOrDying()) {
            this.recentDamageUntil = this.tickCount + 100;
            if (this.getShellState() == 0) {
                this.beginShellEntry();
            }
        }
        return damaged;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.getShellState() != 0) {
            this.tickShellCycle();
            return;
        }

        if (this.tickCount >= this.nextThreatCheck) {
            this.nextThreatCheck = this.tickCount + 10;
            LivingEntity threat = this.findNearbyThreat();
            if (threat != null) {
                this.beginShellEntry();
                return;
            }
        }

        if (this.tickCount >= this.nextTrailTick
                && this.onGround()
                && !this.horizontalCollision
                && this.getDeltaMovement().horizontalDistanceSqr() > 0.0025D) {
            this.nextTrailTick = this.tickCount + 6;
            this.placeTrail();
        }
    }

    private void beginShellEntry() {
        if (this.getShellState() != 0) {
            return;
        }
        this.setShellState(SHELL_ENTERING);
        this.shellTimer = 15;
        this.threatFreeTicks = 0;
        this.threatTicks = 0;
        this.setNoAi(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.level().playSound(
                null,
                this.blockPosition(),
                net.minecraft.sounds.SoundEvents.SLIME_ATTACK,
                net.minecraft.sounds.SoundSource.NEUTRAL,
                0.8F,
                0.7F
        );
    }

    private void tickShellCycle() {
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);

        switch (this.getShellState()) {
            case SHELL_ENTERING -> {
                if (--this.shellTimer <= 0) {
                    this.setShellState(SHELL_IN);
                    this.shellTimer = 0;
                }
            }
            case SHELL_IN -> this.tickShelledState();
            case SHELL_PEEKING -> {
                if (--this.shellTimer <= 0) {
                    this.setShellState(SHELL_IN);
                    this.shellTimer = 0;
                    this.threatTicks = 0;
                }
            }
            case SHELL_EXITING -> {
                if (--this.shellTimer <= 0) {
                    this.setShellState(0);
                    this.setNoAi(false);
                    this.threatFreeTicks = 0;
                    this.threatTicks = 0;
                    this.nextThreatCheck = this.tickCount + 10;
                    this.level().playSound(
                            null,
                            this.blockPosition(),
                            net.minecraft.sounds.SoundEvents.SLIME_SQUISH,
                            net.minecraft.sounds.SoundSource.NEUTRAL,
                            0.7F,
                            1.1F
                    );
                }
            }
            default -> this.setShellState(0);
        }
    }

    private void tickShelledState() {
        LivingEntity threat = this.findShelledThreat();
        if (threat != null) {
            this.threatFreeTicks = 0;
            this.threatTicks++;
            if (this.threatTicks >= 500) {
                this.setShellState(SHELL_PEEKING);
                this.shellTimer = 40;
                this.level().playSound(
                        null,
                        this.blockPosition(),
                        net.minecraft.sounds.SoundEvents.SLIME_SQUISH_SMALL,
                        net.minecraft.sounds.SoundSource.NEUTRAL,
                        0.5F,
                        1.2F
                );
            }
            return;
        }

        this.threatTicks = 0;
        this.threatFreeTicks++;
        if (this.threatFreeTicks >= 80) {
            this.setShellState(SHELL_EXITING);
            this.shellTimer = 20;
        }
    }

    private LivingEntity findNearbyThreat() {
        Monster monster = this.level().getEntitiesOfClass(
                Monster.class,
                this.getBoundingBox().inflate(3.0D),
                LivingEntity::isAlive
        ).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (monster != null) {
            return monster;
        }

        if (this.tickCount > this.recentDamageUntil) {
            return null;
        }

        return this.level().getEntitiesOfClass(
                Player.class,
                this.getBoundingBox().inflate(5.0D),
                player -> player.isAlive() && !player.isCreative() && !player.isSpectator() && !player.isCrouching()
        ).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private LivingEntity findShelledThreat() {
        Monster monster = this.level().getEntitiesOfClass(
                Monster.class,
                this.getBoundingBox().inflate(7.0D),
                LivingEntity::isAlive
        ).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (monster != null) {
            return monster;
        }

        return this.level().getEntitiesOfClass(
                Player.class,
                this.getBoundingBox().inflate(7.0D),
                player -> player.isAlive() && !player.isCreative() && !player.isSpectator() && !player.isCrouching()
        ).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private void placeTrail() {
        BlockPos feet = this.blockPosition();
        BlockPos below = feet.below();
        BlockState floor = this.level().getBlockState(below);
        if (!this.level().isEmptyBlock(feet) || floor.isAir() || !floor.isSolid()) {
            return;
        }

        String path = BuiltInRegistries.BLOCK.getKey(floor.getBlock()).getPath();
        if (path.matches(".*(snow|leaves|carpet|slab|stairs|fence|wall|pane|farmland|dirt_path|trapdoor|chest).*")) {
            return;
        }

        this.level().setBlock(
                feet,
                ModBlocks.BLOCKS_BY_ID.get("slime_trail").get().defaultBlockState(),
                3
        );
    }

    @Override
    protected ResourceLocation getDefaultLootTable() {
        if (this.isBaby()) {
            return ResourceLocation.fromNamespaceAndPath("boh", "entities/pebasiconcha_baby");
        }
        return super.getDefaultLootTable();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ShellState", this.getShellState());
        tag.putInt("ShellTimer", this.shellTimer);
        tag.putInt("ThreatFreeTicks", this.threatFreeTicks);
        tag.putInt("ThreatTicks", this.threatTicks);
        tag.putInt("RecentDamageUntil", this.recentDamageUntil);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setShellState(tag.getInt("ShellState"));
        this.shellTimer = tag.getInt("ShellTimer");
        this.threatFreeTicks = tag.getInt("ThreatFreeTicks");
        this.threatTicks = tag.getInt("ThreatTicks");
        this.recentDamageUntil = tag.getInt("RecentDamageUntil");
        this.setNoAi(this.getShellState() != 0);
    }
}
