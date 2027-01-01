package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModEntityTypes;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import com.absolutelynotxine.boh.registry.ModBlocks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.BiomeTags;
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
    private static final int BABY_GROWTH_TICKS = 24_000;
    private static final EntityDataAccessor<Integer> COLOR_VARIANT =
            SynchedEntityData.defineId(ArchelonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PREGNANT =
            SynchedEntityData.defineId(ArchelonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LAYING_EGG =
            SynchedEntityData.defineId(ArchelonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> EXTRA_ANIMATION =
            SynchedEntityData.defineId(ArchelonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EXTRA_ANIMATION_START =
            SynchedEntityData.defineId(ArchelonEntity.class, EntityDataSerializers.INT);
    private boolean babyStateInitialized;
    private boolean wasBaby;
    private Boolean lastBabyCombatState;
    private int nextExtraAnimationTick;

    public ArchelonEntity(EntityType<? extends Turtle> type, Level level) {
        super(type, level);
        this.setColorVariant(this.random.nextInt(2));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(COLOR_VARIANT, 0);
        this.entityData.define(PREGNANT, false);
        this.entityData.define(LAYING_EGG, false);
        this.entityData.define(EXTRA_ANIMATION, 0);
        this.entityData.define(EXTRA_ANIMATION_START, 0);
    }

    public int getColorVariant() {
        return this.entityData.get(COLOR_VARIANT);
    }

    public void setColorVariant(int variant) {
        this.entityData.set(COLOR_VARIANT, Math.max(0, Math.min(1, variant)));
    }

    public boolean isPregnant() {
        return this.entityData.get(PREGNANT);
    }

    public void setPregnant(boolean pregnant) {
        this.entityData.set(PREGNANT, pregnant);
        if (!pregnant) {
            this.setLayingEgg(false);
        }
    }

    public boolean isLayingEggNow() {
        return this.entityData.get(LAYING_EGG);
    }

    public int getExtraAnimation() {
        return this.entityData.get(EXTRA_ANIMATION);
    }

    public float getExtraAnimationSeconds(float partialTick) {
        return Math.max(0.0F,
                (this.tickCount + partialTick - this.entityData.get(EXTRA_ANIMATION_START)) / 20.0F);
    }

    private void updateExtraAnimation() {
        int active = this.getExtraAnimation();
        if (active != 0) {
            int duration = active == 1 ? 15 : 55;
            if (this.tickCount - this.entityData.get(EXTRA_ANIMATION_START) >= duration) {
                this.entityData.set(EXTRA_ANIMATION, 0);
                this.nextExtraAnimationTick = this.tickCount
                        + (active == 1 ? 300 + this.random.nextInt(501) : 160 + this.random.nextInt(341));
            }
            return;
        }

        if (!this.getPassengers().isEmpty() || this.tickCount < this.nextExtraAnimationTick
                || this.random.nextFloat() >= 0.0035F) {
            return;
        }

        boolean stationary = this.getDeltaMovement().horizontalDistanceSqr() < 0.0004D;
        int selected = stationary && this.random.nextBoolean() ? 2 : 1;
        this.entityData.set(EXTRA_ANIMATION_START, this.tickCount);
        this.entityData.set(EXTRA_ANIMATION, selected);
    }

    private void setLayingEgg(boolean laying) {
        this.entityData.set(LAYING_EGG, laying);
    }

    public void initializeHatchling() {
        this.setColorVariant(this.random.nextInt(2));
        this.setAge(-BABY_GROWTH_TICKS);
        this.refreshDimensions();
        this.wasBaby = true;
        this.babyStateInitialized = true;
        this.lastBabyCombatState = null;
        this.updateAgeCombatState();
    }

    private void updateAgeCombatState() {
        boolean baby = this.isBaby();
        if (this.lastBabyCombatState != null && this.lastBabyCombatState == baby) {
            return;
        }
        var attack = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack == null) {
            return;
        }
        this.lastBabyCombatState = baby;
        attack.setBaseValue(baby ? 1.0D : 5.0D);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.5F, 0.4F)
                : EntityDimensions.scalable(2.6F, 1.6F);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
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

        this.updateAgeCombatState();
        this.updateExtraAnimation();
        if (!this.babyStateInitialized) {
            this.wasBaby = this.isBaby();
            this.babyStateInitialized = true;
        } else if (this.wasBaby && !this.isBaby()) {
            this.refreshDimensions();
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
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType reason,
            SpawnGroupData spawnData,
            CompoundTag tag
    ) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData, tag);
        this.setColorVariant(this.random.nextInt(2));
        if (reason != MobSpawnType.BREEDING && this.random.nextFloat() < 0.05F) {
            this.setAge(-BABY_GROWTH_TICKS);
            this.refreshDimensions();
            this.wasBaby = true;
            this.babyStateInitialized = true;
        }
        this.updateAgeCombatState();
        return data;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(0, new ArchelonLayEggGoal(this));
        this.goalSelector.addGoal(1, new BabyPanicGoal(this, 1.0D));
        this.goalSelector.addGoal(2, new ArchelonMeleeAttackGoal(this));
        this.goalSelector.addGoal(3, new ArchelonBreedGoal(this));
        this.goalSelector.addGoal(4, new TemptGoal(this, 1.2D, Ingredient.of(Items.KELP), false));
        this.goalSelector.addGoal(5, new ReturnToWaterGoal(this));
        this.goalSelector.addGoal(6, new FollowParentGoal(this, 1.0D));
        this.goalSelector.addGoal(7, new RandomSwimmingGoal(this, 1.0D, 60));
        this.goalSelector.addGoal(8, new RandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0F, 0.02F));
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new AdultHurtByTargetGoal(this));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.KELP);
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        if (partner instanceof ArchelonEntity && !this.isBaby()) {
            this.setPregnant(true);
        }
        return null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ColorVariant", this.getColorVariant());
        tag.putBoolean("ArchelonPregnant", this.isPregnant());
        tag.putBoolean("ArchelonBabyStateInitialized", this.babyStateInitialized);
        tag.putBoolean("ArchelonWasBaby", this.wasBaby);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setColorVariant(tag.getInt("ColorVariant"));
        this.setPregnant(tag.getBoolean("ArchelonPregnant"));
        this.entityData.set(EXTRA_ANIMATION, 0);
        this.babyStateInitialized = tag.getBoolean("ArchelonBabyStateInitialized");
        this.wasBaby = tag.getBoolean("ArchelonWasBaby");
        if (!this.babyStateInitialized) {
            this.wasBaby = this.isBaby();
            this.babyStateInitialized = true;
        }
        this.lastBabyCombatState = null;
        this.updateAgeCombatState();
        this.refreshDimensions();
    }

    public static boolean checkSpawnRules(
            EntityType<? extends ArchelonEntity> type,
            net.minecraft.world.level.ServerLevelAccessor level,
            net.minecraft.world.entity.MobSpawnType reason,
            BlockPos pos,
            net.minecraft.util.RandomSource random
    ) {
        if (!Mob.checkMobSpawnRules(type, level, reason, pos, random)) {
            return false;
        }
        if (reason != MobSpawnType.NATURAL) {
            return true;
        }

        var world = level.getLevel();
        var biome = level.getBiome(pos);
        var biomeId = world.registryAccess().registryOrThrow(Registries.BIOME).getKey(biome.value());
        boolean oceanBiome = biome.is(BiomeTags.IS_OCEAN)
                && biomeId != null
                && switch (biomeId.getPath()) {
                    case "warm_ocean", "lukewarm_ocean", "deep_lukewarm_ocean", "ocean", "deep_ocean" -> true;
                    default -> false;
                };
        boolean underwater = oceanBiome
                && pos.getY() >= -64 && pos.getY() <= 62
                && level.getFluidState(pos).is(FluidTags.WATER);

        boolean beach = biome.is(BiomeTags.IS_BEACH)
                && level.getBlockState(pos.below()).is(Blocks.SAND)
                && world.getHeight(
                        net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        pos.getX(),
                        pos.getZ()
                ) == pos.getY();

        if (!underwater && !beach) {
            return false;
        }

        AABB densityArea = new AABB(pos).inflate(16.0D, 8.0D, 16.0D);
        return world.getEntitiesOfClass(ArchelonEntity.class, densityArea).size() < 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 80.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.1D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    private static final class AdultHurtByTargetGoal extends HurtByTargetGoal {
        private final ArchelonEntity archelon;

        private AdultHurtByTargetGoal(ArchelonEntity archelon) {
            super(archelon);
            this.archelon = archelon;
        }

        @Override
        public boolean canUse() {
            return !this.archelon.isBaby() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !this.archelon.isBaby() && super.canContinueToUse();
        }
    }

    private static final class ArchelonMeleeAttackGoal extends MeleeAttackGoal {
        private final ArchelonEntity archelon;

        private ArchelonMeleeAttackGoal(ArchelonEntity archelon) {
            super(archelon, 1.0D, true);
            this.archelon = archelon;
        }

        @Override
        public boolean canUse() {
            return !this.archelon.isBaby() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !this.archelon.isBaby() && super.canContinueToUse();
        }
    }

    private static final class BabyPanicGoal extends PanicGoal {
        private final ArchelonEntity archelon;

        private BabyPanicGoal(ArchelonEntity archelon, double speed) {
            super(archelon, speed);
            this.archelon = archelon;
        }

        @Override
        public boolean canUse() {
            return this.archelon.isBaby() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return this.archelon.isBaby() && super.canContinueToUse();
        }
    }

    private static final class ArchelonBreedGoal extends BreedGoal {
        private final ArchelonEntity archelon;

        private ArchelonBreedGoal(ArchelonEntity archelon) {
            super(archelon, 1.0D);
            this.archelon = archelon;
        }

        @Override
        public boolean canUse() {
            return !this.archelon.isPregnant() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !this.archelon.isPregnant() && super.canContinueToUse();
        }
    }

    private static final class ArchelonLayEggGoal extends MoveToBlockGoal {
        private final ArchelonEntity archelon;
        private int layingTicks;

        private ArchelonLayEggGoal(ArchelonEntity archelon) {
            super(archelon, 1.0D, 32, 8);
            this.archelon = archelon;
        }

        @Override
        public boolean canUse() {
            return this.archelon.isPregnant() && !this.archelon.isBaby()
                    && !this.archelon.isInWater() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return this.archelon.isPregnant() && !this.archelon.isInWater()
                    && super.canContinueToUse();
        }

        @Override
        public void start() {
            super.start();
            this.layingTicks = 0;
        }

        @Override
        public void tick() {
            super.tick();
            if (!this.isReachedTarget()) {
                this.archelon.setLayingEgg(false);
                this.layingTicks = 0;
                return;
            }

            this.archelon.getNavigation().stop();
            this.archelon.setLayingEgg(true);
            this.layingTicks++;
            if (this.layingTicks < 100) {
                return;
            }

            BlockPos eggPos = this.blockPos.above();
            if (!this.archelon.level().isEmptyBlock(eggPos)) {
                this.layingTicks = 0;
                return;
            }

            this.archelon.level().setBlock(
                    eggPos,
                    ModBlocks.BLOCKS_BY_ID.get("archelon_egg").get().defaultBlockState(),
                    3
            );
            this.archelon.setPregnant(false);
            this.archelon.setLayingEgg(false);
            this.archelon.getNavigation().stop();
        }

        @Override
        public void stop() {
            super.stop();
            this.archelon.setLayingEgg(false);
            this.layingTicks = 0;
        }

        @Override
        protected boolean isValidTarget(LevelReader level, BlockPos pos) {
            return level.getBlockState(pos).is(Blocks.SAND)
                    && level.getBlockState(pos.above()).isAir();
        }
    }

    private static final class ReturnToWaterGoal extends MoveToBlockGoal {
        private final ArchelonEntity archelon;

        private ReturnToWaterGoal(ArchelonEntity archelon) {
            super(archelon, 1.0D, 32, 16);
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
