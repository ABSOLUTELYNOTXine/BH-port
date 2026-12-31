package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class BHGranAlcaAI {
    private static final long FLEE_TICKS = 200L;
    private static final long HUNT_COOLDOWN = 600L;
    private static final long JUMP_COOLDOWN = 600L;
    private static final Set<String> FISH_ITEMS = Set.of(
            "cod", "salmon", "tropical_fish", "pufferfish",
            "cooked_cod", "cooked_salmon", "raw_small_fish_meat",
            "cooked_small_fish_meat", "raw_medium_fish_meat", "cooked_medium_fish_meat"
    );
    private static final Set<String> DENIED_PREY = Set.of(
            "dunkleosteus", "pleciosaurus", "archelon", "diplocaulus"
    );
    private static final Set<String> KNOWN_PREDATORS = Set.of(
            "polar_bear", "wolf", "maip", "majungasaurus", "hutaraptor",
            "stenonichus", "thylacine", "tyrannosaurus", "giganotosaurus"
    );
    private static final Set<String> ICE = Set.of("ice", "packed_ice", "blue_ice", "frosted_ice");
    private static final Map<UUID, State> STATES = new HashMap<>();

    private BHGranAlcaAI() {
    }

    public static void tick(BHCreatureEntity bird) {
        if (bird.level().isClientSide || !bird.isAlive()) {
            return;
        }

        long now = bird.level().getGameTime();
        State state = STATES.computeIfAbsent(bird.getUUID(), ignored -> new State());
        boolean wet = bird.isInWater();
        bird.setAlcaWet(wet);
        bird.setAlcaSitting(bird.isOrderedToSit());

        if (bird.isOrderedToSit()) {
            clearActions(bird, state);
            bird.setDeltaMovement(bird.getDeltaMovement().scale(0.2D));
            updateSleep(bird, state, now);
            return;
        }

        if (state.roarTicks > 0) {
            state.roarTicks--;
            if (state.roarTicks == 0) {
                bird.setAlcaRoaring(false);
                beginFlee(bird, state, state.threatPosition, now);
            }
            return;
        }

        if (state.jumpTicks > 0) {
            tickJump(bird, state, now);
            return;
        }

        if (state.slideTicks > 0) {
            tickSlide(bird, state, now);
            if (state.slideTicks > 0) {
                return;
            }
        }

        if (state.eatTicks > 0) {
            state.eatTicks--;
            if (state.eatTicks == 0) {
                bird.setAlcaEating(false);
            }
            return;
        }

        if (bird.isAlcaSleeping()) {
            updateSleep(bird, state, now);
            if (bird.isAlcaSleeping()) {
                bird.setDeltaMovement(Vec3.ZERO);
                return;
            }
        }

        if (state.fleeUntil > now) {
            tickFlee(bird, state, now);
            if (state.fleeUntil > now) {
                return;
            }
        } else if (bird.isAlcaFleeing()) {
            bird.setAlcaFleeing(false);
        }

        if (state.prey != null) {
            tickHunt(bird, state, now);
            if (state.prey != null || state.eatTicks > 0) {
                return;
            }
        }

        if (state.food != null) {
            tickFood(bird, state, now);
            if (state.food != null || state.eatTicks > 0) {
                return;
            }
        }

        if (wet) {
            if (state.waterSince == 0L) {
                state.waterSince = now;
            }
            if (!bird.isTame() && now - state.waterSince > 400L || isNight(bird) && !bird.isTame()) {
                Vec3 shore = findShore(bird, 20);
                if (shore != null) {
                    moveToward(bird, shore, 0.14D, 0.02D);
                }
            }
        } else {
            state.waterSince = 0L;
        }

        if (now % 10L != 0L) {
            return;
        }

        if (isNight(bird) && !bird.isTame() && !wet && bird.onGround()
                && state.hurtAt + 300L < now && !bird.isSprinting()) {
            bird.setAlcaSleeping(true);
            bird.getNavigation().stop();
            bird.setDeltaMovement(Vec3.ZERO);
            return;
        }
        updateSleep(bird, state, now);

        if (!bird.isTame() && state.fleeUntil == 0L) {
            LivingEntity threat = findThreat(bird);
            if (threat != null) {
                beginRoar(bird, state, threat.position(), now);
                alertNearby(bird, threat.position(), now);
                return;
            }
        }

        if (!bird.isTame() && !wet && now >= state.huntCooldown && !bird.isBaby()) {
            LivingEntity prey = findPrey(bird);
            if (prey != null) {
                state.prey = prey;
                state.huntStarted = now;
                return;
            }
        }

        if (!bird.isTame() && !wet) {
            ItemEntity food = findFood(bird);
            if (food != null) {
                state.food = food;
            }
        }

        if (state.jumpCooldown <= now && !wet && !bird.isBaby() && bird.onGround()
                && bird.getRandom().nextFloat() < 0.10F) {
            Vec3 water = findWater(bird, 6, true);
            if (water != null) {
                startJump(bird, state, water, now);
                return;
            }
        }

        if (bird.onGround() && !wet && state.slideCooldown <= now
                && horizontalSpeed(bird) > 0.03D && isIceBelow(bird)
                && bird.getRandom().nextFloat() < 0.30F) {
            startSlide(bird, state, now);
        }
    }

    public static void onDamaged(BHCreatureEntity bird, LivingEntity attacker) {
        State state = STATES.computeIfAbsent(bird.getUUID(), ignored -> new State());
        state.hurtAt = bird.level().getGameTime();
        bird.setAlcaSleeping(false);
        bird.setAlcaEating(false);
        state.food = null;

        if (attacker == null || attacker == bird || attacker == bird.getOwner() || bird.isTame()) {
            return;
        }

        double attackerMax = attacker.getAttributeValue(Attributes.MAX_HEALTH);
        boolean strong = attackerMax > 20.0D;
        boolean weakBird = bird.getHealth() < 10.0F || bird.isBaby();
        if (strong || weakBird) {
            beginRoar(bird, state, attacker.position(), bird.level().getGameTime());
        }
    }

    private static void beginRoar(BHCreatureEntity bird, State state, Vec3 threat, long now) {
        if (state.roarTicks > 0 || state.fleeUntil > now) {
            return;
        }
        clearActions(bird, state);
        state.threatPosition = threat;
        state.roarTicks = 26;
        bird.setAlcaRoaring(true);
        bird.setAlcaFleeing(false);
        bird.getNavigation().stop();
        bird.setDeltaMovement(Vec3.ZERO);
    }

    private static void alertNearby(BHCreatureEntity source, Vec3 threat, long now) {
        AABB area = source.getBoundingBox().inflate(24.0D);
        for (BHCreatureEntity other : source.level().getEntitiesOfClass(BHCreatureEntity.class,
                area, candidate -> candidate != source && "gran_alca".equals(candidate.getSpeciesId())
                        && !candidate.isTame() && candidate.isAlive())) {
            State otherState = STATES.computeIfAbsent(other.getUUID(), ignored -> new State());
            if (otherState.fleeUntil <= now) {
                beginRoar(other, otherState, threat, now);
            }
        }
    }

    private static void beginFlee(BHCreatureEntity bird, State state, Vec3 threat, long now) {
        state.fleeUntil = now + FLEE_TICKS;
        state.waterGoal = null;
        state.prey = null;
        bird.setAlcaRoaring(false);
        bird.setAlcaFleeing(true);
        bird.setSprinting(true);
        bird.setAlcaSleeping(false);
    }

    private static void tickFlee(BHCreatureEntity bird, State state, long now) {
        if (state.fleeUntil <= now) {
            state.fleeUntil = 0L;
            bird.setAlcaFleeing(false);
            bird.setSprinting(false);
            return;
        }
        if (bird.isInWater()) {
            bird.setAlcaWet(true);
            bird.setAlcaFleeing(true);
            return;
        }
        if (state.waterGoal == null || now % 20L == 0L) {
            state.waterGoal = findWater(bird, 16, true);
            if (state.waterGoal == null) {
                state.waterGoal = findWater(bird, 16, false);
            }
        }
        if (state.waterGoal != null) {
            double distance = Math.sqrt(bird.position().distanceToSqr(state.waterGoal));
            if (distance <= 6.0D && !bird.isBaby() && bird.onGround()) {
                startJump(bird, state, state.waterGoal, now);
                return;
            }
            moveToward(bird, state.waterGoal, 0.28D, 0.07D);
        } else if (state.threatPosition != null) {
            Vec3 away = bird.position().subtract(state.threatPosition);
            double length = Math.max(0.001D, Math.hypot(away.x, away.z));
            moveToward(bird, bird.position().add(away.x / length * 12.0D, 0.0D, away.z / length * 12.0D), 0.28D, 0.1D);
        } else {
            bird.setSprinting(true);
        }
    }

    private static void startJump(BHCreatureEntity bird, State state, Vec3 water, long now) {
        if (bird.isBaby() || !bird.onGround() || bird.isInWater() || state.jumpTicks > 0) {
            return;
        }
        state.jumpTicks = 1;
        state.jumpStarted = now;
        state.jumpGoal = water;
        state.jumpStart = bird.position();
        state.jumpCooldown = now + JUMP_COOLDOWN;
        bird.setAlcaJumping(true);
        bird.setAlcaDiving(false);
        bird.setNoAi(true);
        bird.getNavigation().stop();
    }

    private static void tickJump(BHCreatureEntity bird, State state, long now) {
        int tick = (int) (now - state.jumpStarted) + 1;
        state.jumpTicks = tick;
        Vec3 target = state.jumpGoal;
        if (target == null || tick > 70 || bird.isInWater()) {
            finishJump(bird, state);
            return;
        }
        double dx = target.x - bird.getX();
        double dz = target.z - bird.getZ();
        double flat = Math.max(0.001D, Math.hypot(dx, dz));
        double nx = dx / flat;
        double nz = dz / flat;

        if (tick <= 5) {
            bird.setDeltaMovement(0.0D, Math.max(-0.02D, bird.getDeltaMovement().y), 0.0D);
        } else if (tick <= 13) {
            int riseTick = tick - 5;
            bird.setDeltaMovement(nx * 0.32D, 0.45D - riseTick * 0.055D, nz * 0.32D);
        } else {
            bird.setAlcaJumping(false);
            bird.setAlcaDiving(true);
            double dy = target.y - bird.getY();
            double distance = Math.max(0.001D, Math.sqrt(dx * dx + dy * dy + dz * dz));
            double speed = Math.min(0.6D, 0.34D + (tick - 13) * 0.025D);
            bird.setDeltaMovement(dx / distance * speed, Math.min(-0.12D, dy / distance * speed), dz / distance * speed);
        }
        bird.hurtMarked = true;
    }

    private static void finishJump(BHCreatureEntity bird, State state) {
        state.jumpTicks = 0;
        state.jumpGoal = null;
        bird.setAlcaJumping(false);
        bird.setAlcaDiving(false);
        bird.setNoAi(false);
        bird.setAlcaWet(bird.isInWater());
    }

    private static void startSlide(BHCreatureEntity bird, State state, long now) {
        Vec3 velocity = bird.getDeltaMovement();
        double length = Math.max(0.001D, Math.hypot(velocity.x, velocity.z));
        state.slideX = velocity.x / length;
        state.slideZ = velocity.z / length;
        state.slideTicks = 1;
        state.slideStarted = now;
        state.slideCooldown = now + 600L;
        bird.setAlcaSliding(true);
        bird.setNoAi(true);
    }

    private static void tickSlide(BHCreatureEntity bird, State state, long now) {
        if (bird.isInWater() || !isIceBelow(bird) || now - state.slideStarted > 70L
                || horizontalSpeed(bird) < 0.025D || isBlockedAhead(bird, state.slideX, state.slideZ)) {
            state.slideTicks = 0;
            bird.setAlcaSliding(false);
            bird.setNoAi(false);
            return;
        }
        double current = horizontalSpeed(bird);
        double speed = Math.max(0.0D, current * 0.985D);
        bird.setDeltaMovement(state.slideX * speed, bird.getDeltaMovement().y, state.slideZ * speed);
        bird.hurtMarked = true;
        if (bird.level() instanceof ServerLevel server && bird.tickCount % 5 == 0) {
            server.sendParticles(ParticleTypes.SNOWFLAKE, bird.getX(), bird.getY() + 0.2D, bird.getZ(),
                    1, 0.12D, 0.02D, 0.12D, 0.0D);
        }
        state.slideTicks++;
    }

    private static void tickHunt(BHCreatureEntity bird, State state, long now) {
        LivingEntity prey = state.prey;
        if (prey == null || !prey.isAlive() || !prey.isInWater() || now - state.huntStarted > 160L) {
            state.prey = null;
            state.huntCooldown = now + HUNT_COOLDOWN;
            bird.setAlcaDiving(false);
            bird.setNoAi(false);
            return;
        }
        double dx = prey.getX() - bird.getX();
        double dy = prey.getY() - bird.getY();
        double dz = prey.getZ() - bird.getZ();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!state.hunting) {
            double horizontal = Math.hypot(dx, dz);
            if (horizontal > 9.0D) {
                moveToward(bird, prey.position(), 0.22D, 0.05D);
                return;
            }
            state.hunting = true;
            state.diveStarted = now;
            bird.setAlcaDiving(true);
            bird.setNoAi(true);
        }
        if (distance <= 1.4D) {
            prey.hurt(bird.damageSources().mobAttack(bird),
                    (float) Math.max(2.0D, bird.getAttributeValue(Attributes.ATTACK_DAMAGE)));
            if (prey.isAlive()) {
                prey.hurt(bird.damageSources().mobAttack(bird), 20.0F);
            }
            bird.heal(4.0F);
            state.prey = null;
            state.hunting = false;
            state.huntCooldown = now + HUNT_COOLDOWN;
            bird.setAlcaDiving(false);
            bird.setNoAi(false);
            bird.setAlcaEating(true);
            state.eatTicks = 30;
            return;
        }
        if (now - state.diveStarted > 25L) {
            Vec3 desired = new Vec3(dx, dy, dz).normalize().scale(0.55D);
            bird.setDeltaMovement(desired);
            bird.hurtMarked = true;
        } else {
            moveToward(bird, prey.position(), 0.18D, 0.05D);
        }
    }

    private static void tickFood(BHCreatureEntity bird, State state, long now) {
        ItemEntity item = state.food;
        if (item == null || !item.isAlive() || item.isRemoved()) {
            state.food = null;
            return;
        }
        if (bird.distanceToSqr(item) <= 1.44D) {
            ItemStack stack = item.getItem().copy();
            stack.shrink(1);
            if (stack.isEmpty()) {
                item.discard();
            } else {
                item.setItem(stack);
            }
            state.food = null;
            state.eatTicks = 30;
            bird.setAlcaEating(true);
            bird.heal(4.0F);
            if (!bird.isTame()) {
                Player owner = findTamingPlayer(bird);
                if (owner != null && bird.getRandom().nextFloat() < (1.0F / 6.0F)) {
                    bird.tame(owner);
                    bird.setTarget(null);
                    bird.getNavigation().stop();
                    bird.setAlcaFleeing(false);
                }
            }
            return;
        }
        if (!bird.isInWater()) {
            moveToward(bird, item.position(), 0.16D, 0.04D);
        }
    }

    private static Player findTamingPlayer(BHCreatureEntity bird) {
        Player best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (Player player : bird.level().getEntitiesOfClass(Player.class, bird.getBoundingBox().inflate(16.0D))) {
            double distance = bird.distanceTo(player);
            if (distance >= 5.0D && distance < bestDistance) {
                bestDistance = distance;
                best = player;
            }
        }
        return best;
    }

    private static ItemEntity findFood(BHCreatureEntity bird) {
        return bird.level().getEntitiesOfClass(ItemEntity.class, bird.getBoundingBox().inflate(8.0D),
                item -> item.isAlive() && isFishItem(item.getItem())).stream()
                .min((a, b) -> Double.compare(bird.distanceToSqr(a), bird.distanceToSqr(b)))
                .orElse(null);
    }

    private static boolean isFishItem(ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return FISH_ITEMS.contains(id);
    }

    private static LivingEntity findPrey(BHCreatureEntity bird) {
        return bird.level().getEntitiesOfClass(LivingEntity.class, bird.getBoundingBox().inflate(16.0D),
                candidate -> candidate != bird && candidate.isAlive() && candidate.isInWater()
                        && !(candidate instanceof Player)
                        && !(candidate instanceof BHCreatureEntity creature && DENIED_PREY.contains(creature.getSpeciesId()))
                        && candidate.getMaxHealth() <= 12.0F)
                .stream().min((a, b) -> Double.compare(bird.distanceToSqr(a), bird.distanceToSqr(b))).orElse(null);
    }

    private static LivingEntity findThreat(BHCreatureEntity bird) {
        Vec3 look = bird.getLookAngle();
        for (LivingEntity candidate : bird.level().getEntitiesOfClass(LivingEntity.class,
                bird.getBoundingBox().inflate(12.0D))) {
            if (candidate == bird || !candidate.isAlive() || candidate instanceof Player) {
                continue;
            }
            boolean threat = candidate instanceof Monster;
            if (candidate instanceof BHCreatureEntity creature) {
                threat = !creature.isTame() && KNOWN_PREDATORS.contains(creature.getSpeciesId());
            }
            if (!threat) {
                continue;
            }
            Vec3 delta = candidate.position().subtract(bird.position());
            double horizontal = Math.max(0.001D, Math.hypot(delta.x, delta.z));
            double dot = (delta.x * look.x + delta.z * look.z) / horizontal;
            if (horizontal <= 4.0D || dot > -0.2D) {
                return candidate;
            }
        }
        return null;
    }

    private static Vec3 findWater(BHCreatureEntity bird, int range, boolean deep) {
        BlockPos origin = bird.blockPosition();
        for (int radius = 2; radius <= range; radius++) {
            for (int i = 0; i < 16; i++) {
                double angle = i / 16.0D * Math.PI * 2.0D;
                int x = origin.getX() + (int) Math.round(Math.cos(angle) * radius);
                int z = origin.getZ() + (int) Math.round(Math.sin(angle) * radius);
                for (int dy = 0; dy >= -5; dy--) {
                    BlockPos water = new BlockPos(x, origin.getY() + dy, z);
                    if (!bird.level().getFluidState(water).is(FluidTags.WATER)
                            || !bird.level().getBlockState(water.above()).isAir()) {
                        continue;
                    }
                    if (deep && !bird.level().getFluidState(water.below()).is(FluidTags.WATER)) {
                        continue;
                    }
                    return new Vec3(x + 0.5D, water.getY() + 1.0D, z + 0.5D);
                }
            }
        }
        return null;
    }

    private static Vec3 findShore(BHCreatureEntity bird, int range) {
        BlockPos origin = bird.blockPosition();
        for (int radius = 1; radius <= range; radius++) {
            for (int i = 0; i < 16; i++) {
                double angle = i / 16.0D * Math.PI * 2.0D;
                int x = origin.getX() + (int) Math.round(Math.cos(angle) * radius);
                int z = origin.getZ() + (int) Math.round(Math.sin(angle) * radius);
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos surface = new BlockPos(x, origin.getY() + dy, z);
                    if (bird.level().getFluidState(surface).isEmpty()
                            && !bird.level().getBlockState(surface).isAir()
                            && bird.level().getBlockState(surface.above()).isAir()
                            && bird.level().getBlockState(surface).isFaceSturdy(bird.level(), surface, net.minecraft.core.Direction.UP)) {
                        return new Vec3(x + 0.5D, surface.getY() + 1.0D, z + 0.5D);
                    }
                }
            }
        }
        return null;
    }

    private static void updateSleep(BHCreatureEntity bird, State state, long now) {
        boolean sleepAllowed = isNight(bird) && !bird.isTame() && !bird.isInWater()
                && bird.onGround() && now - state.hurtAt > 300L;
        if (bird.isAlcaSleeping() && !sleepAllowed) {
            bird.setAlcaSleeping(false);
            bird.setNoAi(false);
        } else if (!bird.isAlcaSleeping() && sleepAllowed && !bird.isSprinting()) {
            bird.setAlcaSleeping(true);
            bird.getNavigation().stop();
            bird.setDeltaMovement(Vec3.ZERO);
        }
    }

    private static void beginSleepWake(BHCreatureEntity bird) {
        bird.setAlcaSleeping(false);
        bird.setNoAi(false);
    }

    private static boolean isNight(BHCreatureEntity bird) {
        long time = Math.floorMod(bird.level().getDayTime(), 24000L);
        return bird.level().dimension() == net.minecraft.world.level.Level.OVERWORLD
                && time >= 13000L && time <= 23000L;
    }

    private static boolean isIceBelow(BHCreatureEntity bird) {
        BlockPos below = bird.blockPosition().below();
        return ICE.contains(BuiltInRegistries.BLOCK.getKey(bird.level().getBlockState(below).getBlock()).getPath());
    }

    private static boolean isBlockedAhead(BHCreatureEntity bird, double x, double z) {
        BlockPos ahead = BlockPos.containing(bird.getX() + x * 0.8D,
                bird.getY() + 0.1D, bird.getZ() + z * 0.8D);
        return !bird.level().getBlockState(ahead).isAir()
                && bird.level().getFluidState(ahead).isEmpty();
    }

    private static double horizontalSpeed(BHCreatureEntity bird) {
        Vec3 v = bird.getDeltaMovement();
        return Math.hypot(v.x, v.z);
    }

    private static void moveToward(BHCreatureEntity bird, Vec3 target, double speed, double gain) {
        Vec3 pos = bird.position();
        double dx = target.x - pos.x;
        double dz = target.z - pos.z;
        double length = Math.max(0.001D, Math.hypot(dx, dz));
        double desiredX = dx / length * speed;
        double desiredZ = dz / length * speed;
        Vec3 current = bird.getDeltaMovement();
        bird.setDeltaMovement(current.x + (desiredX - current.x) * gain,
                current.y, current.z + (desiredZ - current.z) * gain);
        bird.setYRot((float) (-Math.atan2(desiredX, desiredZ) * 180.0D / Math.PI));
        bird.setYHeadRot(bird.getYRot());
        bird.hurtMarked = true;
    }

    private static void clearActions(BHCreatureEntity bird, State state) {
        if (state.jumpTicks > 0 || state.slideTicks > 0 || state.prey != null) {
            bird.setNoAi(false);
        }
        state.jumpTicks = 0;
        state.slideTicks = 0;
        state.prey = null;
        state.food = null;
        state.roarTicks = 0;
        bird.setAlcaJumping(false);
        bird.setAlcaDiving(false);
        bird.setAlcaSliding(false);
        bird.setAlcaEating(false);
        bird.setAlcaRoaring(false);
        bird.setAlcaFleeing(false);
        state.fleeUntil = 0L;
    }

    private static final class State {
        private long hurtAt = Long.MIN_VALUE / 2L;
        private long huntCooldown;
        private long huntStarted;
        private long jumpCooldown;
        private long jumpStarted;
        private long slideCooldown;
        private long slideStarted;
        private long waterSince;
        private long fleeUntil;
        private int roarTicks;
        private int jumpTicks;
        private int slideTicks;
        private int eatTicks;
        private boolean hunting;
        private Vec3 threatPosition;
        private Vec3 jumpGoal;
        private Vec3 jumpStart;
        private Vec3 waterGoal;
        private double slideX;
        private double slideZ;
        private LivingEntity prey;
        private ItemEntity food;
    }
}
