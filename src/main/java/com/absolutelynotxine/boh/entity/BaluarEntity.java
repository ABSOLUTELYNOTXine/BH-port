package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class BaluarEntity extends GroundCreatureEntity {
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

    public BaluarEntity(EntityType<? extends BaluarEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.tickTheft();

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

    private void tickTheft() {
        if (this.isTame() || this.isBaby() || this.isPassenger() || this.isInWater()) {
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
