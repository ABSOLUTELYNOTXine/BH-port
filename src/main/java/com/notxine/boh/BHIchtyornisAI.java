package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class BHIchtyornisAI {
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<UUID, PlayerState> PLAYER_STATES = new HashMap<>();
    private static final Map<UUID, Long> HUNT_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Long> ATTACK_ANIM_UNTIL = new HashMap<>();
    private static final Set<String> DENIED_PREY = Set.of("dunkleosteus", "pleciosaurus", "archelon", "diplocaulus");
    private static final Set<String> FOOD_ITEMS = Set.of(
            "cod", "salmon", "tropical_fish", "pufferfish", "cooked_cod", "cooked_salmon",
            "raw_small_fish_meat", "cooked_small_fish_meat", "raw_medium_fish_meat", "cooked_medium_fish_meat"
    );

    private BHIchtyornisAI() {
    }

    public static void tick(BHCreatureEntity bird) {
        if (bird.level().isClientSide) return;
        if (!bird.isAlive()) { onDeath(bird); return; }

        long now = bird.level().getGameTime();
        State s = STATES.computeIfAbsent(bird.getUUID(), ignored -> new State());
        Long attackUntil = ATTACK_ANIM_UNTIL.get(bird.getUUID());
        if (attackUntil != null && now >= attackUntil) {
            ATTACK_ANIM_UNTIL.remove(bird.getUUID());
            bird.setIchtAttacking(false);
        }
        if (bird.isBaby()) { tickBabyCall(bird, s, now); return; }

        if (bird.isPassenger() && bird.getVehicle() instanceof Player) {
            bird.setIchtAir(false); bird.setIchtState(0);
            bird.setNoAi(true); bird.setNoGravity(false);
            return;
        }
        holdFallbackFish(bird, s);

        if (bird.isOrderedToSit()) {
            if (s.mode != Mode.GROUND) land(bird, s, now);
            bird.setIchtAir(false); bird.setIchtState(0);
            return;
        }
        if (bird.isInWater() && s.mode == Mode.GROUND) startCruise(bird, s);
        if (s.mode == Mode.GROUND && s.nextAirTick == 0L) {
            s.nextAirTick = now + 120L + bird.getRandom().nextInt(121);
        }
        switch (s.mode) {
            case GROUND -> {
                bird.setIchtAir(false); bird.setIchtState(0);
                if (!bird.onGround() || now >= s.nextAirTick) startCruise(bird, s);
            }
            case CRUISE -> {
                if (!canCruise(bird)) { land(bird, s, now); return; }
                if (!bird.isTame() && now % 10L == 0L && offeredFood(bird)) { land(bird, s, now); return; }
                tickCruise(bird, s, now);
                if (s.mode == Mode.CRUISE && now % 20L == 0L
                        && HUNT_COOLDOWNS.getOrDefault(bird.getUUID(), 0L) <= now
                        && bird.getPassengers().isEmpty()) {
                    LivingEntity prey = findPrey(bird, 20.0D);
                    if (prey != null) {
                        s.fetch = bird.isTame();
                        s.owner = bird.getOwnerUUID();
                        beginRise(bird, s, prey);
                    }
                }
            }
            case SEARCH -> tickSearch(bird, s, now);
            case RISE -> tickRise(bird, s);
            case DIVE -> tickDive(bird, s, now);
            case RETREAT -> tickRetreat(bird, s, now);
            case CLIMB -> tickClimb(bird, s, now);
            case CARRY -> tickCarry(bird, s, now);
            case LIFT -> tickLift(bird, s, now);
            case EAT -> tickEat(bird, s, now);
            case ATTACK -> {
                if (now >= s.attackUntil || bird.getTarget() == null || !bird.getTarget().isAlive()) {
                    land(bird, s, now);
                }
            }
        }
    }

    public static void tickPlayer(Player player) {
        if (player.level().isClientSide || !player.isAlive()) return;
        PlayerState ps = PLAYER_STATES.computeIfAbsent(player.getUUID(), ignored -> new PlayerState());
        boolean glove = hasGlove(player);
        BHCreatureEntity perched = perchedBird(player);
        if (perched != null) {
            if (!glove || player.isInWater()) {
                releasePerch(player, perched); ps.launchTicks = 0;
            } else if (player.isShiftKeyDown()) {
                if (ps.launchTicks == 0) ps.launchTicks = 7;
                else ps.launchTicks--;
                if (ps.launchTicks == 0) launchFetch(player, perched);
            } else {
                ps.launchTicks = 0;
            }
            return;
        }
        if (!glove || player.isInWater() || player.isShiftKeyDown() || !player.getPassengers().isEmpty()) return;
        for (BHCreatureEntity bird : player.level().getEntitiesOfClass(BHCreatureEntity.class,
                player.getBoundingBox().inflate(10.0D),
                candidate -> "ichtyornis".equals(candidate.getSpeciesId()) && candidate.isAlive()
                        && candidate.isTame() && !candidate.isBaby()
                        && player.getUUID().equals(candidate.getOwnerUUID())
                        && !candidate.isPassenger() && candidate.getPassengers().isEmpty())) {
            State state = STATES.get(bird.getUUID());
            if (state != null && state.mode != Mode.GROUND && state.mode != Mode.CRUISE) continue;
            if (state != null && state.mode == Mode.CRUISE) land(bird, state, player.level().getGameTime());
            bird.getNavigation().stop(); bird.setNoAi(true); bird.setNoGravity(false);
            bird.setDeltaMovement(Vec3.ZERO);
            if (bird.startRiding(player, true)) {
                bird.setIchtAir(false); bird.setIchtState(0);
            } else {
                bird.setNoAi(false);
            }
            break;
        }
    }

    public static void onPlayerAttack(Player player, Entity target) {
        if (player.level().isClientSide || !hasGlove(player) || !(target instanceof LivingEntity living)
                || !living.isAlive()) return;
        BHCreatureEntity bird = perchedBird(player);
        if (bird == null || "ichtyornis".equals(living instanceof BHCreatureEntity c ? c.getSpeciesId() : "")) return;
        bird.stopRiding(); bird.setNoGravity(false); bird.setNoAi(false);
        bird.setIchtAir(false); bird.setIchtState(0); bird.setTarget(living);
        State s = STATES.computeIfAbsent(bird.getUUID(), ignored -> new State());
        s.mode = Mode.ATTACK; s.attackUntil = bird.level().getGameTime() + 200L;
        s.nextAirTick = s.attackUntil;
    }

    public static void onAttackHit(BHCreatureEntity bird) {
        ATTACK_ANIM_UNTIL.put(bird.getUUID(), bird.level().getGameTime() + 14L);
        bird.setIchtAttacking(true);
    }

    public static void onDeath(BHCreatureEntity bird) {
        State s = STATES.remove(bird.getUUID());
        ATTACK_ANIM_UNTIL.remove(bird.getUUID());
        if (s == null) return;
        LivingEntity fish = heldFish(bird, s);
        if (fish != null && fish.isAlive()) {
            fish.stopRiding(); fish.removeTag("ichty_taken");
            if (fish instanceof Mob mob) mob.setNoAi(false);
        }
    }

    private static void tickBabyCall(BHCreatureEntity bird, State s, long now) {
        if (!bird.onGround() || bird.isPassenger()) return;
        if (s.nextBabyCall == 0L) s.nextBabyCall = now + 100L + bird.getRandom().nextInt(200);
        if (now >= s.nextBabyCall) {
            s.nextBabyCall = now + 400L;
            if (bird.getRandom().nextFloat() <= 0.75F) {
                bird.setIchtCalling(true);
                bird.level().playSound(null, bird.blockPosition(), SoundEvents.PARROT_IMITATE_CHICKEN,
                        SoundSource.NEUTRAL, 0.8F, 1.4F);
                if (bird.level() instanceof ServerLevel server) {
                    server.sendParticles(ParticleTypes.NOTE, bird.getX(), bird.getY() + 0.6D, bird.getZ(),
                            2, 0.2D, 0.2D, 0.2D, 0.0D);
                }
                s.callUntil = now + 52L;
            }
        }
        if (s.callUntil > 0L && now >= s.callUntil) {
            s.callUntil = 0L; bird.setIchtCalling(false);
        }
    }

    private static boolean canCruise(BHCreatureEntity bird) {
        return bird.isAlive() && !bird.isBaby() && !bird.isOrderedToSit()
                && !bird.isPassenger() && bird.getPassengers().isEmpty() && !bird.isLeashed();
    }

    private static void startCruise(BHCreatureEntity bird, State s) {
        s.mode = Mode.CRUISE; s.t = 0; s.cruiseLength = 300 + bird.getRandom().nextInt(201);
        Vec3 look = bird.getLookAngle(); s.yaw = Math.atan2(look.z, look.x); s.turn = 0.0D; s.nextAirTick = 0L;
        bird.getNavigation().stop(); bird.setNoAi(true); bird.setNoGravity(true);
        bird.setIchtAir(true); bird.setIchtState(0);
    }

    private static void land(BHCreatureEntity bird, State s, long now) {
        s.mode = Mode.GROUND; s.t = 0; s.nextAirTick = now + 120L + bird.getRandom().nextInt(121);
        s.fetch = false; s.prey = null;
        bird.setIchtAir(false); bird.setIchtState(0); bird.setIchtEating(false);
        bird.setNoAi(false); bird.setNoGravity(false); bird.setTarget(null); bird.getNavigation().stop();
        bird.setDeltaMovement(bird.getDeltaMovement().scale(0.35D));
    }

    private static void tickCruise(BHCreatureEntity bird, State s, long now) {
        s.t++;
        double ground = Double.NaN; boolean waterBelow = false;
        BlockPos origin = bird.blockPosition();
        for (int dy = 0; dy <= 16; dy++) {
            BlockPos pos = origin.below(dy); var block = bird.level().getBlockState(pos);
            if (block.isAir() && bird.level().getFluidState(pos).isEmpty()) continue;
            ground = pos.getY() + 1.0D; waterBelow = bird.level().getFluidState(pos).is(FluidTags.WATER); break;
        }
        if (s.t > s.cruiseLength && !Double.isNaN(ground) && !waterBelow) { land(bird, s, now); return; }
        double vy = Double.isNaN(ground) ? -0.04D : clamp((ground + 5.0D - bird.getY()) * 0.08D, -0.1D, 0.25D);
        if (bird.isInWater()) vy = 0.4D;
        if (s.t % 50 == 0) s.turn = (bird.getRandom().nextDouble() - 0.5D) * 0.05D;
        s.yaw += s.turn;
        if (bird.getOwner() instanceof Player owner && owner.level() == bird.level()
                && horizontalDistance(bird.position(), owner.position()) > 8.0D) {
            s.yaw = Math.atan2(owner.getZ() - bird.getZ(), owner.getX() - bird.getX());
            vy = Math.max(vy, clamp((owner.getY() + 3.0D - bird.getY()) * 0.05D, -0.1D, 0.25D));
        }
        double nx = Math.cos(s.yaw), nz = Math.sin(s.yaw);
        BlockPos ahead = BlockPos.containing(bird.getX() + nx * 2.5D, bird.getY(), bird.getZ() + nz * 2.5D);
        if (!bird.level().getBlockState(ahead).isAir() && bird.level().getFluidState(ahead).isEmpty()) {
            s.yaw += 0.25D; vy = 0.32D; nx = Math.cos(s.yaw); nz = Math.sin(s.yaw);
        }
        steer(bird, new Vec3(nx * 0.45D, vy, nz * 0.45D), 0.3D);
        bird.setIchtAir(true); bird.setIchtState(0);
    }

    private static void tickSearch(BHCreatureEntity bird, State s, long now) {
        if (s.owner != null && (now > s.fetchUntil || playerByUUID(bird, s.owner) == null)) {
            endFetch(bird, s, null); return;
        }
        s.t++;
        if (s.boostTicks > 0) {
            s.boostTicks--;
            steer(bird, new Vec3(s.view.x * 1.1D, s.view.y * 1.1D + 0.04D, s.view.z * 1.1D), 0.5D);
            bird.setIchtState(0); return;
        }
        if (s.t % 6 == 0) {
            LivingEntity prey = findPrey(bird, 32.0D);
            if (prey != null) { beginRise(bird, s, prey); return; }
        }
        double top = waterTop(bird, bird.position());
        double targetY = Double.isNaN(top) ? bird.getY() : top + 7.0D;
        double vy = clamp((targetY - bird.getY()) * 0.06D, -0.18D, 0.12D);
        steer(bird, new Vec3(s.dir.x * 0.5D, vy, s.dir.z * 0.5D), 0.25D);
        bird.setIchtState(0);
        if (s.owner != null) {
            Player owner = playerByUUID(bird, s.owner);
            if (owner != null && horizontalDistance(bird.position(), owner.position()) > 70.0D) endFetch(bird, s, null);
        }
    }

    private static void beginRise(BHCreatureEntity bird, State s, LivingEntity prey) {
        s.mode = Mode.RISE; s.prey = prey; s.t = 0; s.riseFrom = bird.getY(); s.noGlide = false;
        bird.setIchtState(0);
    }

    private static void tickRise(BHCreatureEntity bird, State s) {
        s.t++;
        LivingEntity prey = s.prey;
        if (prey == null || !prey.isAlive() || !isPrey(prey)) {
            s.prey = null;
            if (s.owner != null) { s.mode = Mode.SEARCH; s.t = 0; } else giveUp(s);
            return;
        }
        double dx = prey.getX() - bird.getX(), dz = prey.getZ() - bird.getZ();
        double d = Math.max(0.001D, Math.hypot(dx, dz));
        steer(bird, new Vec3(dx / d * 0.08D, 0.3D, dz / d * 0.08D), 0.5D);
        bird.setIchtState(0);
        if (bird.getY() - s.riseFrom >= 3.0D || s.t > 40) {
            s.mode = Mode.DIVE; s.diveTicks = 0; s.noGlide = bird.getY() - s.riseFrom < 3.0D;
            s.pushTicks = s.noGlide ? 0 : 8;
        }
    }

    private static void tickDive(BHCreatureEntity bird, State s, long now) {
        s.diveTicks++;
        LivingEntity prey = s.prey;
        if (prey == null || !prey.isAlive() || !isPrey(prey) || s.diveTicks > 100) {
            s.prey = null;
            if (s.owner != null) { s.mode = Mode.SEARCH; s.t = 0; } else giveUp(s);
            return;
        }
        Vec3 aim = prey.position().add(0.0D, 0.45D, 0.0D);
        double dist = bird.position().distanceTo(aim);
        double speed = clamp(0.5D + s.diveTicks * 0.012D, 0.5D, 0.68D);
        double push = s.pushTicks > 0 ? 0.3D * (s.pushTicks-- / 8.0D) : 0.0D;
        steer(bird, toward(bird.position(), aim, speed + push), push > 0.0D ? 0.6D : 0.4D);
        bird.setIchtState(s.noGlide ? 0 : 2);
        boolean near = horizontalDistance(bird.position(), aim) <= 2.5D && Math.abs(bird.getY() - aim.y) <= 2.5D;
        if ((dist < 1.5D || near) && !grab(bird, s, prey, now)) {
            s.prey = null;
            if (s.owner != null) { s.mode = Mode.SEARCH; s.t = 0; } else giveUp(s);
        }
    }

    private static boolean grab(BHCreatureEntity bird, State s, LivingEntity fish, long now) {
        if (fish == null || !fish.isAlive() || !bird.getPassengers().isEmpty()) return false;
        fish.addTag("ichty_taken");
        fish.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 400, 0, false, false, false));
        if (fish instanceof Mob mob) mob.setNoAi(true);
        if (!fish.startRiding(bird, true)) s.held = fish;
        if (s.owner == null && bird.isTame()) {
            s.owner = bird.getOwnerUUID(); s.fetch = s.owner != null; s.fetchUntil = now + 600L;
        }
        if (s.owner != null) { s.mode = Mode.CLIMB; s.fetchUntil = Math.max(s.fetchUntil, now + 600L); }
        else { s.mode = Mode.LIFT; s.t = 0; }
        bird.level().playSound(null, bird.blockPosition(), SoundEvents.PLAYER_SPLASH,
                SoundSource.NEUTRAL, 0.8F, 1.2F);
        bird.setIchtState(0);
        return true;
    }

    private static void giveUp(State s) { s.mode = Mode.RETREAT; s.prey = null; s.t = 0; }

    private static void tickRetreat(BHCreatureEntity bird, State s, long now) {
        s.t++;
        boolean low = bird.isInWater() || waterAt(bird, bird.position())
                || waterAt(bird, bird.position().add(0.0D, -2.0D, 0.0D));
        Vec3 look = bird.getLookAngle();
        steer(bird, new Vec3(look.x * 0.15D, low || s.t < 14 ? 0.36D : 0.12D, look.z * 0.15D), 0.5D);
        bird.setIchtState(0);
        if ((s.t > 18 && !low) || s.t > 100) {
            HUNT_COOLDOWNS.put(bird.getUUID(), now + 300L); endCycle(bird, s, now);
        }
    }

    private static void tickClimb(BHCreatureEntity bird, State s, long now) {
        s.t++;
        boolean wet = bird.isInWater() || waterAt(bird, bird.position());
        steer(bird, new Vec3(0.0D, wet || s.t < 14 ? 0.34D : 0.12D, 0.0D), 0.4D);
        bird.setIchtState(0);
        if (s.t > 18 && !wet) { s.mode = Mode.CARRY; s.carryStart = now; }
    }

    private static void tickCarry(BHCreatureEntity bird, State s, long now) {
        LivingEntity fish = heldFish(bird, s);
        if (fish == null || !fish.isAlive()) { endFetch(bird, s, null); return; }
        Player owner = s.owner == null ? null : playerByUUID(bird, s.owner);
        if (owner == null) { endFetch(bird, s, null); return; }
        Vec3 look = owner.getLookAngle();
        double h = Math.max(0.001D, Math.hypot(look.x, look.z));
        Vec3 front = owner.position().add(look.x / h * 1.6D, 0.2D, look.z / h * 1.6D);
        Vec3 goal = new Vec3(front.x, owner.getY() + 2.0D, front.z);
        Vec3 desired = toward(bird.position(), goal, clamp(bird.position().distanceTo(goal) * 0.12D, 0.2D, 0.55D));
        boolean low = waterAt(bird, bird.position().add(0.0D, -1.5D, 0.0D));
        BlockPos ahead = BlockPos.containing(bird.getX() + desired.x * 4.0D, bird.getY(), bird.getZ() + desired.z * 4.0D);
        boolean wall = !bird.level().getBlockState(ahead).isAir() && bird.level().getFluidState(ahead).isEmpty();
        if (low || wall) desired = new Vec3(desired.x, Math.max(desired.y, 0.32D), desired.z);
        steer(bird, desired, 0.4D); bird.setIchtState(0);
        boolean close = horizontalDistance(bird.position(), owner.position()) <= 4.0D
                && Math.abs(bird.getY() - owner.getY()) < 4.0D;
        if (close || now - s.carryStart > 460L) {
            releaseFish(bird, s, fish, owner);
            bird.level().playSound(null, bird.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.8F, 1.1F);
            HUNT_COOLDOWNS.put(bird.getUUID(), now + 400L); endCycle(bird, s, now);
        }
    }

    private static void tickLift(BHCreatureEntity bird, State s, long now) {
        s.t++;
        if (heldFish(bird, s) == null) { endCycle(bird, s, now); return; }
        Vec3 look = bird.getLookAngle();
        steer(bird, new Vec3(look.x * 0.1D, bird.isInWater() ? 0.34D : 0.14D, look.z * 0.1D), 0.4D);
        bird.setIchtState(0);
        if (s.t >= 60) { s.mode = Mode.EAT; s.t = 0; }
    }

    private static void tickEat(BHCreatureEntity bird, State s, long now) {
        s.t++;
        steer(bird, new Vec3(0.0D, 0.02D, 0.0D), 0.4D);
        bird.setIchtState(0);
        if (s.t == 1) bird.setIchtEating(true);
        if (s.t == 50) {
            LivingEntity fish = heldFish(bird, s);
            if (fish != null) { fish.stopRiding(); fish.discard(); }
            s.held = null; bird.heal(4.0F);
            bird.level().playSound(null, bird.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.8F, 1.2F);
        }
        if (s.t >= 78) { HUNT_COOLDOWNS.put(bird.getUUID(), now + 400L); endCycle(bird, s, now); }
    }

    private static void tickBabyCall(BHCreatureEntity bird, State s, long now) {
        if (!bird.onGround() || bird.isPassenger()) return;
        if (s.nextBabyCall == 0L) s.nextBabyCall = now + 100L + bird.getRandom().nextInt(200);
        if (now >= s.nextBabyCall) {
            s.nextBabyCall = now + 400L;
            if (bird.getRandom().nextFloat() <= 0.75F) {
                bird.setIchtCalling(true);
                bird.level().playSound(null, bird.blockPosition(), SoundEvents.PARROT_IMITATE_CHICKEN,
                        SoundSource.NEUTRAL, 0.8F, 1.4F);
                if (bird.level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.NOTE,
                        bird.getX(), bird.getY() + 0.6D, bird.getZ(), 2, 0.2D, 0.2D, 0.2D, 0.0D);
                s.callUntil = now + 52L;
            }
        }
        if (s.callUntil > 0L && now >= s.callUntil) { s.callUntil = 0L; bird.setIchtCalling(false); }
    }

    private static void holdFallbackFish(BHCreatureEntity bird, State s) {
        if (s.held == null || !s.held.isAlive()) return;
        Vec3 look = bird.getLookAngle();
        s.held.teleportTo(bird.getX() + look.x * 0.55D, bird.getY() + 0.45D, bird.getZ() + look.z * 0.55D);
        s.held.setDeltaMovement(Vec3.ZERO); s.held.hurtMarked = true;
    }

    private static LivingEntity heldFish(BHCreatureEntity bird, State s) {
        for (Entity passenger : bird.getPassengers()) if (passenger instanceof LivingEntity living) return living;
        return s.held;
    }

    private static void releaseFish(BHCreatureEntity bird, State s, LivingEntity fish, Player owner) {
        if (fish == null || !fish.isAlive()) return;
        fish.removeTag("ichty_taken"); fish.stopRiding();
        if (fish instanceof Mob mob) mob.setNoAi(false);
        if (fish instanceof BHCreatureEntity c) c.removeTag("thoracopterus_carried");
        s.held = null;
        if (owner != null) {
            Vec3 look = owner.getLookAngle(); double h = Math.max(0.001D, Math.hypot(look.x, look.z));
            fish.teleportTo(owner.getX() + look.x / h * 1.6D, owner.getY() + 0.2D, owner.getZ() + look.z / h * 1.6D);
        }
    }

    private static void endFetch(BHCreatureEntity bird, State s, Player owner) {
        LivingEntity fish = heldFish(bird, s);
        if (fish != null) releaseFish(bird, s, fish, owner);
        endCycle(bird, s, nowOf(bird));
    }

    private static void endCycle(BHCreatureEntity bird, State s, long now) {
        STATES.remove(bird.getUUID());
        bird.setIchtEating(false); bird.setIchtState(0);
        bird.setNoAi(false); bird.setNoGravity(false); bird.setIchtAir(true);
        State cruise = new State(); cruise.mode = Mode.CRUISE;
        cruise.cruiseLength = 300 + bird.getRandom().nextInt(201);
        Vec3 look = bird.getLookAngle(); cruise.yaw = Math.atan2(look.z, look.x);
        STATES.put(bird.getUUID(), cruise);
    }

    private static LivingEntity findPrey(BHCreatureEntity bird, double range) {
        return bird.level().getEntitiesOfClass(LivingEntity.class, bird.getBoundingBox().inflate(range),
                candidate -> candidate != bird && isPrey(candidate) && candidate.isInWater() && isShallow(candidate))
                .stream().min((a, b) -> Double.compare(bird.distanceToSqr(a), bird.distanceToSqr(b))).orElse(null);
    }

    private static boolean isPrey(LivingEntity fish) {
        if (!fish.isAlive() || fish.getTags().contains("ichty_taken")) return false;
        String id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(fish.getType()).getPath();
        if (DENIED_PREY.contains(id)) return false;
        return (fish instanceof AbstractFish || Set.of("sabertooth_salmon", "palaeoniscum", "sacabambaspis").contains(id))
                && fish.getMaxHealth() <= 12.0F;
    }

    private static boolean isShallow(LivingEntity fish) {
        BlockPos origin = fish.blockPosition();
        for (int dy = 0; dy <= 6; dy++) {
            if (!fish.level().getFluidState(origin.above(dy)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    private static void startFetch(Player player, BHCreatureEntity bird) {
        Vec3 view = player.getLookAngle().normalize();
        bird.stopRiding(); bird.setNoAi(true); bird.setNoGravity(true); bird.setIchtAir(true); bird.setIchtState(0);
        bird.setDeltaMovement(view.scale(0.9D).add(0.0D, 0.15D, 0.0D)); bird.hurtMarked = true;
        State s = new State(); s.mode = Mode.SEARCH; s.fetch = true; s.owner = player.getUUID();
        s.fetchUntil = bird.level().getGameTime() + 600L; s.view = view;
        double h = Math.max(0.001D, Math.hypot(view.x, view.z));
        s.dir = new Vec3(view.x / h, 0.0D, view.z / h); s.boostTicks = 8;
        STATES.put(bird.getUUID(), s);
        bird.level().playSound(null, bird.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH,
                SoundSource.NEUTRAL, 0.6F, 1.3F);
    }

    private static void releasePerch(Player player, BHCreatureEntity bird) {
        bird.stopRiding(); bird.setNoAi(false); bird.setNoGravity(false);
        Vec3 look = player.getLookAngle();
        bird.moveTo(player.getX() - look.x * 1.2D, player.getY() + 0.1D,
                player.getZ() - look.z * 1.2D, player.getYRot(), 0.0F);
        bird.setDeltaMovement(Vec3.ZERO); bird.hurtMarked = true;
    }

    private static BHCreatureEntity perchedBird(Player player) {
        for (Entity passenger : player.getPassengers()) {
            if (passenger instanceof BHCreatureEntity b && "ichtyornis".equals(b.getSpeciesId())) return b;
        }
        return null;
    }

    private static boolean hasGlove(Player p) {
        return isGlove(p.getMainHandItem()) || isGlove(p.getOffhandItem());
    }

    private static boolean isGlove(ItemStack stack) {
        return !stack.isEmpty() && "clawed_glove".equals(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
    }

    private static boolean offeredFood(BHCreatureEntity bird) {
        for (Player player : bird.level().getEntitiesOfClass(Player.class, bird.getBoundingBox().inflate(9.0D))) {
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).getPath();
            if (FOOD_ITEMS.contains(id)) return true;
        }
        return false;
    }

    private static void steer(BHCreatureEntity bird, Vec3 desired, double gain) {
        Vec3 current = bird.getDeltaMovement();
        Vec3 velocity = current.add(desired.subtract(current).scale(gain));
        bird.setDeltaMovement(velocity);
        double horizontal = Math.hypot(velocity.x, velocity.z);
        if (horizontal > 0.02D) {
            bird.setYRot((float) (Math.atan2(-velocity.x, velocity.z) * 180.0D / Math.PI));
            bird.setXRot((float) clamp(-Math.atan2(velocity.y, horizontal) * 180.0D / Math.PI, -60.0D, 75.0D));
        }
        bird.hurtMarked = true;
    }

    private static Vec3 toward(Vec3 from, Vec3 to, double speed) {
        return to.subtract(from).normalize().scale(speed);
    }

    private static boolean waterAt(BHCreatureEntity bird, Vec3 pos) {
        return bird.level().getFluidState(BlockPos.containing(pos)).is(FluidTags.WATER);
    }

    private static double waterTop(BHCreatureEntity bird, Vec3 loc) {
        BlockPos origin = BlockPos.containing(loc);
        for (int dy = 0; dy >= -24; dy--) {
            BlockPos pos = origin.offset(0, dy, 0);
            if (!bird.level().getFluidState(pos).is(FluidTags.WATER)) continue;
            int y = pos.getY();
            while (bird.level().getFluidState(new BlockPos(pos.getX(), y + 1, pos.getZ())).is(FluidTags.WATER)) y++;
            return y + 1.0D;
        }
        return Double.NaN;
    }

    private static Player playerByUUID(BHCreatureEntity bird, UUID id) {
        return bird.level() instanceof ServerLevel server ? server.getPlayerByUUID(id) : null;
    }

    private static long nowOf(BHCreatureEntity bird) { return bird.level().getGameTime(); }
    private static double horizontalDistance(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }
    private static double clamp(double value, double min, double max) { return Math.max(min, Math.min(max, value)); }

    private enum Mode { GROUND, CRUISE, SEARCH, RISE, DIVE, RETREAT, CLIMB, CARRY, LIFT, EAT, ATTACK }

    private static final class State {
        private Mode mode = Mode.GROUND;
        private long nextAirTick;
        private long nextBabyCall;
        private long callUntil;
        private long fetchUntil;
        private long carryStart;
        private long attackUntil;
        private int t, cruiseLength, boostTicks, diveTicks, pushTicks;
        private double riseFrom, yaw, turn;
        private boolean noGlide, fetch;
        private UUID owner;
        private Vec3 view = Vec3.ZERO, dir = Vec3.ZERO;
        private LivingEntity prey, held;
    }

    private static final class PlayerState {
        private int launchTicks;
    }
}
