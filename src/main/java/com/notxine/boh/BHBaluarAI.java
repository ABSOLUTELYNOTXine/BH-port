package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDropsEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class BHBaluarAI {
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Set<String> EDIBLE_WORDS = Set.of(
            "berry", "berries", "apple", "bread", "beef", "porkchop", "mutton",
            "chicken", "rabbit", "potato", "carrot", "melon", "cookie", "pie",
            "stew", "soup", "cod", "salmon", "tropical_fish"
    );

    private BHBaluarAI() {
    }

    public static void tickPassenger(Player player) {
        if (!(player.getVehicle() instanceof BHCreatureEntity baluar)
                || !"baluar".equals(baluar.getSpeciesId())) {
            return;
        }
        if (player.isShiftKeyDown() || player.isInWater()) {
            player.stopRiding();
            Vec3 look = player.getLookAngle();
            baluar.moveTo(player.getX() - look.x * 2.0D, player.getY(),
                    player.getZ() - look.z * 2.0D, player.getYRot(), 0.0F);
            baluar.setBaluarGliding(false);
            return;
        }
        if (player.getDeltaMovement().y < -0.2D) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 10, 0, false, false, false));
            baluar.setBaluarGliding(true);
        } else {
            baluar.setBaluarGliding(false);
        }
    }

    public static void tick(BHCreatureEntity baluar) {
        if (baluar.level().isClientSide || !baluar.isAlive()) {
            return;
        }
        State state = STATES.computeIfAbsent(baluar.getUUID(), ignored -> new State());
        long now = baluar.level().getGameTime();
        if (baluar.isPassenger()) {
            baluar.setBaluarGliding(false);
            return;
        }
        baluar.setBaluarGliding(false);

        if (state.eatTicks > 0) {
            state.eatTicks--;
            if (state.eatTicks == 0) {
                baluar.setBaluarEating(false);
                baluar.setNoAi(false);
            }
            return;
        }

        ItemStack held = baluar.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!held.isEmpty()) {
            if (state.heldSince == 0L) {
                state.heldSince = now;
            }
            if (state.fleeUntil > now) {
                tickFlee(baluar, state);
            } else {
                baluar.setBaluarFleeing(false);
                baluar.setSprinting(false);
            }
            if (now - state.heldSince >= 300L) {
                baluar.setBaluarFleeing(false);
                baluar.setSprinting(false);
                if (isEdible(held)) {
                    baluar.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    baluar.setBaluarEating(true);
                    baluar.setNoAi(true);
                    state.eatTicks = 94;
                    baluar.getNavigation().stop();
                    baluar.setDeltaMovement(Vec3.ZERO);
                    if (baluar.level() instanceof ServerLevel server) {
                        server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                baluar.getX(), baluar.getY() + 0.6D, baluar.getZ(),
                                4, 0.15D, 0.1D, 0.15D, 0.0D);
                    }
                }
            }
            return;
        } else {
            state.heldSince = 0L;
        }

        if (state.inspectChest != null) {
            tickChestInspection(baluar, state, now);
            return;
        }

        if (state.fleeUntil > now) {
            tickFlee(baluar, state);
            return;
        }
        if (baluar.isBaluarFleeing()) {
            baluar.setBaluarFleeing(false);
            baluar.setSprinting(false);
        }

        if (now >= state.nextStealTick && !baluar.isTame()) {
            Player victim = nearbyPlayer(baluar, 2.0D);
            if (victim != null && baluar.getRandom().nextFloat() < 0.25F) {
                ItemStack stolen = stealFromPlayer(victim);
                if (!stolen.isEmpty()) {
                    equipStolen(baluar, state, stolen, now);
                    return;
                }
            }
            state.nextStealTick = now + 10L;
        }

        if (baluar.isTame() || baluar.isPassenger() || baluar.isBaby()
                || !hasNearbyPlayer(baluar, 16.0D) || now < state.chestCooldown
                || now < state.nextChestSearch) {
            return;
        }
        state.nextChestSearch = now + 40L;

        if (state.chestTarget == null) {
            state.chestTarget = findChest(baluar, state);
            if (state.chestTarget == null) {
                return;
            }
            baluar.getNavigation().moveTo(state.chestTarget.getX() + 0.5D,
                    state.chestTarget.getY(), state.chestTarget.getZ() + 0.5D, 1.2D);
        }

        if (baluar.distanceToSqr(Vec3.atCenterOf(state.chestTarget)) < 4.0D) {
            baluar.getNavigation().stop();
            baluar.setNoAi(true);
            baluar.setDeltaMovement(Vec3.ZERO);
            state.inspectChest = state.chestTarget.immutable();
            state.inspectUntil = now + 40L;
            state.chestTarget = null;
            baluar.level().playSound(null, state.inspectChest, SoundEvents.CHEST_OPEN,
                    SoundSource.BLOCKS, 0.5F, 1.1F);
        }
    }

    private static void tickChestInspection(BHCreatureEntity baluar, State state, long now) {
        if (now < state.inspectUntil) {
            baluar.setNoAi(true);
            baluar.setDeltaMovement(Vec3.ZERO);
            return;
        }
        BlockPos pos = state.inspectChest;
        state.inspectChest = null;
        baluar.setNoAi(false);
        if (baluar.level().getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            int size = chest.getContainerSize();
            int start = baluar.getRandom().nextInt(Math.max(1, size));
            for (int step = 0; step < size; step++) {
                int slot = (start + step) % size;
                ItemStack item = chest.getItem(slot);
                if (item.isEmpty()) {
                    continue;
                }
                ItemStack stolen = item.copy();
                stolen.setCount(1);
                item.shrink(1);
                chest.setItem(slot, item);
                chest.setChanged();
                equipStolen(baluar, state, stolen, now);
                break;
            }
        }
        state.chestCooldown = now + 300L;
        if (state.lastChest != null && state.lastChest.equals(pos)) {
            state.ignoreChestUntil = now + 600L;
        }
        state.lastChest = pos;
    }

    private static BlockPos findChest(BHCreatureEntity baluar, State state) {
        BlockPos origin = baluar.blockPosition();
        BlockPos best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                for (int dy = -3; dy <= 3; dy++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (state.lastChest != null && pos.equals(state.lastChest)
                            && baluar.level().getGameTime() < state.ignoreChestUntil) {
                        continue;
                    }
                    var block = baluar.level().getBlockState(pos).getBlock();
                    if (block != Blocks.CHEST && block != Blocks.TRAPPED_CHEST) {
                        continue;
                    }
                    if (!(baluar.level().getBlockEntity(pos) instanceof ChestBlockEntity)) {
                        continue;
                    }
                    double distance = pos.distToCenterSqr(baluar.position());
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    private static Player nearbyPlayer(BHCreatureEntity baluar, double range) {
        return baluar.level().getEntitiesOfClass(Player.class, baluar.getBoundingBox().inflate(range),
                player -> player.isAlive() && !player.isSpectator()).stream()
                .min((a, b) -> Double.compare(baluar.distanceToSqr(a), baluar.distanceToSqr(b)))
                .orElse(null);
    }

    private static boolean hasNearbyPlayer(BHCreatureEntity baluar, double range) {
        return nearbyPlayer(baluar, range) != null;
    }

    private static ItemStack stealFromPlayer(Player player) {
        ItemStack held = player.getMainHandItem();
        if (!held.isEmpty()) {
            ItemStack stolen = held.copy();
            stolen.setCount(1);
            held.shrink(1);
            return stolen;
        }
        var inventory = player.getInventory();
        int start = player.getRandom().nextInt(inventory.getContainerSize());
        for (int step = 0; step < inventory.getContainerSize(); step++) {
            int slot = (start + step) % inventory.getContainerSize();
            ItemStack item = inventory.getItem(slot);
            if (item.isEmpty()) {
                continue;
            }
            ItemStack stolen = item.copy();
            stolen.setCount(1);
            item.shrink(1);
            inventory.setItem(slot, item);
            return stolen;
        }
        return ItemStack.EMPTY;
    }

    private static void equipStolen(BHCreatureEntity baluar, State state, ItemStack stolen, long now) {
        baluar.setItemSlot(EquipmentSlot.MAINHAND, stolen);
        baluar.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        baluar.setBaluarFleeing(true);
        baluar.setSprinting(true);
        state.heldSince = now;
        state.fleeUntil = now + 300L;
        state.chestCooldown = now + 300L;
        state.inspectChest = null;
        state.chestTarget = null;
        baluar.setNoAi(false);
    }

    private static void tickFlee(BHCreatureEntity baluar, State state) {
        Player threat = nearbyPlayer(baluar, 16.0D);
        if (threat == null) {
            return;
        }
        Vec3 away = baluar.position().subtract(threat.position());
        double length = Math.max(0.001D, Math.hypot(away.x, away.z));
        double speed = 0.24D;
        Vec3 current = baluar.getDeltaMovement();
        double dx = away.x / length * speed;
        double dz = away.z / length * speed;
        baluar.setDeltaMovement(current.x + (dx - current.x) * 0.25D,
                current.y, current.z + (dz - current.z) * 0.25D);
        baluar.setYRot((float) (-Math.atan2(dx, dz) * 180.0D / Math.PI));
        baluar.hurtMarked = true;
    }

    private static boolean isEdible(ItemStack stack) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        for (String keyword : EDIBLE_WORDS) {
            if (id.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    public static void dropHeldItem(BHCreatureEntity baluar, LivingDropsEvent event) {
        ItemStack held = baluar.getItemBySlot(EquipmentSlot.MAINHAND);
        if (held.isEmpty()) {
            return;
        }
        ItemStack droppedStack = held.copy();
        baluar.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        ItemEntity dropped = new ItemEntity(baluar.level(),
                baluar.getX(), baluar.getY() + 0.4D, baluar.getZ(), droppedStack);
        dropped.setDefaultPickUpDelay();
        event.getDrops().add(dropped);
    }

    private static final class State {
        private long heldSince;
        private long fleeUntil;
        private long nextStealTick;
        private long nextChestSearch;
        private long chestCooldown;
        private long ignoreChestUntil;
        private long inspectUntil;
        private BlockPos lastChest;
        private BlockPos chestTarget;
        private BlockPos inspectChest;
        private int eatTicks;
    }
}
