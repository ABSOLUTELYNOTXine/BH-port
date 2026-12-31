package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import com.absolutelynotxine.boh.registry.ModBlocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class BaluarEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(BaluarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(BaluarEntity.class, EntityDataSerializers.INT);
    private static final int BABY_GROWTH_TICKS = 24_000;
    private int nextShoulderSearch;
    private int nextFleePath;
    private int nextChestSearch;
    private int nextPlayerSearch;
    private int chestCooldownUntil;
    private int ignoredChestUntil;
    private int chestInspectionTicks;
    private int stolenItemTicks;
    private int eatingTicks;
    private BlockPos targetChest;
    private BlockPos ignoredChest;
    private boolean fleeingFromTheft;
    private boolean layingEgg;
    private int eggLayTicks;
    private int nextEggSearchTick;
    private BlockPos eggLayTarget;
    private static final EntityDataAccessor<Boolean> HIDING =
            SynchedEntityData.defineId(BaluarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> NAPPING =
            SynchedEntityData.defineId(BaluarEntity.class, EntityDataSerializers.BOOLEAN);
    private int nextCoverSearchTick;
    private int nextNapCheckTick;
    private BlockPos coverTarget;
    private boolean noAiBeforeNap;

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, 0);
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    private void setVariant(int variant) {
        this.entityData.set(VARIANT, Math.max(0, Math.min(2, variant)));
    }

    @Override
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType spawnType,
            SpawnGroupData spawnData,
            CompoundTag spawnTag
    ) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, spawnType, spawnData, spawnTag);
        int roll = this.random.nextInt(101);
        this.setVariant(roll < 35 ? 0 : roll < 69 ? 1 : 2);
        if (spawnType == MobSpawnType.NATURAL && this.random.nextFloat() < 0.05F) {
            this.setAge(-BABY_GROWTH_TICKS);
        }
        return result;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, 0);
        this.entityData.define(HIDING, false);
        this.entityData.define(NAPPING, false);
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    private void setVariant(int variant) {
        this.entityData.set(VARIANT, Math.max(0, Math.min(2, variant)));
    }

    public boolean isHiding() {
        return this.entityData.get(HIDING);
    }

    private void setHiding(boolean hiding) {
        this.entityData.set(HIDING, hiding);
    }

    public boolean isNapping() {
        return this.entityData.get(NAPPING);
    }

    private void setNapping(boolean napping) {
        this.entityData.set(NAPPING, napping);
    }

    @Override
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType spawnType,
            SpawnGroupData spawnData,
            CompoundTag spawnTag
    ) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, spawnType, spawnData, spawnTag);
        int variantRoll = this.random.nextInt(101);
        this.setVariant(variantRoll < 35 ? 0 : variantRoll < 69 ? 1 : 2);
        if (spawnType == MobSpawnType.NATURAL && this.random.nextFloat() < 0.05F) {
            this.setAge(-24_000);
        }
        return result;
    }

    public BaluarEntity(EntityType<? extends BaluarEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.tickWeatherHiding();
        if (this.tickNightNap()) {
            return;
        }
        this.tickTheft();
        this.tickEggLaying();
        this.updateBaluarMovement();

        if (this.getVehicle() instanceof Player rider) {
            if (rider.isShiftKeyDown() || rider.isInWater()) {
                Vec3 view = rider.getLookAngle();
                this.stopRiding();
                this.moveTo(
                        rider.getX() - view.x * 2.0D,
                        rider.getY(),
                        rider.getZ() - view.z * 2.0D,
                        this.getYRot(),
                        this.getXRot()
                );
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                this.nextShoulderSearch = this.tickCount + 100;
                return;
            }

            if (rider.getDeltaMovement().y < -0.2D) {
                rider.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 10, 0));
            }
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }

        if (!this.isTame()
                || this.isBaby()
                || this.isOrderedToSit()
                || this.isInWater()
                || this.tickCount < this.nextShoulderSearch) {
            return;
        }

        this.nextShoulderSearch = this.tickCount + 100;
        LivingEntity owner = this.getOwner();
        if (!(owner instanceof Player player)
                || !player.isAlive()
                || player.isSpectator()
                || player.isInWater()
                || !player.getPassengers().isEmpty()
                || this.distanceToSqr(player) > 256.0D) {
            return;
        }

        this.getNavigation().stop();
        this.startRiding(player, true);
    }

    private void tickWeatherHiding() {
        if (!this.level().isThundering()) {
            if (this.isHiding()) {
                this.setHiding(false);
                this.coverTarget = null;
            }
            return;
        }

        if (this.coverTarget == null || !this.isValidCover(this.coverTarget)
                || this.tickCount >= this.nextCoverSearchTick) {
            this.nextCoverSearchTick = this.tickCount + 40;
            this.coverTarget = this.findCover();
        }

        if (this.coverTarget == null) {
            this.setHiding(false);
            return;
        }

        this.setHiding(true);
        double distance = this.distanceToSqr(
                this.coverTarget.getX() + 0.5D,
                this.coverTarget.getY(),
                this.coverTarget.getZ() + 0.5D
        );
        if (distance > 2.25D) {
            this.getNavigation().moveTo(
                    this.coverTarget.getX() + 0.5D,
                    this.coverTarget.getY(),
                    this.coverTarget.getZ() + 0.5D,
                    2.0D
            );
        } else {
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    private BlockPos findCover() {
        BlockPos origin = this.blockPosition();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int x = -12; x <= 12; x++) {
            for (int y = -4; y <= 4; y++) {
                for (int z = -12; z <= 12; z++) {
                    BlockPos candidate = origin.offset(x, y, z);
                    if (!this.isValidCover(candidate)) {
                        continue;
                    }
                    double distance = this.distanceToSqr(
                            candidate.getX() + 0.5D,
                            candidate.getY(),
                            candidate.getZ() + 0.5D
                    );
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = candidate.immutable();
                    }
                }
            }
        }
        return best;
    }

    private boolean isValidCover(BlockPos feet) {
        if (!this.level().getBlockState(feet).isAir()
                || !this.level().getBlockState(feet.above()).isAir()) {
            return false;
        }
        boolean ground = !this.level().getBlockState(feet.below())
                .getCollisionShape(this.level(), feet.below()).isEmpty();
        boolean roof = !this.level().getBlockState(feet.above(2))
                .getCollisionShape(this.level(), feet.above(2)).isEmpty();
        return ground && roof;
    }

    private boolean tickNightNap() {
        if (this.isNapping()) {
            if (!this.canNapNow()) {
                this.setNapping(false);
                this.setNoAi(this.noAiBeforeNap);
                this.nextNapCheckTick = this.tickCount + 100;
                return false;
            }
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            return true;
        }

        if (this.tickCount < this.nextNapCheckTick || !this.canNapNow()) {
            return false;
        }

        this.nextNapCheckTick = this.tickCount + 100;
        this.noAiBeforeNap = this.isNoAi();
        this.setNapping(true);
        this.setNoAi(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        return true;
    }

    private boolean canNapNow() {
        long dayTime = Math.floorMod(this.level().getDayTime(), 24000L);
        boolean night = dayTime >= 13000L && dayTime < 23000L;
        if (!night || this.isInWater() || !this.onGround() || this.isPassenger()
                || this.getTarget() != null || this.level().isThundering()
                || this.isHiding() || this.layingEgg) {
            return false;
        }
        return this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(3.0D, 4.0D, 3.0D),
                entity -> entity != this && entity.isAlive()
        ).isEmpty();
    }

    private void updateBaluarMovement() {
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) {
            movement.setBaseValue(this.eatingTicks > 0 ? 0.0D : 0.22D);
        }
    }

    private void tickEggLaying() {
        if (!this.layingEgg) {
            return;
        }
        if (this.isBaby() || this.isPassenger() || this.isInWater() || this.isOrderedToSit()) {
            this.getNavigation().stop();
            return;
        }

        if (this.eggLayTarget == null || !this.isValidEggNest(this.eggLayTarget)) {
            if (this.tickCount < this.nextEggSearchTick) {
                return;
            }
            this.nextEggSearchTick = this.tickCount + 20;
            this.eggLayTarget = this.findEggNest();
            this.eggLayTicks = 0;
            if (this.eggLayTarget == null) {
                this.getNavigation().stop();
                return;
            }
        }

        BlockPos eggPosition = this.eggLayTarget.above();
        double distance = this.distanceToSqr(
                eggPosition.getX() + 0.5D,
                eggPosition.getY(),
                eggPosition.getZ() + 0.5D
        );
        if (distance > 2.89D) {
            this.eggLayTicks = 0;
            this.getNavigation().moveTo(
                    eggPosition.getX() + 0.5D,
                    eggPosition.getY(),
                    eggPosition.getZ() + 0.5D,
                    1.0D
            );
            return;
        }

        this.getNavigation().stop();
        this.eggLayTicks++;
        if (this.eggLayTicks < 40) {
            return;
        }

        var eggBlock = ModBlocks.BLOCKS_BY_ID.get("baluar_egg");
        if (eggBlock != null && this.level().getBlockState(eggPosition).canBeReplaced()) {
            this.level().setBlock(eggPosition, eggBlock.get().defaultBlockState(), 3);
            this.level().playSound(
                    null,
                    eggPosition,
                    net.minecraft.sounds.SoundEvents.CHICKEN_EGG,
                    net.minecraft.sounds.SoundSource.BLOCKS,
                    0.8F,
                    0.9F + this.random.nextFloat() * 0.2F
            );
            this.layingEgg = false;
            this.eggLayTicks = 0;
            this.eggLayTarget = null;
            this.nextEggSearchTick = 0;
            return;
        }

        this.eggLayTarget = null;
        this.eggLayTicks = 0;
        this.nextEggSearchTick = this.tickCount + 20;
    }

    private BlockPos findEggNest() {
        BlockPos origin = this.blockPosition();
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (int x = -10; x <= 10; x++) {
            for (int y = -3; y <= 3; y++) {
                for (int z = -10; z <= 10; z++) {
                    BlockPos ground = origin.offset(x, y, z);
                    if (!this.isEggNestGround(ground) || !this.isValidEggNest(ground)) {
                        continue;
                    }
                    double distance = this.distanceToSqr(
                            ground.getX() + 0.5D,
                            ground.getY() + 1.0D,
                            ground.getZ() + 0.5D
                    );
                    if (distance < nearestDistance) {
                        nearestDistance = distance;
                        nearest = ground.immutable();
                    }
                }
            }
        }
        return nearest;
    }

    private boolean isEggNestGround(BlockPos pos) {
        return this.level().getBlockState(pos).is(Blocks.DIRT)
                || this.level().getBlockState(pos).is(Blocks.GRASS_BLOCK)
                || this.level().getBlockState(pos).is(Blocks.SAND);
    }

    private boolean isValidEggNest(BlockPos ground) {
        return this.isEggNestGround(ground)
                && this.level().getBlockState(ground.above()).canBeReplaced();
    }

    @Override
    public void spawnChildFromBreeding(ServerLevel level, Animal partner) {
        if (!(partner instanceof BaluarEntity) || this.layingEgg) {
            return;
        }
        this.layingEgg = true;
        this.eggLayTicks = 0;
        this.eggLayTarget = null;
        this.nextEggSearchTick = 0;
        this.getNavigation().stop();
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.4F, 0.6F)
                : EntityDimensions.scalable(0.6F, 1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 16.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.22D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BaluarVariant", this.getVariant());
        tag.putBoolean("BaluarHiding", this.isHiding());
        tag.putBoolean("BaluarNapping", this.isNapping());
        tag.putBoolean("BaluarNoAiBeforeNap", this.noAiBeforeNap);
        tag.putBoolean("LayingEgg", this.layingEgg);
        tag.putInt("EggLayTicks", this.eggLayTicks);
        tag.putInt("NextEggSearchDelay", Math.max(0, this.nextEggSearchTick - this.tickCount));
        if (this.eggLayTarget != null) {
            tag.putLong("EggLayTarget", this.eggLayTarget.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setVariant(tag.contains("BaluarVariant") ? tag.getInt("BaluarVariant") : 0);
        this.setHiding(tag.getBoolean("BaluarHiding"));
        this.setNapping(tag.getBoolean("BaluarNapping"));
        this.noAiBeforeNap = tag.getBoolean("BaluarNoAiBeforeNap");
        if (this.isNapping()) {
            this.setNoAi(true);
        }
        this.layingEgg = tag.getBoolean("LayingEgg");
        this.eggLayTicks = Math.max(0, Math.min(40, tag.getInt("EggLayTicks")));
        this.nextEggSearchTick = this.tickCount + Math.max(0, tag.getInt("NextEggSearchDelay"));
        this.eggLayTarget = tag.contains("EggLayTarget")
                ? BlockPos.of(tag.getLong("EggLayTarget"))
                : null;
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (this.isNapping()) {
            this.setNapping(false);
            this.setNoAi(this.noAiBeforeNap);
        }
        return super.hurt(source, amount);
    }

    private void tickTheft() {
        if (this.isTame() || this.isBaby() || this.isPassenger() || this.isInWater() || this.layingEgg) {
            this.targetChest = null;
            this.chestInspectionTicks = 0;
            this.fleeingFromTheft = false;
            return;
        }

        if (this.eatingTicks > 0) {
            this.eatingTicks--;
            this.getNavigation().stop();
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.0D, 1.0D, 0.0D));
            return;
        }

        ItemStack held = this.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!held.isEmpty()) {
            this.stolenItemTicks++;
            if (this.fleeingFromTheft) {
                this.fleeFromPlayers();
            }
            if (this.stolenItemTicks >= 300) {
                this.fleeingFromTheft = false;
                this.stolenItemTicks = 0;
                if (held.isEdible()) {
                    this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    this.eatingTicks = 94;
                    this.getNavigation().stop();
                }
            }
            return;
        }

        this.stolenItemTicks = 0;
        this.fleeingFromTheft = false;

        if (this.tickCount >= this.nextPlayerSearch) {
            this.nextPlayerSearch = this.tickCount + 10;
            Player nearby = this.level().getEntitiesOfClass(
                    Player.class,
                    this.getBoundingBox().inflate(2.0D),
                    player -> player.isAlive() && !player.isSpectator()
            ).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);

            if (nearby != null && this.random.nextFloat() < 0.25F) {
                ItemStack stolen = this.stealFromPlayer(nearby);
                if (!stolen.isEmpty()) {
                    this.setItemSlot(EquipmentSlot.MAINHAND, stolen);
                    this.fleeingFromTheft = true;
                    this.getNavigation().stop();
                    this.level().playSound(
                            null,
                            this.blockPosition(),
                            net.minecraft.sounds.SoundEvents.ITEM_PICKUP,
                            net.minecraft.sounds.SoundSource.NEUTRAL,
                            0.6F,
                            1.2F
                    );
                    return;
                }
            }
        }

        if (this.tickCount < this.chestCooldownUntil) {
            return;
        }

        if (this.targetChest == null && this.tickCount >= this.nextChestSearch) {
            this.nextChestSearch = this.tickCount + 40;
            this.targetChest = this.findNearbyChest();
        }

        if (this.targetChest == null) {
            return;
        }

        if (!this.isChest(this.targetChest)) {
            this.targetChest = null;
            this.chestInspectionTicks = 0;
            return;
        }

        double distance = this.distanceToSqr(
                this.targetChest.getX() + 0.5D,
                this.targetChest.getY() + 0.5D,
                this.targetChest.getZ() + 0.5D
        );

        if (distance > 4.0D) {
            this.chestInspectionTicks = 0;
            BlockPos approach = this.getChestApproach(this.targetChest);
            this.getNavigation().moveTo(
                    approach.getX() + 0.5D,
                    approach.getY(),
                    approach.getZ() + 0.5D,
                    1.0D
            );
            return;
        }

        this.getNavigation().stop();
        if (this.chestInspectionTicks == 0) {
            this.chestInspectionTicks = 40;
            return;
        }

        this.chestInspectionTicks--;
        if (this.chestInspectionTicks > 0) {
            return;
        }

        Container container = this.level().getBlockEntity(this.targetChest) instanceof Container chest
                ? chest
                : null;
        if (container == null) {
            this.targetChest = null;
            return;
        }

        List<Integer> filledSlots = new ArrayList<>();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (!container.getItem(slot).isEmpty()) {
                filledSlots.add(slot);
            }
        }

        this.ignoredChest = this.targetChest.immutable();
        this.ignoredChestUntil = this.tickCount + 600;
        this.chestCooldownUntil = this.tickCount + 300;
        this.targetChest = null;

        if (filledSlots.isEmpty()) {
            return;
        }

        int chosenSlot = filledSlots.get(this.random.nextInt(filledSlots.size()));
        ItemStack stolen = container.removeItem(chosenSlot, 1);
        container.setChanged();
        if (stolen.isEmpty()) {
            return;
        }

        this.setItemSlot(EquipmentSlot.MAINHAND, stolen);
        this.fleeingFromTheft = true;
        this.level().playSound(
                null,
                this.blockPosition(),
                net.minecraft.sounds.SoundEvents.CHEST_CLOSE,
                net.minecraft.sounds.SoundSource.NEUTRAL,
                0.6F,
                1.1F
        );
    }

    private void fleeFromPlayers() {
        if (this.tickCount < this.nextFleePath) {
            return;
        }
        this.nextFleePath = this.tickCount + 10;

        Player nearest = this.level().getEntitiesOfClass(
                Player.class,
                this.getBoundingBox().inflate(16.0D),
                player -> player.isAlive() && !player.isSpectator()
        ).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);

        if (nearest == null) {
            this.getNavigation().stop();
            return;
        }

        Vec3 away = this.position().subtract(nearest.position());
        if (away.lengthSqr() < 1.0E-6D) {
            away = new Vec3(this.random.nextDouble() - 0.5D, 0.0D, this.random.nextDouble() - 0.5D);
        }
        away = away.normalize();
        Vec3 destination = this.position().add(away.scale(8.0D));
        this.getNavigation().moveTo(destination.x, destination.y, destination.z, 1.8D);
    }

    private ItemStack stealFromPlayer(Player player) {
        var inventory = player.getInventory();
        int selected = inventory.selected;
        if (selected >= 0 && selected < 9 && !inventory.getItem(selected).isEmpty()) {
            return inventory.removeItem(selected, 1);
        }

        List<Integer> filledSlots = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (!inventory.getItem(slot).isEmpty()) {
                filledSlots.add(slot);
            }
        }

        if (filledSlots.isEmpty()) {
            return ItemStack.EMPTY;
        }

        int chosenSlot = filledSlots.get(this.random.nextInt(filledSlots.size()));
        return inventory.removeItem(chosenSlot, 1);
    }

    private BlockPos findNearbyChest() {
        BlockPos origin = this.blockPosition();
        BlockPos closest = null;
        double closestDistance = Double.MAX_VALUE;

        for (int x = -6; x <= 6; x++) {
            for (int y = -3; y <= 3; y++) {
                for (int z = -6; z <= 6; z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    if (!this.isChest(pos)) {
                        continue;
                    }
                    if (this.ignoredChest != null
                            && this.tickCount < this.ignoredChestUntil
                            && this.ignoredChest.equals(pos)) {
                        continue;
                    }

                    double distance = this.distanceToSqr(
                            pos.getX() + 0.5D,
                            pos.getY() + 0.5D,
                            pos.getZ() + 0.5D
                    );
                    if (distance < closestDistance) {
                        closestDistance = distance;
                        closest = pos.immutable();
                    }
                }
            }
        }
        return closest;
    }

    private BlockPos getChestApproach(BlockPos chest) {
        Direction direction = Direction.getNearest(
                this.getX() - chest.getX() - 0.5D,
                0.0D,
                this.getZ() - chest.getZ() - 0.5D
        );
        BlockPos approach = chest.relative(direction);
        if (!this.level().getBlockState(approach).isAir()) {
            for (Direction candidate : Direction.Plane.HORIZONTAL) {
                BlockPos adjacent = chest.relative(candidate);
                if (this.level().getBlockState(adjacent).isAir()) {
                    return adjacent;
                }
            }
        }
        return approach;
    }

    private boolean isChest(BlockPos pos) {
        return this.level().getBlockState(pos).is(Blocks.CHEST)
                || this.level().getBlockState(pos).is(Blocks.TRAPPED_CHEST);
    }

    @Override
    public boolean isSaddleable() {
        return false;
    }
}
