package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;


import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.world.level.Level;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

public final class SlovenicusEntity extends AquaticCreatureEntity {
    private static final int BABY_GROWTH_DURATION_TICKS = 24_000;
    private static final EntityDataAccessor<Integer> COLOR_VARIANT =
            SynchedEntityData.defineId(SlovenicusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BABY_FORM =
            SynchedEntityData.defineId(SlovenicusEntity.class, EntityDataSerializers.BOOLEAN);
    private BlockPos diggingTarget;
    private int diggingTicks;
    private int diggingCooldown;
    private int nextSearch;
    private int nextParentSearch;
    private int babyAgeTicks;
    private int nextWaterSearch;
    private int nextLandSkip;
    private int nextSchoolCheck;
    private Boolean lastWaterMovementState;
    private BlockPos waterTarget;

    public SlovenicusEntity(EntityType<? extends SlovenicusEntity> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            int roll = this.random.nextInt(100);
            this.setVariant(roll < 15 ? 0
                    : roll < 30 ? 1
                    : roll < 45 ? 2
                    : roll < 59 ? 3
                    : roll < 72 ? 4
                    : roll < 86 ? 5 : 6);
            this.setBabyForm(this.random.nextInt(10) == 0);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(COLOR_VARIANT, 0);
        this.entityData.define(BABY_FORM, false);
    }

    public int getVariant() {
        return this.entityData.get(COLOR_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(COLOR_VARIANT, Math.max(0, Math.min(6, variant)));
    }

    public boolean isBabyForm() {
        return this.entityData.get(BABY_FORM);
    }

    public void setBabyForm(boolean baby) {
        if (this.isBabyForm() != baby) {
            this.entityData.set(BABY_FORM, baby);
            this.refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float scale = this.isBabyForm() ? 0.5F : 1.0F;
        return EntityDimensions.scalable(0.4F * scale, 0.8F * scale);
    }

    private void updateMovementMode() {
        boolean inWater = this.isInWater();
        if (this.lastWaterMovementState != null && this.lastWaterMovementState == inWater) {
            return;
        }
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement == null) {
            return;
        }
        this.lastWaterMovementState = inWater;
        movement.setBaseValue(inWater ? 0.1D : 0.2D);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.POTION) && PotionUtils.getPotion(stack) == Potions.WATER) {
            if (!this.level().isClientSide) {
                ItemStack flask = new ItemStack(ModItems.CONTENT_ITEMS.get("slovenicus_frask").get());
                CompoundTag tag = flask.getOrCreateTag();
                tag.putInt("Variant", this.getVariant());
                tag.putFloat("Health", this.getHealth());
                tag.putBoolean("Baby", this.isBabyForm());

                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (!player.getInventory().add(flask)) {
                    player.drop(flask, false);
                }

                this.level().playSound(
                        null,
                        this.blockPosition(),
                        SoundEvents.BUCKET_FILL_FISH,
                        SoundSource.PLAYERS,
                        0.8F,
                        1.0F
                );
                this.discard();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ColorVariant", this.getVariant());
        tag.putBoolean("BabyForm", this.isBabyForm());
        tag.putInt("BabyAgeTicks", this.babyAgeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setVariant(tag.getInt("ColorVariant"));
        this.setBabyForm(tag.getBoolean("BabyForm"));
        this.babyAgeTicks = this.isBabyForm()
                ? Math.max(0, Math.min(BABY_GROWTH_DURATION_TICKS, tag.getInt("BabyAgeTicks")))
                : 0;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        AmphibiousPathNavigation navigation = new AmphibiousPathNavigation(this, level);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new MoveToWaterGoal(this));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 6.0F, 1.5D, 2.0D));
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Axolotl.class, 6.0F, 1.5D, 2.0D));
        this.goalSelector.addGoal(3, new LandRandomStrollGoal(this));
        this.goalSelector.addGoal(3, new LandRandomStrollGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.updateMovementMode();
        if (this.isInWater()) {
            this.updateSchooling();
        } else {
            this.tryLandSkip();
        }
        if (this.isInLava()) {
            this.hurt(this.damageSources().lava(), 4.0F);
        }

        if (this.isBabyForm()) {
            this.babyAgeTicks++;
            if (this.babyAgeTicks >= BABY_GROWTH_DURATION_TICKS) {
                this.setBabyForm(false);
                this.babyAgeTicks = 0;
                this.nextParentSearch = 0;
                this.getNavigation().stop();
            } else {
                if (this.tickCount >= this.nextParentSearch) {
                    this.nextParentSearch = this.tickCount + 40;
                    SlovenicusEntity parent = this.level().getEntitiesOfClass(
                            SlovenicusEntity.class,
                            this.getBoundingBox().inflate(16.0D),
                            other -> other != this && other.isAlive() && !other.isBabyForm()
                    ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);

                    if (parent != null && this.distanceToSqr(parent) > 4.0D) {
                        this.getNavigation().moveTo(parent, 1.1D);
                    } else {
                        this.getNavigation().stop();
                    }
                }
                return;
            }
        }

        if (!this.isInWater() && this.waterTarget != null) {
            return;
        }
        if (this.diggingTarget != null) {
            this.updateDigging();
            return;
        }

        if (this.tickCount < this.nextSearch || this.tickCount < this.diggingCooldown) {
            return;
        }

        this.nextSearch = this.tickCount + 40;
        BlockPos target = this.findDiggingTarget();
        if (target == null) {
            return;
        }

        this.diggingTarget = target;
        this.getNavigation().moveTo(
                target.getX() + 0.5D,
                target.getY() + 1.0D,
                target.getZ() + 0.5D,
                1.25D
        );
    }

    private void updateSchooling() {
        if (this.tickCount < this.nextSchoolCheck) {
            return;
        }
        this.nextSchoolCheck = this.tickCount + 10;
        if (this.random.nextFloat() < 0.1F) {
            return;
        }

        List<SlovenicusEntity> school = this.level().getEntitiesOfClass(
                SlovenicusEntity.class,
                this.getBoundingBox().inflate(3.0D, 4.0D, 3.0D),
                fish -> fish != this && fish.isAlive() && fish.isInWater()
        ).stream().limit(7).toList();
        if (school.size() < 3) {
            return;
        }

        Vec3 center = Vec3.ZERO;
        Vec3 separation = Vec3.ZERO;
        for (SlovenicusEntity fish : school) {
            center = center.add(fish.position());
            Vec3 offset = this.position().subtract(fish.position());
            double distanceSqr = offset.lengthSqr();
            if (distanceSqr > 1.0E-5D && distanceSqr < 0.0225D) {
                separation = separation.add(offset.scale(1.0D / distanceSqr));
            }
        }
        center = center.scale(1.0D / school.size());
        Vec3 cohesion = center.subtract(this.position());
        Vec3 impulse = Vec3.ZERO;
        if (cohesion.lengthSqr() > 2.25D) {
            impulse = impulse.add(cohesion.normalize().scale(0.012D * 2.25D));
        }
        if (separation.lengthSqr() > 1.0E-5D) {
            impulse = impulse.add(separation.normalize().scale(0.015D * 0.65D));
        }

        Vec3 velocity = this.getDeltaMovement();
        double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        if (horizontalSpeed > 1.0E-4D) {
            BlockPos ahead = BlockPos.containing(
                    this.getX() + velocity.x / horizontalSpeed,
                    this.getY(),
                    this.getZ() + velocity.z / horizontalSpeed
            );
            if (!this.level().getBlockState(ahead).getCollisionShape(this.level(), ahead).isEmpty()) {
                Vec3 away = new Vec3(
                        this.getX() - ahead.getX() - 0.5D,
                        0.0D,
                        this.getZ() - ahead.getZ() - 0.5D
                );
                if (away.lengthSqr() > 1.0E-5D) {
                    impulse = impulse.add(away.normalize().scale(0.01D * 0.75D));
                }
            }
        }

        if (impulse.lengthSqr() > 0.0D) {
            this.setDeltaMovement(this.getDeltaMovement().add(impulse));
            this.hasImpulse = true;
        }
    }

    private BlockPos findWaterTarget() {
        BlockPos origin = this.blockPosition();
        for (int radius = 1; radius <= 16; radius++) {
            for (int step = 0; step < 16; step++) {
                double angle = step * (Math.PI / 8.0D);
                int x = (int) Math.floor(this.getX() + Math.cos(angle) * radius);
                int z = (int) Math.floor(this.getZ() + Math.sin(angle) * radius);
                for (int dy = 8; dy >= -8; dy--) {
                    BlockPos water = new BlockPos(x, origin.getY() + dy, z);
                    if (this.level().getFluidState(water).is(FluidTags.WATER)
                            && this.level().getBlockState(water.above()).isAir()) {
                        return water;
                    }
                }
            }
        }
        return null;
    }

    private void tryLandSkip() {
        if (this.isInWater() || !this.onGround() || this.waterTarget == null
                || this.tickCount < this.nextLandSkip
                || this.distanceToSqr(Vec3.atCenterOf(this.waterTarget)) <= 4.0D) {
            return;
        }
        this.nextLandSkip = this.tickCount + 10;
        double dx = this.waterTarget.getX() + 0.5D - this.getX();
        double dz = this.waterTarget.getZ() + 0.5D - this.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-5D) {
            return;
        }
        this.setDeltaMovement(dx / length * 0.16D, 0.4D, dz / length * 0.16D);
        this.hasImpulse = true;
    }

    private static final class MoveToWaterGoal extends Goal {
        private final SlovenicusEntity fish;
        private int nextRepath;

        private MoveToWaterGoal(SlovenicusEntity fish) {
            this.fish = fish;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.fish.isInWater() || this.fish.tickCount < this.fish.nextWaterSearch) {
                return false;
            }
            this.fish.nextWaterSearch = this.fish.tickCount + 20;
            this.fish.waterTarget = this.fish.findWaterTarget();
            return this.fish.waterTarget != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.fish.isInWater() && this.fish.waterTarget != null;
        }

        @Override
        public void start() {
            this.nextRepath = 0;
        }

        @Override
        public void tick() {
            if (this.fish.isInWater()) {
                return;
            }
            if (this.fish.waterTarget == null || this.fish.tickCount >= this.nextRepath) {
                this.nextRepath = this.fish.tickCount + 20;
                BlockPos updatedTarget = this.fish.findWaterTarget();
                if (updatedTarget != null) {
                    this.fish.waterTarget = updatedTarget;
                }
            }
            if (this.fish.waterTarget != null && (this.fish.getNavigation().isDone()
                    || this.fish.tickCount % 10 == 0)) {
                this.fish.getNavigation().moveTo(
                        this.fish.waterTarget.getX() + 0.5D,
                        this.fish.waterTarget.getY() + 0.5D,
                        this.fish.waterTarget.getZ() + 0.5D,
                        1.0D
                );
            }
        }

        @Override
        public void stop() {
            this.fish.waterTarget = null;
            this.fish.getNavigation().stop();
        }
    }

    private static final class LandRandomStrollGoal extends RandomStrollGoal {
        private final SlovenicusEntity fish;

        private LandRandomStrollGoal(SlovenicusEntity fish) {
            super(fish, 1.0D);
            this.fish = fish;
        }

        @Override
        public boolean canUse() {
            return !this.fish.isInWater() && this.fish.waterTarget == null && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !this.fish.isInWater() && this.fish.waterTarget == null && super.canContinueToUse();
        }
    }

    private BlockPos findDiggingTarget() {
        BlockPos origin = this.blockPosition();
        for (int radius = 2; radius <= 10; radius += 2) {
            for (int x = -radius; x <= radius; x += 2) {
                for (int z = -radius; z <= radius; z += 2) {
                    for (int y = -3; y <= 3; y++) {
                        BlockPos pos = origin.offset(x, y, z);
                        if (!this.isDiggable(pos)) {
                            continue;
                        }
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    private boolean isDiggable(BlockPos pos) {
        boolean block = this.level().getBlockState(pos).is(Blocks.SAND)
                || this.level().getBlockState(pos).is(Blocks.GRAVEL)
                || this.level().getBlockState(pos).is(Blocks.CLAY);
        var above = this.level().getBlockState(pos.above());
        return block && (above.isAir() || above.getFluidState().is(net.minecraft.tags.FluidTags.WATER));
    }

    private void updateDigging() {
        BlockPos target = this.diggingTarget;
        if (target == null || !this.isDiggable(target)) {
            this.finishDigging();
            return;
        }

        double distance = this.distanceToSqr(Vec3.atCenterOf(target.above()));
        if (distance > 9.0D) {
            this.getNavigation().moveTo(
                    target.getX() + 0.5D,
                    target.getY() + 1.0D,
                    target.getZ() + 0.5D,
                    1.25D
            );
            return;
        }

        this.getNavigation().stop();
        this.diggingTicks++;
        if (this.diggingTicks == 10) {
            ItemStack loot = new ItemStack(this.random.nextBoolean() ? Items.STICK : Items.GOLD_NUGGET);
            ItemEntity item = new ItemEntity(
                    this.level(),
                    target.getX() + 0.5D,
                    target.getY() + 1.1D,
                    target.getZ() + 0.5D,
                    loot
            );
            this.level().addFreshEntity(item);
        }

        if (this.diggingTicks >= 30) {
            this.finishDigging();
        }
    }

    private void finishDigging() {
        this.diggingTarget = null;
        this.diggingTicks = 0;
        this.diggingCooldown = this.tickCount + 200 + this.random.nextInt(201);
        this.getNavigation().stop();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        if (this.isPersistenceRequired()) {
            return false;
        }
        if (distanceToClosestPlayer > 40.0D) {
            return true;
        }
        return distanceToClosestPlayer > 32.0D && this.random.nextInt(800) == 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.1D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }
}
