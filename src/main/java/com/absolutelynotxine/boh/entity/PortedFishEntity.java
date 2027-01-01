package com.absolutelynotxine.boh.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;

import java.util.EnumSet;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.Level;

public abstract class PortedFishEntity extends AquaticCreatureEntity {
    private static final int BABY_GROWTH_TICKS = 1_200;
    private static final EntityDataAccessor<Boolean> BABY_FORM =
            SynchedEntityData.defineId(PortedFishEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> COLOR_VARIANT =
            SynchedEntityData.defineId(PortedFishEntity.class, EntityDataSerializers.INT);

    private int babyAgeTicks;
    private int loveTicks;
    private int breedingCooldownTicks;
    private int nextMateSearchTick;

    protected PortedFishEntity(EntityType<? extends Cod> type, Level level) {
        super(type, level);
    }

    protected int getMateGoalPriority() {
        return 3;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(this.getMateGoalPriority(), new MateGoal(this));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BABY_FORM, false);
        this.entityData.define(COLOR_VARIANT, 0);
    }

    public final boolean isBaby() {
        return this.entityData.get(BABY_FORM);
    }

    protected final void setBabyForm(boolean baby) {
        if (this.isBaby() == baby) {
            return;
        }
        this.entityData.set(BABY_FORM, baby);
        if (!baby) {
            this.babyAgeTicks = 0;
        }
        this.refreshDimensions();
    }

    public final int getVariant() {
        return this.entityData.get(COLOR_VARIANT);
    }

    public final void setVariant(int variant) {
        this.entityData.set(COLOR_VARIANT, Math.max(0, Math.min(this.getVariantCount() - 1, variant)));
    }

    public final float getBabyRenderScale() {
        return this.getBabyScale();
    }

    protected abstract int getVariantCount();

    protected abstract int getSpawnVariant();

    protected abstract Item[] getAdultBreedingFoods();

    protected abstract Item[] getBabyFoods();

    protected abstract float getAdultWidth();

    protected abstract float getAdultHeight();

    protected int getBreedingExperienceReward() {
        return 0;
    }

    protected float getBabyScale() {
        return 0.5F;
    }

    protected int getBabyGrowthPerFeed() {
        return 120;
    }

    protected void tickSpeciesBehavior() {
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float scale = this.isBaby() ? this.getBabyScale() : 1.0F;
        return EntityDimensions.scalable(this.getAdultWidth() * scale, this.getAdultHeight() * scale);
    }

