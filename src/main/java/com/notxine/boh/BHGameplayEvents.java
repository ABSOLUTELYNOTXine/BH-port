package com.notxine.boh;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = BHMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BHGameplayEvents {
    private static final Set<String> NON_BLEEDING = Set.of(
            "skeleton", "wither_skeleton", "stray", "bogged", "skeleton_horse",
            "iron_golem", "snow_golem", "vex", "allay", "breeze", "guardian",
            "elder_guardian", "copper_golem", "creaking"
    );
    private static final Set<String> DUNKLEO_FOODS = Set.of(
            "raw_fish_skewers_with_cod", "cooked_fish_skewers_with_cod",
            "raw_fish_skewers_with_tropical_fish", "cooked_fish_skewers_with_tropical_fish",
            "cod", "salmon", "tropical_fish", "pufferfish", "bone"
    );
    private static final String DODO_FOOD = "glistering_melon_slice";

    private static final Map<UUID, BleedState> BLEEDING = new HashMap<>();
    private static final Map<UUID, GrabState> GRABS = new HashMap<>();
    private static final Map<UUID, Long> GRAB_COOLDOWNS = new HashMap<>();

    private BHGameplayEvents() {
    }

    @SubscribeEvent
    public static void onPeabasiconchaBreed(BabyEntitySpawnEvent event) {
        if (!(event.getParentA() instanceof BHCreatureEntity parentA)
                || !(event.getParentB() instanceof BHCreatureEntity parentB)
                || !"pebasiconcha".equals(parentA.getSpeciesId())
                || !"pebasiconcha".equals(parentB.getSpeciesId())) {
            return;
        }
        if (!(parentA.level() instanceof ServerLevel level)) {
            return;
        }

        Vec3 midpoint = parentA.position().add(parentB.position()).scale(0.5D);
        BlockPos origin = BlockPos.containing(midpoint);
        BlockPos eggPos = findPeabasiconchaEggSpot(level, origin);
        if (eggPos == null) {
            return;
        }

        var eggBlock = BHRegistries.REGISTERED_BLOCKS.get("pebasiconcha_eggs");
        if (eggBlock == null) {
            return;
        }
        if (level.setBlock(eggPos, eggBlock.get().defaultBlockState(), 3)) {
            level.playSound(null, eggPos, net.minecraft.sounds.SoundEvents.TURTLE_EGG_CRACK,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1.0F);
            event.setCanceled(true);
        }
    }

    private static BlockPos findPeabasiconchaEggSpot(ServerLevel level, BlockPos origin) {
        for (int radius = 0; radius <= 2; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > radius * radius + 1) {
                        continue;
                    }
                    for (int dy : new int[] {0, 1, -1, 2, -2}) {
                        BlockPos candidate = origin.offset(dx, dy, dz);
                        if (!level.getBlockState(candidate).isAir()
                                || !BHPebasiconchaEggBlock.isValidEggBase(level, candidate.below())) {
                            continue;
                        }
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !victim.isAlive()) {
            return;
        }

        Entity source = event.getSource().getEntity();
        if (source instanceof BHCreatureEntity attacker) {
            String species = attacker.getSpeciesId();
            if ("hutaraptor".equals(species) || "maip".equals(species)) {
                applyBleeding(victim);
            }
            if ("dunkleosteus".equals(species)) {
                tryStartDunkleoGrab(attacker, victim);
            }
        } else if (source instanceof Player player) {
            String weapon = BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).getPath();
            if ("hutaraptor_dagger".equals(weapon) || "clawed_glove".equals(weapon)) {
                applyBleeding(victim);
            }
            if ("sabertooth_harpoon".equals(weapon) && isWet(player)) {
                event.setAmount(event.getAmount() + 4.0F);
                if (player.level() instanceof ServerLevel server) {
                    server.sendParticles(ParticleTypes.SPLASH,
                            victim.getX(), victim.getY() + 0.4D, victim.getZ(),
                            5, 0.25D, 0.2D, 0.25D, 0.02D);
                }
            }
        }
    }

    private static boolean isWet(Player player) {
        return player.isInWater() || player.level().isRainingAt(player.blockPosition());
    }

    private static void applyBleeding(LivingEntity victim) {
        String targetId = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).getPath();
        if (NON_BLEEDING.contains(targetId)) {
            return;
        }
        BLEEDING.put(victim.getUUID(), new BleedState(victim, 100));
        if (victim.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                    victim.getX(), victim.getY() + 0.5D, victim.getZ(),
                    3, 0.15D, 0.15D, 0.15D, 0.02D);
        }
    }

    private static void tryStartDunkleoGrab(BHCreatureEntity dunkleo, LivingEntity target) {
        if (dunkleo.isBaby() || !dunkleo.isInWater() || !target.isAlive()
                || target == dunkleo || target.isPassenger()
                || !dunkleo.getPassengers().isEmpty()
                || dunkleo.getTags().contains("cooldown_agarre")) {
            return;
        }
        long now = dunkleo.level().getGameTime();
        if (GRAB_COOLDOWNS.getOrDefault(dunkleo.getUUID(), 0L) > now) {
            return;
        }
        if (!target.startRiding(dunkleo, true)) {
            return;
        }
        GRAB_COOLDOWNS.put(dunkleo.getUUID(), now + 240L);
        dunkleo.addTag("cooldown_agarre");
        dunkleo.addTag("grab_active");
        GRABS.put(dunkleo.getUUID(), new GrabState(target, 120));
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity living = event.getEntity();
        if (living.level().isClientSide) {
            return;
        }

        tickBleeding(living);
        tickGrab(living);

        if (living instanceof BHCreatureEntity creature) {
            if ("dunkleosteus".equals(creature.getSpeciesId())) {
                tickDunkleoFood(creature);
            } else if ("dodo".equals(creature.getSpeciesId())) {
                tickDodoFood(creature);
            }
        }
    }

    private static void tickBleeding(LivingEntity victim) {
        BleedState state = BLEEDING.get(victim.getUUID());
        if (state == null) {
            return;
        }
        if (!victim.isAlive() || state.ticksLeft <= 0) {
            BLEEDING.remove(victim.getUUID());
            return;
        }
        if (state.ticksLeft % 20 == 0) {
            victim.hurt(victim.damageSources().generic(), 1.0F);
            if (victim.level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                        victim.getX(), victim.getY() + 0.5D, victim.getZ(),
                        1, 0.12D, 0.12D, 0.12D, 0.01D);
            }
        }
        state.ticksLeft--;
    }

    private static void tickGrab(LivingEntity living) {
        long now = living.level().getGameTime();
        Long cooldownUntil = GRAB_COOLDOWNS.get(living.getUUID());
        if (cooldownUntil != null && now >= cooldownUntil) {
            GRAB_COOLDOWNS.remove(living.getUUID());
            living.removeTag("cooldown_agarre");
        }

        GrabState state = GRABS.get(living.getUUID());
        if (!(living instanceof BHCreatureEntity dunkleo) || state == null) {
            return;
        }
        if (!state.target.isAlive() || state.target.getVehicle() != dunkleo) {
            finishGrab(dunkleo, state);
            return;
        }

        state.elapsedTicks++;
        if (state.elapsedTicks % 20 == 0) {
            state.target.hurt(dunkleo.damageSources().mobAttack(dunkleo), 3.0F);
        }
        state.ticksLeft--;
        if (state.ticksLeft <= 0) {
            finishGrab(dunkleo, state);
        }
    }

    private static void finishGrab(BHCreatureEntity dunkleo, GrabState state) {
        if (state.target.isPassenger() && state.target.getVehicle() == dunkleo) {
            state.target.stopRiding();
        }
        dunkleo.removeTag("grab_active");
        GRABS.remove(dunkleo.getUUID());
    }

    private static void tickDunkleoFood(BHCreatureEntity dunkleo) {
        if (!dunkleo.isBaby() || dunkleo.isTame() || !dunkleo.isInWater() || dunkleo.tickCount % 2 != 0) {
            return;
        }

        Player owner = null;
        double bestPlayerDistance = Double.MAX_VALUE;
        for (Player player : dunkleo.level().getEntitiesOfClass(Player.class,
                dunkleo.getBoundingBox().inflate(16.0D))) {
            double distance = player.distanceToSqr(dunkleo);
            if (distance < 25.0D || distance > 256.0D || player.isSpectator()) {
                continue;
            }
            if (distance < bestPlayerDistance) {
                bestPlayerDistance = distance;
                owner = player;
            }
        }
        if (owner == null) {
            return;
        }

        ItemEntity food = null;
        double bestFoodDistance = Double.MAX_VALUE;
        for (ItemEntity item : dunkleo.level().getEntitiesOfClass(ItemEntity.class,
                dunkleo.getBoundingBox().inflate(10.0D))) {
            if (!DUNKLEO_FOODS.contains(BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).getPath())) {
                continue;
            }
            double distance = item.distanceToSqr(dunkleo);
            if (distance < bestFoodDistance) {
                bestFoodDistance = distance;
                food = item;
            }
        }
        if (food == null) {
            return;
        }

        if (bestFoodDistance <= 2.25D) {
            ItemStack stack = food.getItem().copy();
            stack.shrink(1);
            if (stack.isEmpty()) {
                food.discard();
            } else {
                food.setItem(stack);
            }
            if (dunkleo.getRandom().nextFloat() < 0.7F) {
                dunkleo.tame(owner);
                dunkleo.setTarget(null);
                dunkleo.getNavigation().stop();
            }
            return;
        }

        Vec3 direction = food.position().subtract(dunkleo.position()).normalize();
        Vec3 velocity = dunkleo.getDeltaMovement().scale(0.7D).add(direction.scale(0.04D));
        dunkleo.setDeltaMovement(velocity);
    }

    private static void tickDodoFood(BHCreatureEntity dodo) {
        if (dodo.isTame() || !dodo.onGround() || dodo.tickCount % 20 != 0) {
            return;
        }
        Player owner = null;
        double nearestPlayer = 25.0D;
        for (Player player : dodo.level().getEntitiesOfClass(Player.class,
                dodo.getBoundingBox().inflate(5.0D))) {
            double distance = player.distanceToSqr(dodo);
            if (distance <= nearestPlayer && !player.isSpectator()) {
                nearestPlayer = distance;
                owner = player;
            }
        }
        if (owner == null) {
            return;
        }
        for (ItemEntity item : dodo.level().getEntitiesOfClass(ItemEntity.class,
                dodo.getBoundingBox().inflate(2.5D))) {
            if (!DODO_FOOD.equals(BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).getPath())) {
                continue;
            }
            ItemStack stack = item.getItem().copy();
            stack.shrink(1);
            if (stack.isEmpty()) {
                item.discard();
            } else {
                item.setItem(stack);
            }
            float chance = dodo.isBaby() ? 0.3F : 0.15F;
            if (dodo.getRandom().nextFloat() <= chance) {
                dodo.tame(owner);
                dodo.getNavigation().stop();
            }
            break;
        }
    }

    private static final class BleedState {
        private int ticksLeft;
        private BleedState(LivingEntity ignored, int ticksLeft) {
            this.ticksLeft = ticksLeft;
        }
    }

    private static final class GrabState {
        private final LivingEntity target;
        private int ticksLeft;
        private int elapsedTicks;
        private GrabState(LivingEntity target, int ticksLeft) {
            this.target = target;
            this.ticksLeft = ticksLeft;
        }
    }
}
