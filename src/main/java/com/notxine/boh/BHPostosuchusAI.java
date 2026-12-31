package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BHPostosuchusAI {
    private static final Map<UUID, State> STATES = new HashMap<>();

    private BHPostosuchusAI() {
    }

    public static void markPrey(LivingEntity entity) {
        if (entity instanceof Player || !entity.isAlive()) {
            return;
        }
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        boolean largeAdult = SetLargeAdults.contains(id)
                && !(entity instanceof AgeableMob ageable && ageable.isBaby());
        if ("both:postosuchus".equals(id)) {
            entity.removeTag("presa_postosuchus");
        } else if (largeAdult) {
            entity.removeTag("presa_postosuchus");
        } else {
            entity.addTag("presa_postosuchus");
        }
    }

    private static final java.util.Set<String> SetLargeAdults = java.util.Set.of(
            "both:postosuchus", "boh:archelon", "boh:dunkleosteus", "boh:pleciosaurus",
            "both:gallimimus", "both:gran_alca", "both:huehuecanauhtlus", "boh:lambeosaurus",
            "both:maip", "both:majungasaurus", "boh:hutaraptor",
            "minecraft:iron_golem", "minecraft:ravager", "minecraft:warden", "minecraft:wither",
            "minecraft:ender_dragon", "minecraft:ghast", "minecraft:happy_ghast",
            "minecraft:elder_guardian", "minecraft:enderman", "minecraft:sniffer",
            "minecraft:camel", "minecraft:hoglin", "minecraft:zoglin", "minecraft:horse",
            "minecraft:donkey", "minecraft:mule", "minecraft:llama", "minecraft:trader_llama",
            "minecraft:polar_bear", "minecraft:panda"
    );

    public static void tick(BHCreatureEntity posto) {
        if (posto.level().isClientSide || !posto.isAlive()) {
            return;
        }
        long now = posto.level().getGameTime();
        State state = STATES.computeIfAbsent(posto.getUUID(), ignored -> new State());

        if (state.roarUntil > now) {
            posto.setPostoRoaring(true);
            posto.setNoAi(true);
            posto.setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (state.roarUntil > 0L) {
            state.roarUntil = 0L;
            posto.setPostoRoaring(false);
            posto.setNoAi(false);
        }

        if (state.shakeUntil > now) {
            posto.setPostoShaking(true);
            if (posto.tickCount % 2 == 0 && posto.level() instanceof ServerLevel server) {
                int count = posto.isBaby() ? 3 : 8;
                server.sendParticles(ParticleTypes.SPLASH, posto.getX(), posto.getY() + 0.2D, posto.getZ(),
                        count, posto.isBaby() ? 0.4D : 1.0D, posto.isBaby() ? 0.25D : 0.6D,
                        posto.isBaby() ? 0.4D : 1.0D, 0.02D);
            }
            return;
        }
        if (state.shakeUntil > 0L) {
            state.shakeUntil = 0L;
            posto.setPostoShaking(false);
        }

        boolean inWater = posto.isInWater();
        boolean sleepAllowed = isSiesta(posto) && posto.onGround() && !inWater
                && posto.getTarget() == null && now - state.lastHurt > 400L;
        if (posto.isPostoSleeping() && !sleepAllowed) {
            posto.setPostoSleeping(false);
            posto.setNoAi(false);
        } else if (!posto.isPostoSleeping() && sleepAllowed) {
            posto.setPostoSleeping(true);
            posto.setNoAi(true);
            posto.getNavigation().stop();
            posto.setDeltaMovement(Vec3.ZERO);
        }
        if (posto.isPostoSleeping()) {
            return;
        }

        if (!posto.isBaby() && now % 10L == 0L) {
            LivingEntity prey = findPrey(posto);
            if (prey != null) {
                posto.setTarget(prey);
                if (state.lastPrey == null || !state.lastPrey.equals(prey.getUUID())) {
                    if (now >= state.nextRoar && posto.onGround() && !inWater
                            && state.roarUntil == 0L && state.shakeUntil == 0L) {
                        state.lastPrey = prey.getUUID();
                        state.nextRoar = now + 600L;
                        state.roarUntil = now + 55L;
                        posto.setPostoRoaring(true);
                        posto.setNoAi(true);
                        posto.getNavigation().stop();
                        posto.setDeltaMovement(Vec3.ZERO);
                        posto.level().playSound(null, posto.blockPosition(), SoundEvents.RAVAGER_ROAR,
                                SoundSource.HOSTILE, 1.4F, 0.8F + posto.getRandom().nextFloat() * 0.2F);
                        return;
                    }
                }
            } else {
                state.lastPrey = null;
                if (posto.getTarget() != null && !posto.getTarget().isAlive()) {
                    posto.setTarget(null);
                }
            }
        }

        LivingEntity target = posto.getTarget();
        boolean runningOnWater = false;
        if (!posto.isBaby() && target != null && target.isAlive()
                && state.shakeUntil == 0L && !posto.isPostoRoaring()) {
            double surface = waterSurface(posto);
            if (!Double.isNaN(surface)) {
                double dx = target.getX() - posto.getX();
                double dz = target.getZ() - posto.getZ();
                double distance = Math.hypot(dx, dz);
                if (distance > 2.0D && target.getY() > surface - 1.5D) {
                    runningOnWater = true;
                    posto.setNoAi(true);
                    double nx = dx / Math.max(0.001D, distance);
                    double nz = dz / Math.max(0.001D, distance);
                    double vertical = Math.max(-0.2D, Math.min(0.35D, (surface + 0.05D - posto.getY()) * 0.5D));
                    posto.setDeltaMovement(nx * 0.3D, vertical, nz * 0.3D);
                    posto.setYRot((float) (-Math.atan2(nx, nz) * 180.0D / Math.PI));
                    posto.hurtMarked = true;
                    if (posto.level() instanceof ServerLevel server) {
                        server.sendParticles(ParticleTypes.SPLASH,
                                posto.getX(), posto.getY() + 0.1D, posto.getZ(),
                                16, 0.8D, 0.35D, 0.8D, 0.0D);
                        server.sendParticles(ParticleTypes.SPLASH,
                                posto.getX(), posto.getY() + 0.2D, posto.getZ(),
                                2, 0.8D, 0.4D, 0.8D, 0.0D);
                        if (posto.tickCount % 3 == 0) {
                            for (int i = 1; i <= 4; i++) {
                                server.sendParticles(ParticleTypes.SPLASH,
                                        posto.getX() - nx * i * 0.7D, posto.getY() + 0.15D,
                                        posto.getZ() - nz * i * 0.7D, 3,
                                        0.35D, 0.15D, 0.35D, 0.0D);
                            }
                        }
                    }
                }
            }
        }
        posto.setPostoWaterRunning(runningOnWater);
        if (!runningOnWater && state.running) {
            posto.setNoAi(false);
        }
        state.running = runningOnWater;

        if (inWater && !runningOnWater) {
            state.wasWet = true;
        } else if (state.wasWet && posto.onGround() && !inWater && !runningOnWater) {
            state.wasWet = false;
            state.shakeUntil = now + 30L;
            posto.setPostoShaking(true);
            posto.level().playSound(null, posto.blockPosition(), SoundEvents.PLAYER_SPLASH,
                    SoundSource.NEUTRAL, 1.0F, 0.8F);
        }

        if (!runningOnWater && (inWater || !Double.isNaN(waterSurface(posto)))
                && horizontalSpeed(posto) > 0.1D && posto.tickCount % 4 == 0
                && posto.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SPLASH,
                    posto.getX(), posto.getY() + 0.15D, posto.getZ(),
                    posto.isBaby() ? 4 : 10, 0.3D, 0.15D, 0.3D, 0.0D);
        }

        if (posto.isInWater() && !state.wasWet) {
            state.wasWet = true;
        }
    }

    public static void onDamaged(BHCreatureEntity posto) {
        State state = STATES.computeIfAbsent(posto.getUUID(), ignored -> new State());
        state.lastHurt = posto.level().getGameTime();
        if (posto.isPostoSleeping()) {
            posto.setPostoSleeping(false);
            posto.setNoAi(false);
        }
    }

    private static LivingEntity findPrey(BHCreatureEntity posto) {
        LivingEntity best = posto.level().getEntitiesOfClass(LivingEntity.class,
                posto.getBoundingBox().inflate(18.0D),
                candidate -> candidate != posto && candidate.isAlive()
                        && candidate.getTags().contains("presa_postosuchus"))
                .stream().min((a, b) -> Double.compare(posto.distanceToSqr(a), posto.distanceToSqr(b)))
                .orElse(null);

        Player player = posto.level().getEntitiesOfClass(Player.class, posto.getBoundingBox().inflate(18.0D),
                candidate -> candidate.isAlive() && !candidate.isCreative() && !candidate.isSpectator())
                .stream().min((a, b) -> Double.compare(posto.distanceToSqr(a), posto.distanceToSqr(b)))
                .orElse(null);
        if (best == null || player != null && posto.distanceToSqr(player) < posto.distanceToSqr(best)) {
            return player;
        }
        return best;
    }

    private static boolean isSiesta(BHCreatureEntity posto) {
        long time = Math.floorMod(posto.level().getDayTime(), 24000L);
        return time >= 5200L && time < 6800L;
    }

    private static double waterSurface(BHCreatureEntity posto) {
        double x = posto.getX(), y = posto.getY(), z = posto.getZ();
        int baseY = net.minecraft.util.Mth.floor(y - 0.3D);
        BlockPos base = BlockPos.containing(x, baseY, z);
        if (posto.level().getFluidState(base).is(FluidTags.WATER)) {
            int top = baseY;
            for (int i = 0; i < 2; i++) {
                if (!posto.level().getFluidState(new BlockPos(base.getX(), top + 1, base.getZ())).is(FluidTags.WATER)) {
                    break;
                }
                top++;
            }
            if (posto.level().getFluidState(new BlockPos(base.getX(), top + 1, base.getZ())).is(FluidTags.WATER)) {
                return Double.NaN;
            }
            double surface = top + 1.0D;
            return Math.abs(y - surface) < 1.3D ? surface : Double.NaN;
        }
        if (!posto.level().getFluidState(base.below()).is(FluidTags.WATER)) {
            return Double.NaN;
        }
        double surface = baseY;
        return Math.abs(y - surface) < 1.3D ? surface : Double.NaN;
    }

    private static double horizontalSpeed(BHCreatureEntity posto) {
        Vec3 velocity = posto.getDeltaMovement();
        return Math.hypot(velocity.x, velocity.z);
    }

    private static final class State {
        private UUID lastPrey;
        private long roarUntil;
        private long nextRoar;
        private long shakeUntil;
        private long lastHurt = Long.MIN_VALUE / 2L;
        private boolean wasWet;
        private boolean running;
    }
}