    @Override
    public int getExperienceReward() {
        return this.getLastHurtByMob() instanceof Player
                ? this.random.nextInt(3) + 1
                : 0;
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
        this.setVariant(this.getSpawnVariant());
        if (reason != MobSpawnType.BREEDING && this.random.nextInt(100) < 8) {
            this.setBabyForm(true);
            this.babyAgeTicks = BABY_GROWTH_TICKS;
        }
        return result;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (stack.is(net.minecraft.world.item.Items.WATER_BUCKET)) {
            return super.mobInteract(player, hand);
        }

        if (this.isBaby() && this.matchesAny(stack, this.getBabyFoods())) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                this.babyAgeTicks = Math.max(0, this.babyAgeTicks - this.getBabyGrowthPerFeed());
                if (this.babyAgeTicks == 0) {
                    this.setBabyForm(false);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (!this.isBaby() && this.breedingCooldownTicks == 0
                && this.matchesAny(stack, this.getAdultBreedingFoods())) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                this.loveTicks = 600;
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.tickBabyGrowth();
        this.tickBreeding();
        this.tickSpeciesBehavior();
    }

    private void tickBabyGrowth() {
        if (!this.isBaby()) {
            this.babyAgeTicks = 0;
            return;
        }
        if (this.babyAgeTicks <= 0) {
            this.babyAgeTicks = BABY_GROWTH_TICKS;
        }
        this.babyAgeTicks--;
        if (this.babyAgeTicks == 0) {
            this.setBabyForm(false);
        }
    }

    private void tickBreeding() {
        if (this.breedingCooldownTicks > 0) {
            this.breedingCooldownTicks--;
        }
        if (this.loveTicks > 0) {
            this.loveTicks--;
        }
        if (this.isBaby() || this.loveTicks <= 0 || this.breedingCooldownTicks > 0
                || this.tickCount < this.nextMateSearchTick) {
            return;
        }
        this.nextMateSearchTick = this.tickCount + 20;

        PortedFishEntity partner = this.level().getEntitiesOfClass(
                PortedFishEntity.class,
                this.getBoundingBox().inflate(6.0D),
                other -> other != this
                        && other.isAlive()
                        && other.getType() == this.getType()
                        && !other.isBaby()
                        && other.loveTicks > 0
                        && other.breedingCooldownTicks == 0
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);

        if (partner == null) {
            return;
        }

        Entity created = this.getType().create(this.level());
        if (!(created instanceof PortedFishEntity baby)) {
            return;
        }

        double x = (this.getX() + partner.getX()) * 0.5D;
        double y = Math.min(this.getY(), partner.getY());
        double z = (this.getZ() + partner.getZ()) * 0.5D;
        baby.setBabyForm(true);
        baby.babyAgeTicks = BABY_GROWTH_TICKS;
        baby.setVariant(baby.getSpawnVariant());
        baby.moveTo(x, y, z, this.random.nextFloat() * 360.0F, 0.0F);
        if (this.level() instanceof ServerLevel serverLevel && this.level().addFreshEntity(baby)) {
            int experience = this.getBreedingExperienceReward();
            if (experience > 0) {
                net.minecraft.world.entity.ExperienceOrb.award(
                        serverLevel,
                        baby.position(),
                        experience
                );
            }
        }

        this.loveTicks = 0;
        partner.loveTicks = 0;
        this.breedingCooldownTicks = 6_000;
        partner.breedingCooldownTicks = 6_000;
    }

    private boolean matchesAny(ItemStack stack, Item[] items) {
        for (Item item : items) {
            if (stack.is(item)) {
                return true;
            }
        }
        return false;
    }


    private static final class MateGoal extends Goal {
        private final PortedFishEntity fish;
        private PortedFishEntity partner;
        private int nextSearchTick;

        private MateGoal(PortedFishEntity fish) {
            this.fish = fish;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.fish.isBaby() || this.fish.loveTicks <= 0
                    || this.fish.tickCount < this.nextSearchTick) {
                return false;
            }
            this.nextSearchTick = this.fish.tickCount + 20;
            this.partner = this.fish.level().getEntitiesOfClass(
                    PortedFishEntity.class,
                    this.fish.getBoundingBox().inflate(8.0D, 4.0D, 8.0D),
                    other -> other != this.fish
                            && other.isAlive()
                            && other.getType() == this.fish.getType()
                            && !other.isBaby()
                            && other.loveTicks > 0
                            && other.breedingCooldownTicks == 0
            ).stream().min(java.util.Comparator.comparingDouble(this.fish::distanceToSqr)).orElse(null);
            return this.partner != null && this.fish.distanceToSqr(this.partner) > 9.0D;
        }

        @Override
        public boolean canContinueToUse() {
            return this.partner != null
                    && this.partner.isAlive()
                    && this.partner.loveTicks > 0
                    && this.fish.loveTicks > 0
                    && !this.fish.isBaby()
                    && !this.partner.isBaby()
                    && this.fish.distanceToSqr(this.partner) > 4.0D
                    && this.fish.distanceToSqr(this.partner) < 144.0D;
        }

        @Override
        public void start() {
            if (this.partner != null) {
                this.fish.getNavigation().moveTo(this.partner, 1.0D);
            }
        }

        @Override
        public void tick() {
            if (this.partner != null && this.fish.distanceToSqr(this.partner) > 6.25D) {
                this.fish.getNavigation().moveTo(this.partner, 1.0D);
            } else {
                this.fish.getNavigation().stop();
            }
        }

        @Override
        public void stop() {
            this.partner = null;
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("PortedBaby", this.isBaby());
        tag.putInt("PortedBabyAge", this.babyAgeTicks);
        tag.putInt("PortedVariant", this.getVariant());
        tag.putInt("PortedLoveTicks", this.loveTicks);
        tag.putInt("PortedBreedCooldown", this.breedingCooldownTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(COLOR_VARIANT, Math.max(0,
                Math.min(this.getVariantCount() - 1, tag.getInt("PortedVariant"))));
        this.entityData.set(BABY_FORM, tag.getBoolean("PortedBaby"));
        this.babyAgeTicks = this.isBaby()
                ? Math.max(0, Math.min(BABY_GROWTH_TICKS, tag.getInt("PortedBabyAge")))
                : 0;
        this.loveTicks = Math.max(0, tag.getInt("PortedLoveTicks"));
        this.breedingCooldownTicks = Math.max(0, tag.getInt("PortedBreedCooldown"));
        this.refreshDimensions();
    }
}
