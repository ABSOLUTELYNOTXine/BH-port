package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModEntityTypes;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;

public final class ArchelonEntity extends Turtle {
    private static final EntityDataAccessor<Integer> COLOR_VARIANT =
            SynchedEntityData.defineId(ArchelonEntity.class, EntityDataSerializers.INT);
    private boolean babyStateInitialized;
    private boolean wasBaby;

    public ArchelonEntity(EntityType<? extends Turtle> type, Level level) {
        super(type, level);
        this.setColorVariant(this.random.nextInt(2));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(COLOR_VARIANT, 0);
    }

    public int getColorVariant() {
        return this.entityData.get(COLOR_VARIANT);
    }

    public void setColorVariant(int variant) {
        this.entityData.set(COLOR_VARIANT, Math.max(0, Math.min(1, variant)));
    }

    @Override
    protected ResourceLocation getDefaultLootTable() {
        String table = this.getColorVariant() == 1
                ? "entities/archelon_red"
                : "entities/archelon_blue";
        return ResourceLocation.fromNamespaceAndPath("boh", table);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (!this.babyStateInitialized) {
            this.wasBaby = this.isBaby();
            this.babyStateInitialized = true;
            return;
        }

        if (this.wasBaby && !this.isBaby()) {
            String scaleId = this.getColorVariant() == 1
                    ? "archelon_scale_red"
                    : "archelon_scale_blue";
            this.spawnAtLocation(new ItemStack(
                    ModItems.CONTENT_ITEMS.get(scaleId).get(),
                    this.random.nextInt(2) + 1
            ));
        }
        this.wasBaby = this.isBaby();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.1D));
        this.goalSelector.addGoal(2, new BreedGoal(this, 1.0D));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.1D, Ingredient.of(Items.KELP), false));
        this.goalSelector.addGoal(4, new FollowParentGoal(this, 1.0D));
        this.goalSelector.addGoal(5, new ReturnToWaterGoal(this));
        this.goalSelector.addGoal(6, new RandomSwimmingGoal(this, 0.9D, 40));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.KELP);
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return ModEntityTypes.ARCHELON.get().create(level);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ColorVariant", this.getColorVariant());
        tag.putBoolean("ArchelonBabyStateInitialized", this.babyStateInitialized);
        tag.putBoolean("ArchelonWasBaby", this.wasBaby);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setColorVariant(tag.getInt("ColorVariant"));
        this.babyStateInitialized = tag.getBoolean("ArchelonBabyStateInitialized");
        this.wasBaby = tag.getBoolean("ArchelonWasBaby");
        if (!this.babyStateInitialized) {
            this.wasBaby = this.isBaby();
            this.babyStateInitialized = true;
        }
    }

    public static boolean checkSpawnRules(
            EntityType<? extends ArchelonEntity> type,
            net.minecraft.world.level.ServerLevelAccessor level,
            net.minecraft.world.entity.MobSpawnType reason,
            BlockPos pos,
            net.minecraft.util.RandomSource random
    ) {
        if (!level.getBlockState(pos.below()).is(Blocks.SAND)) {
            return false;
        }

        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                BlockPos nearby = pos.offset(x, 0, z);
                if (level.getFluidState(nearby).is(FluidTags.WATER)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 80.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.1D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    private static final class ReturnToWaterGoal extends MoveToBlockGoal {
        private final ArchelonEntity archelon;

        private ReturnToWaterGoal(ArchelonEntity archelon) {
            super(archelon, 1.0D, 24, 8);
            this.archelon = archelon;
        }

        @Override
        public boolean canUse() {
            return !this.archelon.isInWater() && super.canUse();
        }

        @Override
        protected boolean isValidTarget(LevelReader level, BlockPos pos) {
            return level.getFluidState(pos).is(FluidTags.WATER);
        }
    }
}
