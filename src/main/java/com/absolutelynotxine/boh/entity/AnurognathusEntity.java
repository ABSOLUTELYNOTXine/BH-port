package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class AnurognathusEntity extends FlyingCreatureEntity {
    private static final EntityDataAccessor<Boolean> EATING =
            SynchedEntityData.defineId(AnurognathusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> RESTING =
            SynchedEntityData.defineId(AnurognathusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HANGING =
            SynchedEntityData.defineId(AnurognathusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CLIMBING =
            SynchedEntityData.defineId(AnurognathusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int BABY_GROWTH_TICKS = 24_000;
    private static final int DAY_REST_SEARCH_INTERVAL = 40;
    private static final int FLOWER_SEARCH_INTERVAL = 200;
    private static final int FLOWER_FEED_TICKS = 40;
    private static final float FLOWER_SPREAD_CHANCE = 0.15F;

    private BlockPos restingPosition;
    private BlockPos feedingFlower;
    private BlockPos climbingTrunk;
    private double climbingX;
    private double climbingZ;
    private double climbingTopY;
    private boolean climbStarted;
    private int nextPerchSearch;
    private int nextFlowerSearch;
    private int nextFlightTarget;
    private int feedingTicks;
    private Boolean lastBabyMovementState;
    private int nextFruitSearch;
    private int eatingTicks;
    private ItemEntity fruitTarget;
    private boolean noAiBeforeEating;

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(EATING, false);
        this.entityData.define(RESTING, false);
        this.entityData.define(HANGING, false);
        this.entityData.define(CLIMBING, false);
    }

    public boolean isEating() {
        return this.entityData.get(EATING);
    }

    public boolean isSleeping() {
        return this.entityData.get(RESTING);
    }

    public boolean isHanging() {
        return this.entityData.get(HANGING);
    }

    public boolean isClimbing() {
        return this.entityData.get(CLIMBING);
    }

    private void setClimbing(boolean climbing) {
        this.entityData.set(CLIMBING, climbing);
    }

    private void setResting(boolean resting) {
        this.entityData.set(RESTING, resting);
    }

    private void setHanging(boolean hanging) {
        this.entityData.set(HANGING, hanging);
    }

    private void setEating(boolean eating) {
        this.entityData.set(EATING, eating);
    }

    public AnurognathusEntity(EntityType<? extends AnurognathusEntity> type, Level level) {
        super(type, level);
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
        if (reason == MobSpawnType.NATURAL && this.random.nextInt(100) >= 8) {
            this.setAge(0);
        } else if (reason == MobSpawnType.NATURAL) {
            this.setAge(-BABY_GROWTH_TICKS);
        }
        this.updateAgeMovement();
        return result;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.3F, 0.3F)
                : EntityDimensions.scalable(0.5F, 0.5F);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    private void updateAgeMovement() {
        boolean baby = this.isBaby();
        if (this.lastBabyMovementState != null && this.lastBabyMovementState == baby) {
            return;
        }
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) {
            movement.setBaseValue(baby ? 0.22D : 0.3D);
            this.lastBabyMovementState = baby;
        }
    }

    public static AttributeSupplier.Builder createAttributes(double maxHealth) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, maxHealth)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.FLYING_SPEED, 0.6D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.updateAgeMovement();
        if (this.isEating()) {
            this.tickFruitEating();
            return;
        }
        this.tickFruitPickup();
        long dayTime = this.level().getDayTime() % 24000L;
        boolean night = dayTime >= 13000L && dayTime < 23000L;

        if (this.isInWater()) {
            this.wakeFromRest();
            this.feedingFlower = null;
            this.feedingTicks = 0;
            this.setNoGravity(false);
            this.setDeltaMovement(this.getDeltaMovement().add(0.0D, 0.08D, 0.0D));
            return;
        }

        this.setNoGravity(true);

        if (this.climbingTrunk != null) {
            if (night) {
                this.cancelClimbingRoute();
            } else {
                this.tickClimbingRoute();
                return;
            }
        }

        if (night) {
            this.wakeForNight();
            this.tickFlowerFeeding();
            if (this.feedingTicks > 0) {
                return;
            }
            if (this.feedingFlower != null) {
                this.moveTowardFlower();
                return;
            }
            if (this.tickCount >= this.nextFlightTarget) {
                this.nextFlightTarget = this.tickCount + 40 + this.random.nextInt(40);
                this.moveToOpenAirTarget();
            }
            return;
        }

        this.feedingFlower = null;
        this.feedingTicks = 0;
        if (this.restingPosition != null) {
            if (this.isRestingStructure(this.restingPosition)) {
                this.holdPosition();
                return;
            }
            this.wakeFromRest();
        }

        if (this.tickCount >= this.nextPerchSearch) {
            this.nextPerchSearch = this.tickCount + DAY_REST_SEARCH_INTERVAL;
            ClimbRoute route = this.findNearbyClimbRoute();
            if (route != null) {
                this.beginClimbingRoute(route);
                this.tickClimbingRoute();
                return;
            }
            BlockPos canopy = this.findCanopyPosition();
            if (canopy != null) {
                this.getNavigation().moveTo(
                        canopy.getX() + 0.5D,
                        canopy.getY() + 0.15D,
                        canopy.getZ() + 0.5D,
                        1.0D
                );
            } else {
                Vec3 ceiling = this.findCeilingPosition();
                if (ceiling != null) {
                    this.getNavigation().moveTo(ceiling.x, ceiling.y, ceiling.z, 1.0D);
                }
            }
        }

        if (this.getNavigation().isDone()) {
            BlockPos leaf = this.findLeafAt(this.blockPosition().above());
            if (leaf != null && this.distanceToSqr(Vec3.atCenterOf(leaf.below())) < 1.2D) {
                this.restingPosition = leaf;
                this.setResting(true);
                this.setHanging(false);
                this.holdPosition();
                return;
            }

            BlockPos ceiling = this.findNearbyCeiling();
            if (ceiling != null) {
                Vec3 rest = this.getCeilingRestPosition(ceiling);
                if (this.distanceToSqr(rest) < 1.0D) {
                    this.restingPosition = ceiling;
                    this.setResting(false);
                    this.setHanging(true);
                    this.setPos(rest.x, rest.y, rest.z);
                    this.holdPosition();
                }
            }
        }
    }

    private void tickFruitPickup() {
        if (this.restingPosition != null || this.isOrderedToSit()
                || !this.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()
                || this.tickCount < this.nextFruitSearch) {
            return;
        }
        if (this.fruitTarget == null || !this.fruitTarget.isAlive()
                || !this.isPreferredFruit(this.fruitTarget.getItem())) {
            this.nextFruitSearch = this.tickCount + 10;
            this.fruitTarget = this.level().getEntitiesOfClass(
                    ItemEntity.class,
                    this.getBoundingBox().inflate(8.0D),
                    item -> item.isAlive() && this.isPreferredFruit(item.getItem())
            ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        }
        if (this.fruitTarget == null) {
            return;
        }

        if (this.distanceToSqr(this.fruitTarget) > 2.25D) {
            this.getNavigation().moveTo(this.fruitTarget, 1.2D);
            return;
        }

        this.getNavigation().stop();
        ItemStack dropped = this.fruitTarget.getItem();
        ItemStack pickedUp = dropped.split(1);
        if (dropped.isEmpty()) {
            this.fruitTarget.discard();
        } else {
            this.fruitTarget.setItem(dropped);
        }
        this.fruitTarget = null;
        this.setItemSlot(EquipmentSlot.MAINHAND, pickedUp);
        this.noAiBeforeEating = this.isNoAi();
        this.setNoAi(true);
        this.setEating(true);
        this.eatingTicks = 50;
        this.setDeltaMovement(Vec3.ZERO);
    }

    private boolean isPreferredFruit(ItemStack stack) {
        return stack.is(Items.APPLE)
                || stack.is(Items.SWEET_BERRIES)
                || stack.is(Items.GLOW_BERRIES)
                || stack.is(Items.MELON_SLICE);
    }

    private void tickFruitEating() {
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        if (this.eatingTicks > 0) {
            this.eatingTicks--;
        }
        if (this.eatingTicks > 0) {
            return;
        }
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.heal(2.0F);
        this.level().addParticle(
                ParticleTypes.HEART,
                this.getX(),
                this.getY() + 0.7D,
                this.getZ(),
                0.0D,
                0.02D,
                0.0D
        );
        this.playSound(SoundEvents.GENERIC_EAT, 0.7F, 1.2F);
        this.setEating(false);
        this.setNoAi(this.noAiBeforeEating);
        this.nextFruitSearch = this.tickCount + 100;
    }

    private void tickFlowerFeeding() {
        if (this.feedingTicks <= 0) {
            return;
        }

        if (this.feedingFlower == null
                || !this.level().getBlockState(this.feedingFlower).is(BlockTags.FLOWERS)) {
            this.feedingFlower = null;
            this.feedingTicks = 0;
            return;
        }

        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        if (this.tickCount % 10 == 0) {
            this.level().addParticle(
                    ParticleTypes.HAPPY_VILLAGER,
                    this.getX(),
                    this.getY() - 0.2D,
                    this.getZ(),
                    0.0D,
                    0.02D,
                    0.0D
            );
        }

        this.feedingTicks--;
        if (this.feedingTicks == 0) {
            this.pollinateFlower(this.feedingFlower);
            this.heal(2.0F);
            this.feedingFlower = null;
            this.nextFlowerSearch = this.tickCount + FLOWER_SEARCH_INTERVAL;
        }
    }

    private void moveTowardFlower() {
        BlockState state = this.level().getBlockState(this.feedingFlower);
        double flowerHeight = state.is(Blocks.SUNFLOWER)
                || state.is(Blocks.LILAC)
                || state.is(Blocks.ROSE_BUSH)
                || state.is(Blocks.PEONY) ? 1.6D : 0.8D;
        double x = this.feedingFlower.getX() + 0.5D;
        double y = this.feedingFlower.getY() + flowerHeight;
        double z = this.feedingFlower.getZ() + 0.5D;

        if (this.distanceToSqr(x, y, z) < 0.49D) {
            this.getNavigation().stop();
            this.feedingTicks = FLOWER_FEED_TICKS;
            return;
        }

        this.getNavigation().moveTo(x, y, z, 1.0D);
    }

    private void pollinateFlower(BlockPos flowerPos) {
        BlockState flower = this.level().getBlockState(flowerPos);
        if (!flower.is(BlockTags.FLOWERS)
                || flower.is(Blocks.SUNFLOWER)
                || flower.is(Blocks.LILAC)
                || flower.is(Blocks.ROSE_BUSH)
                || flower.is(Blocks.PEONY)
                || this.random.nextFloat() >= FLOWER_SPREAD_CHANCE) {
            return;
        }

        for (int attempt = 0; attempt < 8; attempt++) {
            BlockPos target = flowerPos.offset(
                    this.random.nextInt(5) - 2,
                    0,
                    this.random.nextInt(5) - 2
            );
            BlockPos below = target.below();
            if (!this.level().isEmptyBlock(target)
                    || !this.level().getBlockState(below).is(BlockTags.DIRT)
                    && !this.level().getBlockState(below).is(Blocks.GRASS_BLOCK)
                    && !this.level().getBlockState(below).is(Blocks.PODZOL)
                    || !flower.canSurvive(this.level(), target)) {
                continue;
            }

            this.level().setBlock(target, flower, 3);
            this.level().addParticle(
                    ParticleTypes.HAPPY_VILLAGER,
                    target.getX() + 0.5D,
                    target.getY() + 0.5D,
                    target.getZ() + 0.5D,
                    0.0D,
                    0.02D,
                    0.0D
            );
            return;
        }
    }

    private void moveToOpenAirTarget() {
        BlockPos origin = this.blockPosition();
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockPos target = origin.offset(
                    this.random.nextInt(13) - 6,
                    this.random.nextInt(7) - 3,
                    this.random.nextInt(13) - 6
            );
            if (!this.level().isEmptyBlock(target)
                    || !this.level().isEmptyBlock(target.above())) {
                continue;
            }
            this.getNavigation().moveTo(
                    target.getX() + 0.5D,
                    target.getY() + 0.5D,
                    target.getZ() + 0.5D,
                    1.0D
            );
            return;
        }
    }

    private void wakeForNight() {
        this.wakeFromRest();
        if (this.tickCount >= this.nextFlowerSearch) {
            this.nextFlowerSearch = this.tickCount + FLOWER_SEARCH_INTERVAL;
            this.feedingFlower = this.findNearestFlower();
            if (this.feedingFlower != null) {
                this.moveTowardFlower();
            }
        }
    }

    private void wakeFromRest() {
        if (this.climbingTrunk != null) {
            this.cancelClimbingRoute();
        }
        if (this.isNoAi()) {
            this.setNoAi(false);
        }
        this.setResting(false);
        this.setHanging(false);
        if (this.restingPosition != null) {
            this.restingPosition = null;
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    private void holdPosition() {
        this.getNavigation().stop();
        this.setNoGravity(true);
        this.setNoAi(true);
        this.setDeltaMovement(Vec3.ZERO);
        this.setXRot(0.0F);
    }

    private ClimbRoute findNearbyClimbRoute() {
        BlockPos origin = this.blockPosition();
        ClimbRoute best = null;
        double bestDistance = Double.MAX_VALUE;
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos trunk = origin.offset(dx, dy, dz);
                    if (!this.level().getBlockState(trunk).is(BlockTags.LOGS)) {
                        continue;
                    }

                    for (int[] side : sides) {
                        int sx = side[0];
                        int sz = side[1];
                        BlockPos baseSide = trunk.offset(sx, 0, sz);
                        BlockPos floor = baseSide.below();
                        if (!this.level().isEmptyBlock(baseSide)
                                || this.level().getBlockState(floor).isAir()
                                || !this.level().getFluidState(floor).isEmpty()) {
                            continue;
                        }

                        for (int height = 1; height <= 12; height++) {
                            if (!this.level().getBlockState(trunk.above(height - 1)).is(BlockTags.LOGS)) {
                                break;
                            }

                            BlockPos sideAt = trunk.offset(sx, height, sz);
                            BlockState sideState = this.level().getBlockState(sideAt);
                            if (sideState.isAir()) {
                                continue;
                            }

                            if (height >= 2
                                    && (sideState.is(BlockTags.LEAVES) || sideState.is(BlockTags.LOGS))) {
                                double x = trunk.getX() + 0.5D + sx * 0.76D;
                                double z = trunk.getZ() + 0.5D + sz * 0.76D;
                                double distance = this.distanceToSqr(x, trunk.getY(), z);
                                if (distance < bestDistance) {
                                    bestDistance = distance;
                                    best = new ClimbRoute(trunk, height, x, z);
                                }
                            }
                            break;
                        }
                    }
                }
            }
        }
        return best;
    }

    private void beginClimbingRoute(ClimbRoute route) {
        this.climbingTrunk = route.trunk();
        this.climbingX = route.x();
        this.climbingZ = route.z();
        this.climbingTopY = route.trunk().getY() + route.height() - 0.55D;
        this.climbStarted = false;
        this.setClimbing(false);
        this.getNavigation().moveTo(this.climbingX, route.trunk().getY(), this.climbingZ, 1.0D);
    }

    private void tickClimbingRoute() {
        if (this.climbingTrunk == null) {
            this.setClimbing(false);
            return;
        }

        if (!this.level().getBlockState(this.climbingTrunk).is(BlockTags.LOGS)) {
            this.cancelClimbingRoute();
            return;
        }

        if (!this.climbStarted) {
            if (this.distanceToSqr(this.climbingX, this.climbingTrunk.getY(), this.climbingZ) > 1.0D) {
                if (this.getNavigation().isDone() || this.tickCount % 10 == 0) {
                    this.getNavigation().moveTo(
                            this.climbingX,
                            this.climbingTrunk.getY(),
                            this.climbingZ,
                            1.0D
                    );
                }
                return;
            }

            this.getNavigation().stop();
            this.climbStarted = true;
            this.setClimbing(true);
            this.setNoGravity(true);
            this.setDeltaMovement(Vec3.ZERO);
            this.setPos(this.climbingX, this.climbingTrunk.getY() + 0.05D, this.climbingZ);
            return;
        }

        double nextY = Math.min(this.getY() + 0.05D, this.climbingTopY);
        BlockPos trunkAt = new BlockPos(
                this.climbingTrunk.getX(),
                Math.max(this.climbingTrunk.getY(), (int) Math.floor(nextY)),
                this.climbingTrunk.getZ()
        );
        BlockPos headAt = BlockPos.containing(this.climbingX, nextY + 0.5D, this.climbingZ);
        if (!this.level().getBlockState(trunkAt).is(BlockTags.LOGS)
                || !this.level().isEmptyBlock(headAt)) {
            this.cancelClimbingRoute();
            return;
        }

        this.setPos(this.climbingX, nextY, this.climbingZ);
        this.setXRot(0.0F);
        this.setDeltaMovement(Vec3.ZERO);

        if (nextY >= this.climbingTopY - 1.0E-4D) {
            BlockPos leaf = this.findLeafAt(this.blockPosition().above());
            this.clearClimbingRoute();
            if (leaf != null) {
                this.restingPosition = leaf;
                this.setResting(true);
                this.setHanging(false);
                this.holdPosition();
            }
        }
    }

    private void cancelClimbingRoute() {
        this.clearClimbingRoute();
        this.setNoGravity(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void clearClimbingRoute() {
        this.climbingTrunk = null;
        this.climbStarted = false;
        this.setClimbing(false);
    }

    private record ClimbRoute(BlockPos trunk, int height, double x, double z) {
    }

    private BlockPos findCanopyPosition() {
        BlockPos origin = this.blockPosition();
        for (int radius = 2; radius <= 10; radius += 2) {
            for (int x = -radius; x <= radius; x += 2) {
                for (int z = -radius; z <= radius; z += 2) {
                    for (int y = 2; y <= 10; y += 2) {
                        BlockPos leaf = origin.offset(x, y, z);
                        BlockPos perch = leaf.below();
                        if (this.level().getBlockState(leaf).is(BlockTags.LEAVES)
                                && this.level().getBlockState(perch).isAir()) {
                            return perch;
                        }
                    }
                }
            }
        }
        return null;
    }

    private BlockPos findLeafAt(BlockPos pos) {
        BlockPos current = pos;
        for (int i = 0; i < 3; i++) {
            if (this.level().getBlockState(current).is(BlockTags.LEAVES)) {
                return current;
            }
            current = current.above();
        }
        return null;
    }

    private Vec3 findCeilingPosition() {
        BlockPos origin = this.blockPosition();
        BlockPos roof = this.findNearbyCeiling();
        if (roof == null) {
            return null;
        }
        return this.getCeilingRestPosition(roof);
    }

    private BlockPos findNearbyCeiling() {
        BlockPos origin = this.blockPosition();
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (int x = -10; x <= 10; x += 2) {
            for (int z = -10; z <= 10; z += 2) {
                for (int y = 2; y <= 10; y += 2) {
                    BlockPos pos = origin.offset(x, y, z);
                    BlockState state = this.level().getBlockState(pos);
                    if (state.isAir()
                            || !state.getFluidState().isEmpty()
                            || state.is(BlockTags.LEAVES)
                            || state.is(BlockTags.LOGS)
                            || !this.level().isEmptyBlock(pos.below())) {
                        continue;
                    }

                    double distance = this.distanceToSqr(pos.getX() + 0.5D, pos.getY() - 0.55D, pos.getZ() + 0.5D);
                    if (distance < nearestDistance) {
                        nearestDistance = distance;
                        nearest = pos.immutable();
                    }
                }
            }
        }
        return nearest;
    }

    private Vec3 getCeilingRestPosition(BlockPos roof) {
        return new Vec3(roof.getX() + 0.5D, roof.getY() - 0.55D, roof.getZ() + 0.5D);
    }

    private boolean isRestingStructure(BlockPos pos) {
        BlockState state = this.level().getBlockState(pos);
        return state.is(BlockTags.LEAVES)
                || (!state.isAir()
                && state.getFluidState().isEmpty()
                && !state.is(BlockTags.LOGS));
    }

    private BlockPos findNearestFlower() {
        BlockPos origin = this.blockPosition();
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                for (int y = 1; y >= -6; y--) {
                    BlockPos pos = origin.offset(x, y, z);
                    BlockState flower = this.level().getBlockState(pos);
                    if (!flower.is(BlockTags.FLOWERS)) {
                        continue;
                    }

                    int height = flower.is(Blocks.SUNFLOWER)
                            || flower.is(Blocks.LILAC)
                            || flower.is(Blocks.ROSE_BUSH)
                            || flower.is(Blocks.PEONY) ? 2 : 1;
                    if (!this.level().isEmptyBlock(pos.above(height))) {
                        continue;
                    }

                    double distance = this.distanceToSqr(
                            pos.getX() + 0.5D,
                            pos.getY() + (height == 2 ? 1.6D : 0.8D),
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

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("AnuroFruitEatingTicks", this.eatingTicks);
        tag.putBoolean("AnuroNoAiBeforeEating", this.noAiBeforeEating);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setResting(false);
        this.eatingTicks = tag.getInt("AnuroFruitEatingTicks");
        this.noAiBeforeEating = tag.getBoolean("AnuroNoAiBeforeEating");
        this.setEating(this.eatingTicks > 0);
        if (this.isEating()) {
            this.setNoAi(true);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        this.wakeFromRest();
        this.feedingFlower = null;
        if (this.isEating()) {
            this.setEating(false);
            this.eatingTicks = 0;
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            this.setNoAi(this.noAiBeforeEating);
        }
        this.feedingTicks = 0;
        return super.hurt(source, amount);
    }
}
