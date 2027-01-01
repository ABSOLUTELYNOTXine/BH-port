package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import com.absolutelynotxine.boh.entity.ai.AquaticMovementGoals;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.Tags;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public final class DiplocaulusEntity extends PortedFishEntity {
    private static final Item[] FOODS = {
            Items.SLIME_BALL,
            Items.COD,
            Items.SALMON,
            Items.TROPICAL_FISH,
            Items.PUFFERFISH
    };

    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> RESTING =
            net.minecraft.network.syncher.SynchedEntityData.defineId(
                    DiplocaulusEntity.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN
            );

    private int restTicks;
    private int nextRestCheck;
    private Boolean lastWaterState;

    public DiplocaulusEntity(EntityType<? extends DiplocaulusEntity> type, Level level) {
        super(type, level);
        this.setVariant(this.random.nextInt(9));
        this.moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.1F, 0.08F, true);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(RESTING, false);
    }

    public boolean isResting() {
        return this.entityData.get(RESTING);
    }

    private void setResting(boolean resting) {
        this.entityData.set(RESTING, resting);
        if (resting) {
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    @Override
    protected int getVariantCount() {
        return 9;
    }

    @Override
    protected int getSpawnVariant() {
        return this.random.nextInt(9);
    }

    @Override
    protected int getBreedingExperienceReward() {
        return this.random.nextInt(5) + 1;
    }

    @Override
    protected Item[] getAdultBreedingFoods() {
        return FOODS;
    }

    @Override
    protected Item[] getBabyFoods() {
        return FOODS;
    }

    @Override
    protected float getAdultWidth() {
        return 0.82F;
    }

    @Override
    protected float getAdultHeight() {
        return 0.48F;
    }

    @Override
    protected float getBabyScale() {
        return 0.58F;
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        return this.isBaby()
                ? net.minecraft.world.entity.EntityDimensions.scalable(0.48F, 0.30F)
                : net.minecraft.world.entity.EntityDimensions.scalable(0.82F, 0.48F);
    }

    @Override
    public ItemStack getBucketItemStack() {
        return new ItemStack(ModItems.CONTENT_ITEMS.get("diplocaulus_bucket").get());
    }

    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        double scale = this.isBaby() ? this.getBabyRenderScale() : 1.0D;
        double visibleWidth = 4.0D * scale;
        double visibleHeight = 1.5D * scale;
        double visibleOffsetY = 0.25D * scale;
        return net.minecraft.world.phys.AABB.ofSize(
                new Vec3(this.getX(), this.getY() + visibleOffsetY, this.getZ()),
                visibleWidth,
                visibleHeight,
                visibleWidth
        );
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 14.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.18D)
                .add(Attributes.FOLLOW_RANGE, 20.0D);
    }

    @Override
    public void tick() {
        super.tick();
        boolean inWater = this.isInWater();
        if (this.lastWaterState == null || this.lastWaterState != inWater) {
            this.lastWaterState = inWater;
            this.moveControl = inWater
                    ? new SmoothSwimmingMoveControl(this, 85, 10, 0.1F, 0.08F, true)
                    : new com.absolutelynotxine.boh.entity.control.SmoothMoveControl(this, 3.5F);
        }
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
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.45D));
        this.goalSelector.addGoal(2, new TemptGoal(this, 1.15D, Ingredient.of(FOODS), true));
        this.goalSelector.addGoal(4, new RandomStrollGoal(this, 0.85D, 50));
        this.goalSelector.addGoal(6, new MoveToWaterGoal(this));
        this.goalSelector.addGoal(7, new AquaticMovementGoals.RandomSwimGoal(this, 1.0D, 22, 8));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 6.0F, 0.05F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(9, new AquaticMovementGoals.SwimIdleGoal(this, 0.06D, 100));
    }

    @Override
    protected void tickSpeciesBehavior() {
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) {
            movement.setBaseValue(this.isInWater() ? 0.22D : 0.18D);
        }

        if (this.isInLava()) {
            this.hurt(this.damageSources().lava(), 4.0F);
        }
        var biome = this.level().getBiome(this.blockPosition());
        if (biome.is(Tags.Biomes.IS_COLD) || biome.is(Tags.Biomes.IS_SNOWY)) {
            this.hurt(this.damageSources().freeze(), 2.0F);
        }

        if (this.isResting()) {
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            if (this.isInWater() || this.getTarget() != null || --this.restTicks <= 0) {
                this.setResting(false);
            }
            return;
        }

        if (this.tickCount >= this.nextRestCheck) {
            this.nextRestCheck = this.tickCount + 1;
            boolean canRest = !this.isInWater() && this.onGround()
                    && this.getTarget() == null;
            if (canRest && this.random.nextInt(150) == 0) {
                this.restTicks = 300 + this.random.nextInt(401);
                this.setResting(true);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && this.isResting()) {
            this.setResting(false);
            this.restTicks = 0;
        }
        return damaged;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("DiplocaulusResting", this.isResting());
        tag.putInt("DiplocaulusRestTicks", this.restTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.restTicks = Math.max(0, tag.getInt("DiplocaulusRestTicks"));
        this.setResting(tag.getBoolean("DiplocaulusResting"));
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isResting()) {
            this.setDeltaMovement(Vec3.ZERO);
            super.travel(Vec3.ZERO);
            return;
        }
        super.travel(travelVector);
    }

    private static final class MoveToWaterGoal extends Goal {
        private final DiplocaulusEntity fish;
        private BlockPos target;
        private int nextSearchTick;

        private MoveToWaterGoal(DiplocaulusEntity fish) {
            this.fish = fish;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.fish.isResting() || this.fish.isInWater() || this.fish.getTarget() != null
                    || this.fish.tickCount < this.nextSearchTick) {
                return false;
            }
            this.nextSearchTick = this.fish.tickCount + 20;
            this.target = this.findWater();
            return this.target != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.fish.isResting()
                    && !this.fish.isInWater()
                    && this.target != null
                    && this.fish.getNavigation().isInProgress();
        }

        @Override
        public void start() {
            if (this.target != null) {
                this.fish.getNavigation().moveTo(
                        this.target.getX() + 0.5D,
                        this.target.getY() + 0.5D,
                        this.target.getZ() + 0.5D,
                        1.1D
                );
            }
        }

        @Override
        public void stop() {
            this.target = null;
        }

        private BlockPos findWater() {
            BlockPos origin = this.fish.blockPosition();
            for (int radius = 1; radius <= 16; radius++) {
                for (int step = 0; step < 16; step++) {
                    double angle = step * Math.PI / 8.0D;
                    int x = origin.getX() + (int) Math.round(Math.cos(angle) * radius);
                    int z = origin.getZ() + (int) Math.round(Math.sin(angle) * radius);
                    for (int y = 2; y >= -5; y--) {
                        BlockPos candidate = new BlockPos(x, origin.getY() + y, z);
                        if (this.fish.level().getFluidState(candidate).is(FluidTags.WATER)) {
                            return candidate;
                        }
                    }
                }
            }
            return null;
        }
    }
}
