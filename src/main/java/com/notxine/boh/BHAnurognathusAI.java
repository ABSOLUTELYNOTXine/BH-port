package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BHAnurognathusAI {
    private static final int NIGHT_START = 13000;
    private static final int NIGHT_END = 23000;
    private static final int AIR_MIN = 500;
    private static final int AIR_EXTRA = 300;
    private static final int GROUND_MIN = 160;
    private static final int GROUND_EXTRA = 120;
    private static final int SEEK_TIMEOUT = 300;
    private static final int HANG_MIN = 300;
    private static final int HANG_EXTRA = 300;
    private static final int FEED_TICKS = 40;
    private static final Set<String> FLOWERS = Set.of(
            "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip",
            "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower",
            "lily_of_the_valley", "torchflower", "sunflower", "lilac", "rose_bush", "peony"
    );
    private static final Set<String> TALL_FLOWERS = Set.of("sunflower", "lilac", "rose_bush", "peony");
    private static final Set<String> FLOWER_GROUND = Set.of("grass_block", "dirt", "podzol");
    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private BHAnurognathusAI() {
    }

    public static void tick(BHCreatureEntity mob) {
        if (mob.level().isClientSide || !mob.isAlive()) {
            return;
        }

        Level level = mob.level();
        long now = level.getGameTime();
        boolean night = isNight(level);
        State state = STATES.computeIfAbsent(mob.getUUID(), ignored -> initialState(mob, now, night));

        if (mob.isInWater()) {
            if (!mob.isAnuroSleeping() && !mob.isAnuroHanging()) {
                state.task = Task.NONE;
                mob.setAnuroClimbing(false);
                mob.setAnuroEating(false);
                mob.setAnuroAir(true);
                mob.setNoAi(true);
                mob.setNoGravity(true);
                escapeWater(mob);
            }
            return;
        }

        if (mob.isAnuroSleeping() || mob.isAnuroHanging()) {
            tickResting(mob, state, now, night);
            return;
        }

        if (mob.isAnuroClimbing()) {
            tickClimbTree(mob, state, now, night);
            return;
        }

        if (state.task != Task.NONE) {
            tickTask(mob, state, now, night);
            return;
        }

        if (mob.isAnuroAir()) {
            if (now >= state.phaseUntil) {
                switchToGround(mob, state, now, night);
                return;
            }
            tickFlight(mob, state, now);
            if (now >= state.nextPollinate) {
                FlowerTarget flower = findFlower(level, mob.blockPosition(), 10);
                state.nextPollinate = now + (flower == null ? 80L : 200L);
                if (flower != null) {
                    state.task = Task.FEED;
                    state.target = flower.position;
                    state.flowerId = flower.blockId;
                    state.feedUntil = 0L;
                    mob.setAnuroEating(true);
                }
            }
            return;
        }

        if (now >= state.phaseUntil) {
            switchToAir(mob, state, now, night);
            return;
        }

        if (!state.triedTree && mob.onGround() && now - state.phaseSince > 40L && now >= state.cooldownUntil) {
            state.triedTree = true;
            double treeChance = night ? 0.45D : 0.90D;
            if (mob.getRandom().nextDouble() < treeChance) {
                TreeTarget tree = findTree(level, mob);
                if (tree != null) {
                    state.task = Task.WALK_TREE;
                    state.tree = tree;
                    state.taskStart = now;
                    mob.setNoAi(true);
                    mob.setNoGravity(false);
                    mob.setAnuroAir(false);
                    mob.getNavigation().stop();
                    return;
                }
                if (!night) {
                    Vec3 ceiling = findCeiling(level, mob);
                    if (ceiling != null) {
                        state.task = Task.SLEEP_SEEK;
                        state.target = ceiling;
                        state.taskStart = now;
                        mob.setAnuroAir(true);
                        mob.setNoAi(true);
                        mob.setNoGravity(true);
                        return;
                    }
                }
            }
            if (!night) {
                state.triedTree = false;
                state.phaseSince = now;
            }
        }
    }

    public static void onDamaged(BHCreatureEntity mob) {
        if (mob.isAnuroSleeping() || mob.isAnuroHanging()) {
            wake(mob);
        } else {
            State state = STATES.get(mob.getUUID());
            if (state != null) {
                state.task = Task.NONE;
                mob.setAnuroEating(false);
                mob.setAnuroClimbing(false);
                mob.setAnuroAir(true);
                mob.setNoGravity(true);
                mob.setNoAi(true);
                state.phaseUntil = mob.level().getGameTime() + 100L;
                state.cooldownUntil = mob.level().getGameTime() + 60L;
            }
        }
    }

    private static State initialState(BHCreatureEntity mob, long now, boolean night) {
        State state = new State();
        state.initialized = true;
        state.air = mob.isAnuroAir() || !mob.isBaby();
        state.phaseSince = now;
        state.phaseUntil = now + duration(state.air, night, mob);
        state.nextPollinate = now + mob.getRandom().nextInt(80);
        if (state.air) {
            mob.setAnuroAir(true);
            mob.setNoAi(true);
            mob.setNoGravity(true);
        } else {
            mob.setAnuroAir(false);
            mob.setNoAi(false);
            mob.setNoGravity(false);
        }
        return state;
    }

    private static long duration(boolean air, boolean night, BHCreatureEntity mob) {
        if (air) {
            long value = AIR_MIN + mob.getRandom().nextInt(AIR_EXTRA + 1);
            return night ? value : Math.max(100L, value / 2L);
        }
        long value = GROUND_MIN + mob.getRandom().nextInt(GROUND_EXTRA + 1);
        return night ? value : value * 2L;
    }

    private static void switchToGround(BHCreatureEntity mob, State state, long now, boolean night) {
        state.task = Task.NONE;
        state.air = false;
        state.phaseSince = now;
        state.phaseUntil = now + duration(false, night, mob);
        state.triedTree = false;
        state.target = null;
        mob.setAnuroAir(false);
        mob.setAnuroClimbing(false);
        mob.setAnuroEating(false);
        mob.setNoAi(false);
        mob.setNoGravity(false);
        mob.getNavigation().stop();
    }

    private static void switchToAir(BHCreatureEntity mob, State state, long now, boolean night) {
        state.task = Task.NONE;
        state.air = true;
        state.phaseSince = now;
        state.phaseUntil = now + duration(true, night, mob);
        state.target = null;
        mob.setAnuroAir(true);
        mob.setAnuroClimbing(false);
        mob.setAnuroEating(false);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.getNavigation().stop();
        mob.level().playSound(null, mob.blockPosition(), SoundEvents.BAT_TAKEOFF,
                SoundSource.NEUTRAL, 0.5F, 1.0F + mob.getRandom().nextFloat() * 0.3F);
        state.flightTarget = null;
    }

    private static void tickResting(BHCreatureEntity mob, State state, long now, boolean night) {
        BlockPos above = mob.blockPosition().above();
        if (mob.level().getBlockState(above).isAir()) {
            wake(mob);
            return;
        }
        if (mob.isAnuroHanging()) {
            if (!night || now >= state.hangUntil) {
                wake(mob);
            }
        } else if (night && mob.tickCount % 10 == 0 && mob.getRandom().nextFloat() < 0.3F) {
            wake(mob);
        }
    }

    public static void wake(BHCreatureEntity mob) {
        State state = STATES.computeIfAbsent(mob.getUUID(), ignored -> new State());
        long now = mob.level().getGameTime();
        state.task = Task.NONE;
        state.phaseSince = now;
        state.phaseUntil = now + 100L + mob.getRandom().nextInt(100);
        state.cooldownUntil = now + 20L;
        state.flightTarget = null;
        mob.setAnuroSleeping(false);
        mob.setAnuroHanging(false);
        mob.setAnuroClimbing(false);
        mob.setAnuroEating(false);
        mob.setAnuroAir(true);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.getNavigation().stop();
        mob.level().playSound(null, mob.blockPosition(), SoundEvents.BAT_TAKEOFF,
                SoundSource.NEUTRAL, 0.5F, 1.0F);
    }

    private static void enterRest(BHCreatureEntity mob, State state, long now, boolean night) {
        state.task = Task.NONE;
        state.flightTarget = null;
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setNoGravity(true);
        mob.setNoAi(true);
        mob.setAnuroAir(false);
        mob.setAnuroClimbing(false);
        mob.setAnuroEating(false);
        mob.getNavigation().stop();
        if (night) {
            mob.setAnuroHanging(true);
            mob.setAnuroSleeping(false);
            state.hangUntil = now + HANG_MIN + mob.getRandom().nextInt(HANG_EXTRA + 1);
        } else {
            mob.setAnuroSleeping(true);
            mob.setAnuroHanging(false);
        }
        mob.setPos(state.restX, state.restY, state.restZ);
    }

    private static void tickFlight(BHCreatureEntity mob, State state, long now) {
        if (state.flightTarget == null || now % 30L == 0L
                || mob.position().distanceToSqr(state.flightTarget) < 1.44D) {
            state.flightTarget = randomFlightTarget(mob.level(), mob);
        }
        if (state.flightTarget != null) {
            steer(mob, state, state.flightTarget, 0.32D, 0.05D);
        }
    }

    private static Vec3 randomFlightTarget(Level level, BHCreatureEntity mob) {
        for (int i = 0; i < 10; i++) {
            int x = mob.blockPosition().getX() + mob.getRandom().nextInt(13) - mob.getRandom().nextInt(13);
            int z = mob.blockPosition().getZ() + mob.getRandom().nextInt(13) - mob.getRandom().nextInt(13);
            int y = mob.blockPosition().getY() + mob.getRandom().nextInt(6) - 2;
            for (int scan = 0; scan < 12; scan++) {
                BlockPos pos = new BlockPos(x, y + scan, z);
                if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()) {
                    return new Vec3(x + 0.5D, y + scan + 0.1D, z + 0.5D);
                }
            }
        }
        return null;
    }

    private static void steer(BHCreatureEntity mob, State state, Vec3 target, double speed, double wobble) {
        Vec3 pos = mob.position();
        double dx = target.x - pos.x, dy = target.y - pos.y, dz = target.z - pos.z;
        if (state.velocity == null) {
            state.velocity = mob.getDeltaMovement();
        }
        double vx = state.velocity.x + (clamp(dx, 1.0D) * speed - state.velocity.x) * 0.12D;
        double vy = state.velocity.y + (clamp(dy, 1.0D) * speed * 0.9D - state.velocity.y) * 0.15D;
        double vz = state.velocity.z + (clamp(dz, 1.0D) * speed - state.velocity.z) * 0.12D;
        double bob = Math.sin(mob.tickCount * 0.9D) * wobble
                + (mob.getRandom().nextDouble() - 0.5D) * wobble;
        state.velocity = new Vec3(vx, vy + bob + 0.03D, vz);
        mob.setDeltaMovement(state.velocity);
        mob.hurtMarked = true;
        if (Math.hypot(vx, vz) > 0.03D) {
            float yaw = (float) (-Math.atan2(vx, vz) * 180.0D / Math.PI);
            mob.setYRot(yaw);
            mob.setYHeadRot(yaw);
        }
    }

    private static void tickTask(BHCreatureEntity mob, State state, long now, boolean night) {
        if (now - state.taskStart > SEEK_TIMEOUT && state.task != Task.FEED) {
            finishTask(mob, state, now);
            return;
        }
        switch (state.task) {
            case WALK_TREE -> tickWalkTree(mob, state, now);
            case CLIMB_TREE -> tickClimbTree(mob, state, now, night);
            case SLEEP_SEEK -> {
                if (state.target == null) {
                    finishTask(mob, state, now);
                    return;
                }
                steer(mob, state, state.target, Math.min(0.32D, 0.08D + mob.position().distanceToSqr(state.target) * 0.1D), 0.02D);
                if (mob.position().distanceToSqr(state.target) < 0.49D) {
                    state.restX = state.target.x;
                    state.restY = state.target.y;
                    state.restZ = state.target.z;
                    enterRest(mob, state, now, false);
                }
            }
            case FEED -> tickFeed(mob, state, now);
            default -> state.task = Task.NONE;
        }
    }

    private static void tickWalkTree(BHCreatureEntity mob, State state, long now) {
        TreeTarget tree = state.tree;
        if (tree == null) {
            finishTask(mob, state, now);
            return;
        }
        Vec3 target = tree.basePosition;
        if (mob.position().distanceToSqr(target) < 0.49D) {
            state.task = Task.CLIMB_TREE;
            state.taskStart = now;
            mob.setAnuroClimbing(true);
            mob.setNoAi(true);
            mob.setNoGravity(true);
            mob.getNavigation().stop();
            return;
        }
        double dx = target.x - mob.getX();
        double dz = target.z - mob.getZ();
        double length = Math.max(0.001D, Math.hypot(dx, dz));
        Vec3 velocity = mob.getDeltaMovement();
        mob.setDeltaMovement(dx / length * 0.11D, velocity.y, dz / length * 0.11D);
        mob.hurtMarked = true;
        mob.setYRot((float) (-Math.atan2(dx, dz) * 180.0D / Math.PI));
    }

    private static void tickClimbTree(BHCreatureEntity mob, State state, long now, boolean night) {
        if (state.tree == null) {
            finishTask(mob, state, now);
            return;
        }
        TreeTarget tree = state.tree;
        double y = Math.min(tree.restY, mob.getY() + 0.05D);
        mob.setPos(tree.restX, y, tree.restZ);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.hurtMarked = true;
        mob.setAnuroClimbing(true);
        if (y >= tree.restY - 0.001D) {
            state.restX = tree.restX;
            state.restY = tree.restY;
            state.restZ = tree.restZ;
            enterRest(mob, state, now, night);
        }
    }

    private static void tickFeed(BHCreatureEntity mob, State state, long now) {
        if (state.target == null) {
            finishTask(mob, state, now);
            return;
        }
        if (state.feedUntil == 0L) {
            steer(mob, state, state.target, 0.08D, 0.02D);
            if (mob.position().distanceToSqr(state.target) < 0.49D) {
                state.feedUntil = now + FEED_TICKS;
                mob.setDeltaMovement(Vec3.ZERO);
            }
            return;
        }
        mob.setDeltaMovement(Vec3.ZERO);
        if (now % 10L == 0L && mob.level() instanceof net.minecraft.server.level.ServerLevel server) {
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    state.target.x, state.target.y - 0.2D, state.target.z,
                    1, 0.05D, 0.05D, 0.05D, 0.0D);
        }
        if (now >= state.feedUntil) {
            pollinate(mob, state);
            finishTask(mob, state, now);
        }
    }

    private static void pollinate(BHCreatureEntity mob, State state) {
        if (state.flowerId == null || mob.level().isClientSide) {
            return;
        }
        if (mob.level() instanceof net.minecraft.server.level.ServerLevel server) {
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    state.target.x, state.target.y, state.target.z,
                    4, 0.2D, 0.15D, 0.2D, 0.0D);
        }
        if (TALL_FLOWERS.contains(state.flowerId) || mob.getRandom().nextFloat() >= 0.15F) {
            return;
        }
        Block flower = BuiltInRegistries.BLOCK.get(new ResourceLocation("minecraft", state.flowerId));
        for (int i = 0; i < 8; i++) {
            int x = BlockPos.containing(state.target).getX() + mob.getRandom().nextInt(5) - 2;
            int z = BlockPos.containing(state.target).getZ() + mob.getRandom().nextInt(5) - 2;
            int y = BlockPos.containing(state.target).getY();
            BlockPos candidate = new BlockPos(x, y, z);
            BlockPos below = candidate.below();
            if (mob.level().getBlockState(candidate).isAir()) {
                String support = BuiltInRegistries.BLOCK.getKey(mob.level().getBlockState(below).getBlock()).getPath();
                if (FLOWER_GROUND.contains(support)) {
                    mob.level().setBlock(candidate, flower.defaultBlockState(), 3);
                    if (mob.level() instanceof net.minecraft.server.level.ServerLevel server) {
                        server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                x + 0.5D, y + 0.5D, z + 0.5D,
                                2, 0.1D, 0.1D, 0.1D, 0.0D);
                    }
                    return;
                }
            }
        }
    }

    private static void finishTask(BHCreatureEntity mob, State state, long now) {
        state.task = Task.NONE;
        state.tree = null;
        state.target = null;
        state.flightTarget = null;
        state.velocity = null;
        state.flowerId = null;
        state.feedUntil = 0L;
        state.cooldownUntil = now + 10L + mob.getRandom().nextInt(20);
        mob.setAnuroClimbing(false);
        mob.setAnuroEating(false);
        if (mob.isAnuroAir()) {
            mob.setNoGravity(true);
            mob.setNoAi(true);
        } else {
            mob.setNoGravity(false);
            mob.setNoAi(false);
        }
    }

    private static void escapeWater(BHCreatureEntity mob) {
        double dx = 0.0D, dz = 0.0D;
        BlockPos origin = mob.blockPosition();
        outer: for (int radius = 1; radius <= 12; radius++) {
            for (int[] side : new int[][] {{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}}) {
                int x = origin.getX() + side[0] * radius;
                int z = origin.getZ() + side[1] * radius;
                for (int y = origin.getY() + 2; y >= origin.getY() - 2; y--) {
                    if (!mob.level().getFluidState(new BlockPos(x, y, z)).isEmpty()) {
                        continue;
                    }
                    dx = side[0];
                    dz = side[1];
                    break outer;
                }
            }
        }
        double length = Math.max(1.0D, Math.hypot(dx, dz));
        mob.setDeltaMovement(dx / length * 0.2D, 0.35D, dz / length * 0.2D);
        mob.hurtMarked = true;
    }

    private static void startSleepSeek(BHCreatureEntity mob, State state, long now, Vec3 target) {
        state.task = Task.SLEEP_SEEK;
        state.taskStart = now;
        state.target = target;
        state.velocity = null;
        mob.setAnuroAir(true);
        mob.setAnuroEating(false);
        mob.setNoAi(true);
        mob.setNoGravity(true);
    }

    private static void startTreeSeek(BHCreatureEntity mob, State state, long now, TreeTarget tree) {
        state.task = Task.WALK_TREE;
        state.taskStart = now;
        state.tree = tree;
        mob.setAnuroAir(false);
        mob.setAnuroEating(false);
        mob.setAnuroClimbing(false);
        mob.setNoAi(true);
        mob.setNoGravity(false);
    }

    private static void startFeed(BHCreatureEntity mob, State state, long now, FlowerTarget flower) {
        state.task = Task.FEED;
        state.taskStart = now;
        state.target = flower.position;
        state.flowerId = flower.blockId;
        state.feedUntil = 0L;
        state.velocity = null;
        mob.setAnuroAir(true);
        mob.setAnuroEating(true);
        mob.setNoGravity(true);
        mob.setNoAi(true);
    }

    private static void searchGroundTask(BHCreatureEntity mob, State state, long now, boolean night) {
        TreeTarget tree = findTree(mob.level(), mob);
        if (tree != null) {
            startTreeSeek(mob, state, now, tree);
            return;
        }
        if (!night) {
            Vec3 ceiling = findCeiling(mob.level(), mob);
            if (ceiling != null) {
                startSleepSeek(mob, state, now, ceiling);
            }
        }
    }

    private static TreeTarget findTree(Level level, BHCreatureEntity mob) {
        BlockPos origin = mob.blockPosition();
        List<BlockPos> offsets = new ArrayList<>();
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                offsets.add(origin.offset(x, 0, z));
            }
        }
        offsets.sort(Comparator.comparingDouble(origin::distSqr));
        for (BlockPos around : offsets) {
            for (int oy : new int[] {0, 1, -1}) {
                BlockPos trunkBase = around.offset(0, oy, 0);
                if (!isTrunk(level.getBlockState(trunkBase))) {
                    continue;
                }
                for (int[] side : new int[][] {{1,0},{-1,0},{0,1},{0,-1}}) {
                    BlockPos sideBase = trunkBase.offset(side[0], 0, side[1]);
                    BlockPos under = sideBase.below();
                    if (!level.getBlockState(sideBase).isAir()
                            || level.getBlockState(under).isAir()
                            || !level.getFluidState(under).isEmpty()) {
                        continue;
                    }
                    for (int h = 1; h <= 12; h++) {
                        BlockPos sideBlock = sideBase.above(h);
                        if (!level.getBlockState(sideBlock).isAir()) {
                            if (h >= 2 && isLeafOrTrunk(level.getBlockState(sideBlock))
                                    && isTrunk(level.getBlockState(trunkBase.above(h - 1)))) {
                                double restX = trunkBase.getX() + 0.5D + side[0] * 0.76D;
                                double restZ = trunkBase.getZ() + 0.5D + side[1] * 0.76D;
                                return new TreeTarget(
                                        new Vec3(restX, trunkBase.getY(), restZ),
                                        restX, trunkBase.getY() + h - 0.55D, restZ);
                            }
                            break;
                        }
                        if (!isTrunk(level.getBlockState(trunkBase.above(h - 1)))) {
                            break;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean isTrunk(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return (path.endsWith("_log") || path.endsWith("_wood") || path.endsWith("_stem"))
                && !path.endsWith("pumpkin_stem") && !path.endsWith("melon_stem");
    }

    private static boolean isLeafOrTrunk(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains("leaves") || isTrunk(state);
    }

    private static Vec3 findCeiling(Level level, BHCreatureEntity mob) {
        Vec3 best = null;
        double bestDistance = Double.MAX_VALUE;
        BlockPos origin = mob.blockPosition();
        for (int i = 0; i < 40; i++) {
            int x = origin.getX() + mob.getRandom().nextInt(21) - 10;
            int z = origin.getZ() + mob.getRandom().nextInt(21) - 10;
            int startY = origin.getY() + mob.getRandom().nextInt(5) - 2;
            for (int h = 1; h <= 10; h++) {
                BlockPos block = new BlockPos(x, startY + h, z);
                BlockState state = level.getBlockState(block);
                if (state.isAir()) {
                    continue;
                }
                if (isLeafOrTrunk(state) || !level.getBlockState(block.below()).isAir()) {
                    break;
                }
                Vec3 spot = new Vec3(x + 0.5D, block.getY() - 0.55D, z + 0.5D);
                double distance = mob.position().distanceToSqr(spot);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = spot;
                }
                break;
            }
        }
        return best;
    }

    private static FlowerTarget findFlower(Level level, BlockPos origin, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = 1; dy >= -6; dy--) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    String path = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getPath();
                    if (!FLOWERS.contains(path)) {
                        continue;
                    }
                    String above = BuiltInRegistries.BLOCK.getKey(level.getBlockState(
                            pos.above(TALL_FLOWERS.contains(path) ? 2 : 1)).getBlock()).getPath();
                    if (!"air".equals(above)) {
                        continue;
                    }
                    double h = TALL_FLOWERS.contains(path) ? 1.6D : 0.8D;
                    return new FlowerTarget(new Vec3(pos.getX() + 0.5D, pos.getY() + h, pos.getZ() + 0.5D), path);
                }
            }
        }
        return null;
    }

    private static boolean isNight(Level level) {
        long time = Math.floorMod(level.getDayTime(), 24000L);
        return time >= NIGHT_START && time < NIGHT_END;
    }

    private static long randomRange(BHCreatureEntity mob, int min, int extra) {
        return min + mob.getRandom().nextInt(extra + 1);
    }

    private static double clamp(double value, double maximum) {
        return Math.max(-maximum, Math.min(maximum, value));
    }

    private enum Task { NONE, WALK_TREE, CLIMB_TREE, SLEEP_SEEK, FEED }

    private static final class State {
        private boolean initialized;
        private boolean air;
        private boolean triedTree;
        private long phaseSince;
        private long phaseUntil;
        private long hangUntil;
        private long nextPollinate;
        private long taskStart;
        private long feedUntil;
        private long cooldownUntil;
        private Task task = Task.NONE;
        private Vec3 flightTarget;
        private Vec3 target;
        private Vec3 velocity;
        private TreeTarget tree;
        private String flowerId;
        private double restX;
        private double restY;
        private double restZ;
    }

    private record TreeTarget(Vec3 basePosition, double restX, double restY, double restZ) {}
    private record FlowerTarget(Vec3 position, String blockId) {}
}
