package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = BHMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BHGameplayEvents {
    private static final String RIDER_HIT_TAG = "boh_rider_hit";
    private static final String RIDER_ROAR_TAG = "boh_rider_roar";
    private static final String RIDING_DINO_TAG = "boh_riding_dino";
    private static final Map<String, RiderAttackConfig> RIDER_ATTACKS = Map.of(
            "gallimimus", new RiderAttackConfig(3.0D, 5.0F, 16, 120.0D, false, 200),
            "huehuecanauhtlus", new RiderAttackConfig(5.0D, 20.0F, 20, 120.0D, false, 200),
            "lambeosaurus", new RiderAttackConfig(5.0D, 18.0F, 30, 120.0D, false, 200),
            "maip", new RiderAttackConfig(7.0D, 18.0F, 20, 120.0D, true, 200),
            "hutaraptor", new RiderAttackConfig(5.0D, 16.0F, 20, 120.0D, true, 200)
    );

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
    private static final Map<UUID, ThoracopterusState> THORACOPTERUS = new HashMap<>();
    private static final Map<UUID, PebasiconchaState> PEBASICONCHA = new HashMap<>();
    private static final Map<UUID, GallimimusState> GALLIMIMUS = new HashMap<>();
    private static final Map<UUID, DodoWaterState> DODO_WATER = new HashMap<>();
    private static final Map<UUID, DodoDigState> DODO_DIG = new HashMap<>();
    private static final Map<UUID, Long> MAIP_ROAR_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, AraMissileState> ARA_MISSILES = new HashMap<>();
    private static final Map<UUID, Long> SABER_JUMP_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, HuehueDashState> HUEHUE_DASHES = new HashMap<>();
    private static final Map<UUID, Long> HUEHUE_DASH_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Integer> HUEHUE_IRRIGATION_TICKS = new HashMap<>();
    private static final Map<UUID, Integer> HUEHUE_SPIT_TICKS = new HashMap<>();
    private static final Map<UUID, Long> THYLACINE_ROAR_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> THYLACINE_ROAR_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Long> RIDER_ATTACK_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Long> RIDER_ROAR_COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Long> RIDER_ATTACK_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> RIDER_ROAR_UNTIL = new HashMap<>();
    private static final Map<UUID, LambeGrazingState> LAMBE_GRAZING = new HashMap<>();
    private static final Map<ServerLevel, Map<BlockPos, Map<UUID, BHCreatureEntity>>> ACTIVE_JUKEBOXES = new HashMap<>();
    private static final Set<String> GALLI_SOFT_GROUND = Set.of(
            "grass_block", "dirt", "coarse_dirt", "rooted_dirt", "podzol", "mycelium",
            "dirt_path", "farmland", "sand", "red_sand", "gravel", "clay", "mud",
            "moss_block", "soul_sand", "soul_soil", "snow", "snow_block"
    );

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
    public static void onBaluarDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof BHCreatureEntity baluar)
                || !"baluar".equals(baluar.getSpeciesId())) {
            return;
        }
        BHBaluarAI.dropHeldItem(baluar, event);
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !victim.isAlive()) {
            return;
        }

        if (victim instanceof BHCreatureEntity thylacine
                && "thylacine".equals(thylacine.getSpeciesId())) {
            onThylacineHurt(thylacine, event.getSource().getEntity() instanceof LivingEntity attacker
                    ? attacker : null);
        }
        if (victim instanceof BHCreatureEntity posto
                && "postosuchus".equals(posto.getSpeciesId())) {
            BHPostosuchusAI.onDamaged(posto);
        }

        if (victim instanceof BHCreatureEntity alca
                && "gran_alca".equals(alca.getSpeciesId())) {
            BHGranAlcaAI.onDamaged(alca, event.getSource().getEntity() instanceof LivingEntity attacker
                    ? attacker : null);
        }

        if (victim instanceof BHCreatureEntity anuro
                && "anurognathus".equals(anuro.getSpeciesId())) {
            BHAnurognathusAI.onDamaged(anuro);
        }

        if (victim instanceof BHCreatureEntity creature
                && "pebasiconcha".equals(creature.getSpeciesId())) {
            creature.addTag("pebasiconcha_hurt");
            if (event.getSource().getEntity() != null && creature.getPebasiconchaShellState() == 0) {
                beginPebasiconchaShell(creature);
            }
        }

        Entity source = event.getSource().getEntity();
        if (source instanceof BHCreatureEntity ichthy && "ichtyornis".equals(ichthy.getSpeciesId())) {
            BHIchtyornisAI.onAttackHit(ichthy);
        }
        if (source instanceof Player player
                && "lambeo_axe".equals(BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).getPath())) {
            applyLambeAxeCombo(player);
        }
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
        if (living.tickCount % 100 == 0) {
            markThylacinePrey(living);
            BHPostosuchusAI.markPrey(living);
        }

        if (living instanceof Player player) {
            tickMicroraptorPlayerPassenger(player);
            tickAraPassenger(player);
            BHBaluarAI.tickPassenger(player);
            tickHuehueHelmet(player);
            tickRiderMount(player);
            BHIchtyornisAI.tickPlayer(player);
        }

        if (living instanceof BHCreatureEntity creature) {
            if ("maip".equals(creature.getSpeciesId())) {
                tickMaip(creature);
            }
            if ("lambeosaurus".equals(creature.getSpeciesId())) {
                tickLambeGrazing(creature);
            }
            tickRiderAnimationTimers(creature);
            if ("ichtyornis".equals(creature.getSpeciesId())) {
                BHIchtyornisAI.tick(creature);
            }
            if ("ara_erythrocephala".equals(creature.getSpeciesId())) {
                tickAraMissile(creature);
            }
            if ("baluar".equals(creature.getSpeciesId())) {
                BHBaluarAI.tick(creature);
            }
            if ("thylacine".equals(creature.getSpeciesId())) {
                tickThylacineRoar(creature);
            } else if ("postosuchus".equals(creature.getSpeciesId())) {
                BHPostosuchusAI.tick(creature);
            }
            if ("huehuecanauhtlus".equals(creature.getSpeciesId())) {
                tickHuehue(creature);
                tickHuehueDash(creature);
            }
            if ("hutaraptor".equals(creature.getSpeciesId())) {
                tickHutaraptorGlide(creature);
            } else if ("sabertooth_salmon".equals(creature.getSpeciesId())) {
                tickSabertoothSalmon(creature);
            }
            if ("gran_alca".equals(creature.getSpeciesId())) {
                BHGranAlcaAI.tick(creature);
            } else if ("dunkleosteus".equals(creature.getSpeciesId())) {
                tickDunkleoFood(creature);
            } else if ("dodo".equals(creature.getSpeciesId())) {
                tickDodoFood(creature);
                tickDodoWater(creature);
                tickDodoDig(creature);
            } else if ("sacabambaspis".equals(creature.getSpeciesId())) {
                tickSacabambaspis(creature);
            } else if ("thoracopterus".equals(creature.getSpeciesId())) {
                tickThoracopterus(creature);
            } else if ("pebasiconcha".equals(creature.getSpeciesId())) {
                tickPebasiconcha(creature);
            } else if ("gallimimus".equals(creature.getSpeciesId())) {
                tickGallimimus(creature);
            } else if ("anurognathus".equals(creature.getSpeciesId())) {
                BHAnurognathusAI.tick(creature);
            } else if ("microraptor".equals(creature.getSpeciesId())) {
                tickMicroraptor(creature);
            }
        }
    }



    private static void beginPebasiconchaShell(BHCreatureEntity snail) {
        snail.setPebasiconchaShellState(1);
        snail.setNoAi(true);
        snail.getNavigation().stop();
        PEBASICONCHA.computeIfAbsent(snail.getUUID(), ignored -> new PebasiconchaState()).phaseTicks = 15;
        snail.level().playSound(null, snail.blockPosition(), SoundEvents.SLIME_ATTACK,
                SoundSource.NEUTRAL, 1.0F, 0.7F);
    }

    private static void tickPebasiconcha(BHCreatureEntity snail) {
        PebasiconchaState state = PEBASICONCHA.computeIfAbsent(
                snail.getUUID(), ignored -> new PebasiconchaState());
        long now = snail.level().getGameTime();
        int shell = snail.getPebasiconchaShellState();
        boolean climbing = snail.onClimbable();
        snail.setPebasiconchaClimbing(climbing);

        if (snail.isBaby()) {
            snail.setPebasiconchaShellState(0);
            snail.setNoAi(false);
            state.previousY = Double.NaN;
            PEBASICONCHA.put(snail.getUUID(), state);
            return;
        }

        if (shell == 0) {
            if (hasNearbyMonster(snail, 3.0D)
                    || snail.getTags().contains("pebasiconcha_hurt") && hasNearbyUncrouchingPlayer(snail, 5.0D)) {
                beginPebasiconchaShell(snail);
                shell = 1;
            }
        } else if (shell == 1) {
            if (--state.phaseTicks <= 0) {
                snail.setPebasiconchaShellState(2);
                snail.setNoAi(true);
                state.nextExitCheck = now + 160L + snail.getRandom().nextInt(81);
                shell = 2;
            }
        } else if (shell == 2) {
            if (now >= state.nextExitCheck) {
                state.nextExitCheck = now + 160L + snail.getRandom().nextInt(81);
                if (!hasNearbyPlayer(snail, 5.0D)) {
                    snail.setPebasiconchaShellState(3);
                    state.phaseTicks = 15;
                    snail.level().playSound(null, snail.blockPosition(), SoundEvents.SLIME_SQUISH,
                            SoundSource.NEUTRAL, 0.9F, 1.1F);
                    shell = 3;
                }
            }
        } else if (shell == 3) {
            if (--state.phaseTicks <= 0) {
                snail.setPebasiconchaShellState(0);
                snail.setNoAi(false);
                snail.removeTag("pebasiconcha_hurt");
                shell = 0;
            }
        }

        if (climbing) {
            if (!Double.isNaN(state.previousY)) {
                double movedY = snail.getY() - state.previousY;
                double maximumStep = Math.max(0.005D, snail.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.5D);
                if (Math.abs(movedY) > maximumStep * 1.25D) {
                    Vec3 velocity = snail.getDeltaMovement();
                    snail.setDeltaMovement(velocity.x, Math.copySign(maximumStep, movedY), velocity.z);
                    snail.hurtMarked = true;
                }
            }
            state.previousY = snail.getY();
        } else {
            state.previousY = Double.NaN;
        }

        if (shell == 0 && !climbing && snail.onGround() && snail.tickCount % 6 == 0) {
            placePebasiconchaTrail(snail);
        }
    }

    private static boolean hasNearbyMonster(BHCreatureEntity snail, double range) {
        return !snail.level().getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,
                snail.getBoundingBox().inflate(range), net.minecraft.world.entity.monster.Monster::isAlive).isEmpty();
    }

    private static boolean hasNearbyUncrouchingPlayer(BHCreatureEntity snail, double range) {
        return !snail.level().getEntitiesOfClass(Player.class, snail.getBoundingBox().inflate(range),
                player -> player.isAlive() && !player.isShiftKeyDown()).isEmpty();
    }

    private static boolean hasNearbyPlayer(BHCreatureEntity snail, double range) {
        return !snail.level().getEntitiesOfClass(Player.class, snail.getBoundingBox().inflate(range),
                Player::isAlive).isEmpty();
    }

    private static void placePebasiconchaTrail(BHCreatureEntity snail) {
        BlockPos feet = BlockPos.containing(snail.getX(), snail.getBoundingBox().minY + 0.01D, snail.getZ());
        BlockPos below = feet.below();
        if (!snail.level().getBlockState(feet).isAir()) {
            return;
        }
        var support = snail.level().getBlockState(below);
        if (support.isAir() || !support.getFluidState().isEmpty()
                || !support.isFaceSturdy(snail.level(), below, net.minecraft.core.Direction.UP)) {
            return;
        }

        String supportId = BuiltInRegistries.BLOCK.getKey(support.getBlock()).getPath();
        if (supportId.matches(".*(snow|leaves|carpet|slab|stairs|fence|_wall|pane|farmland|dirt_path|trapdoor|chest).*")
                || supportId.equals("slime_trail")) {
            return;
        }

        var trail = BHRegistries.REGISTERED_BLOCKS.get("slime_trail");
        if (trail != null) {
            snail.level().setBlock(feet, trail.get().defaultBlockState(), 3);
        }
    }

    private static final class PebasiconchaState {
        private int phaseTicks;
        private long nextExitCheck;
        private double previousY = Double.NaN;
    }

    private static void tickSacabambaspis(BHCreatureEntity fish) {
        if (fish.isInWater() || !fish.onGround() || fish.tickCount % 10 != 0) {
            return;
        }
        BlockPos target = findWaterSpoke(fish.level(), fish.blockPosition(), 16, 8);
        double impulseX = (fish.getRandom().nextDouble() - 0.5D) * 0.12D;
        double impulseZ = (fish.getRandom().nextDouble() - 0.5D) * 0.12D;
        if (target != null) {
            double dx = target.getX() + 0.5D - fish.getX();
            double dz = target.getZ() + 0.5D - fish.getZ();
            double length = Math.max(0.001D, Math.hypot(dx, dz));
            impulseX = dx / length * 0.17D;
            impulseZ = dz / length * 0.17D;
            fish.setYRot((float) (Math.atan2(-impulseX, impulseZ) * 180.0D / Math.PI));
        }
        fish.setDeltaMovement(fish.getDeltaMovement().scale(0.25D).add(impulseX, 0.28D, impulseZ));
        fish.hurtMarked = true;
        fish.level().playSound(null, fish.blockPosition(), SoundEvents.PLAYER_SPLASH,
                SoundSource.NEUTRAL, 0.7F, 1.1F);
    }

    private static BlockPos findWaterSpoke(net.minecraft.world.level.Level level,
                                           BlockPos origin, int radius, int verticalRange) {
        for (int r = 1; r <= radius; r++) {
            for (int i = 0; i < 16; i++) {
                double angle = i / 16.0D * Math.PI * 2.0D;
                int x = origin.getX() + (int) Math.floor(Math.cos(angle) * r);
                int z = origin.getZ() + (int) Math.floor(Math.sin(angle) * r);
                for (int dy = 2; dy >= -verticalRange; dy--) {
                    BlockPos candidate = new BlockPos(x, origin.getY() + dy, z);
                    if (level.getFluidState(candidate).is(FluidTags.WATER)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    private static boolean waterAt(net.minecraft.world.level.Level level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }

    private static void tickThoracopterus(BHCreatureEntity fish) {
        ThoracopterusState state = THORACOPTERUS.computeIfAbsent(fish.getUUID(), ignored -> {
            ThoracopterusState created = new ThoracopterusState();
            created.nextLeap = fish.level().getGameTime() + 40L + fish.getRandom().nextInt(81);
            return created;
        });
        long now = fish.level().getGameTime();
        BlockPos pos = fish.blockPosition();
        boolean wet = waterAt(fish.level(), pos);

        if (state.airborne) {
            state.airTicks++;
            if (wet && state.airTicks > 6) {
                state.airborne = false;
                fish.level().playSound(null, pos, SoundEvents.PLAYER_SPLASH,
                        SoundSource.NEUTRAL, 0.5F, 1.3F);
                return;
            }
            if (!wet) {
                Vec3 velocity = fish.getDeltaMovement();
                double travelled = Math.hypot(fish.getX() - state.startX, fish.getZ() - state.startZ);
                double remaining = state.distance - travelled;
                double speed = Math.max(0.0D, Math.min(0.5D, remaining * 0.2D));
                double vertical = velocity.y;
                if (vertical < 0.0D && remaining > 0.5D && state.airTicks < 60) {
                    vertical = -0.1D;
                } else if (vertical > 0.0D) {
                    vertical = Math.min(vertical, Math.max(0.0D, (state.startY + 5.0D - fish.getY()) * 0.2D));
                }
                fish.setDeltaMovement(state.dx * speed, vertical, state.dz * speed);
                fish.hurtMarked = true;
                BlockPos below = BlockPos.containing(fish.getX(), fish.getY() - 0.2D, fish.getZ());
                if (state.airTicks > 6 && !fish.level().getBlockState(below).isAir() && !waterAt(fish.level(), below)) {
                    state.airborne = false;
                }
            }
            return;
        }

        if (!wet) {
            if (!fish.onGround() || now < state.nextHop) {
                return;
            }
            state.nextHop = now + 12L;
            BlockPos water = findNearestWater(fish.level(), pos, 10, 5);
            double dx = fish.getRandom().nextDouble() - 0.5D;
            double dz = fish.getRandom().nextDouble() - 0.5D;
            double power = 0.15D;
            if (water != null) {
                dx = water.getX() + 0.5D - fish.getX();
                dz = water.getZ() + 0.5D - fish.getZ();
                power = Math.min(0.32D, 0.1D + Math.hypot(dx, dz) * 0.08D);
            }
            double length = Math.max(0.001D, Math.hypot(dx, dz));
            fish.setDeltaMovement(dx / length * power, 0.45D, dz / length * power);
            fish.hurtMarked = true;
            fish.level().playSound(null, pos, SoundEvents.PLAYER_SPLASH,
                    SoundSource.NEUTRAL, 0.7F, 1.1F);
            return;
        }

        if (now >= state.nextDepthCheck) {
            state.nextDepthCheck = now + 5L;
            int depth = 0;
            while (depth <= 5 && waterAt(fish.level(), pos.above(depth + 1))) {
                depth++;
            }
            state.deep = depth > 5;
        }
        if (state.deep) {
            fish.setDeltaMovement(fish.getDeltaMovement().add(0.0D, 0.12D, 0.0D));
            fish.hurtMarked = true;
        }
        if (now < state.nextLeap) {
            return;
        }

        if (fish.level().getBlockState(pos.above()).isAir()) {
            LeapChoice choice = chooseSafeLeap(fish);
            if (choice == null) {
                state.nextLeap = now + 10L;
                return;
            }
            state.airborne = true;
            state.airTicks = 0;
            state.startX = fish.getX();
            state.startY = fish.getY();
            state.startZ = fish.getZ();
            state.dx = choice.dx;
            state.dz = choice.dz;
            state.distance = choice.distance;
            state.nextLeap = now + 100L + fish.getRandom().nextInt(101);
            fish.setDeltaMovement(state.dx * 0.4D, 0.75D, state.dz * 0.4D);
            fish.hurtMarked = true;
            fish.level().playSound(null, pos, SoundEvents.PLAYER_SPLASH,
                    SoundSource.NEUTRAL, 0.7F, 1.5F);
        } else if (hasOpenBlockAbove(fish, 2, 6)) {
            fish.setDeltaMovement(fish.getDeltaMovement().add(0.0D, 0.2D, 0.0D));
            fish.hurtMarked = true;
        } else {
            state.nextLeap = now + 25L;
        }
    }

    private static BlockPos findNearestWater(net.minecraft.world.level.Level level,
                                             BlockPos origin, int radius, int maxDepth) {
        BlockPos best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int distance = dx * dx + dz * dz;
                if (distance >= bestDistance) {
                    continue;
                }
                for (int dy = 1; dy >= -maxDepth; dy--) {
                    BlockPos candidate = origin.offset(dx, dy, dz);
                    if (waterAt(level, candidate)) {
                        best = candidate;
                        bestDistance = distance;
                        break;
                    }
                }
            }
        }
        return best;
    }

    private static boolean hasOpenBlockAbove(BHCreatureEntity fish, int minY, int maxY) {
        BlockPos origin = fish.blockPosition();
        for (int dy = minY; dy <= maxY; dy++) {
            if (fish.level().getBlockState(origin.above(dy)).isAir()) {
                return true;
            }
        }
        return false;
    }

    private static LeapChoice chooseSafeLeap(BHCreatureEntity fish) {
        Vec3 view = fish.getLookAngle();
        double start = Math.atan2(view.z, view.x);
        double[] turns = {0.0D, 0.8D, -0.8D, 1.6D, -1.6D, 2.4D, -2.4D, Math.PI};
        int firstDistance = 8 + fish.getRandom().nextInt(7);
        for (int distance = firstDistance; distance >= 8; distance--) {
            for (double turn : turns) {
                double angle = start + turn;
                double dx = Math.cos(angle);
                double dz = Math.sin(angle);
                if (isWaterAlongLeap(fish, dx, dz, distance * 0.5D)
                        && isWaterAlongLeap(fish, dx, dz, distance)) {
                    return new LeapChoice(dx, dz, distance);
                }
            }
        }
        return null;
    }

    private static boolean isWaterAlongLeap(BHCreatureEntity fish, double dx, double dz, double distance) {
        int x = (int) Math.floor(fish.getX() + dx * distance);
        int z = (int) Math.floor(fish.getZ() + dz * distance);
        int y = fish.blockPosition().getY();
        for (int dy : new int[] {0, -1, -2}) {
            if (waterAt(fish.level(), new BlockPos(x, y + dy, z))) {
                return true;
            }
        }
        return false;
    }

    private static final class LeapChoice {
        private final double dx;
        private final double dz;
        private final int distance;
        private LeapChoice(double dx, double dz, int distance) {
            this.dx = dx;
            this.dz = dz;
            this.distance = distance;
        }
    }

    private static final class ThoracopterusState {
        private long nextLeap;
        private long nextHop;
        private long nextDepthCheck;
        private boolean airborne;
        private boolean deep;
        private int airTicks;
        private double startX;
        private double startY;
        private double startZ;
        private double dx;
        private double dz;
        private double distance;
    }



    @SubscribeEvent
    public static void cancelSmallCreatureFallDamage(LivingFallEvent event) {
        if (event.getEntity() instanceof BHCreatureEntity creature
                && ("gallimimus".equals(creature.getSpeciesId())
                || "microraptor".equals(creature.getSpeciesId())
                || "gran_alca".equals(creature.getSpeciesId()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void cancelGallimimusFallDamage(LivingFallEvent event) {
        if (event.getEntity() instanceof BHCreatureEntity creature
                && "gallimimus".equals(creature.getSpeciesId())) {
            event.setCanceled(true);
        }
    }

    private static void tickGallimimus(BHCreatureEntity galli) {
        GallimimusState state = GALLIMIMUS.computeIfAbsent(galli.getUUID(), ignored -> new GallimimusState());
        long now = galli.level().getGameTime();

        if (tickGallimimusBuryState(galli, state, now)) {
            return;
        }

        if (galli.tickCount % 2 == 0) {
            boolean inWater = galli.isInWater()
                    || galli.level().getFluidState(BlockPos.containing(
                            galli.getX(), galli.getY() + 0.3D, galli.getZ())).is(FluidTags.WATER);

            if (inWater) {
                state.dryTicks = 0;
                state.wetTicks += 2;
                if (!state.wet) {
                    state.wet = true;
                    galli.setGallimimusWet(true);
                }
            } else if (state.wet) {
                state.dryTicks += 2;
                if (state.dryTicks >= 10) {
                    state.wet = false;
                    galli.setGallimimusWet(false);
                    if (state.wetTicks >= 20) {
                        state.shakePending = true;
                        state.shakeExpires = now + 80L;
                    }
                    state.wetTicks = 0;
                    state.dryTicks = 0;
                }
            }

            if (state.shakePending && !state.wet) {
                if (now > state.shakeExpires) {
                    state.shakePending = false;
                } else if (galli.onGround() && !galli.isBaby() && !galli.isPassenger()
                        && galli.getGallimimusAction() != 1) {
                    state.shakePending = false;
                    state.actionTicks = 44;
                    galli.setGallimimusAction(1);
                    galli.level().playSound(null, galli.blockPosition(), SoundEvents.PLAYER_SPLASH,
                            SoundSource.NEUTRAL, 0.8F, 1.15F);
                }
            }
        }

        if (state.actionTicks > 0) {
            state.actionTicks--;
            if (state.actionTicks == 0) {
                galli.setGallimimusAction(0);
            } else if (state.actionTicks % 4 == 0 && galli.level() instanceof ServerLevel server
                    && galli.getGallimimusAction() == 1) {
                server.sendParticles(ParticleTypes.SPLASH,
                        galli.getX(), galli.getY() + 0.8D, galli.getZ(),
                        6, 1.0D, 0.7D, 1.0D, 0.02D);
            }
        } else if (galli.tickCount % 100 == 0 && galli.getRandom().nextFloat() < 0.02F
                && !galli.isBaby() && !galli.isGallimimusWet()
                && galli.getGallimimusAction() == 0 && galli.onGround()
                && galli.getDeltaMovement().horizontalDistanceSqr() < 0.0004D
                && !galli.isPassenger()) {
            state.actionTicks = 40;
            galli.setGallimimusAction(2);
        }

        double y = galli.getY();
        if (galli.onGround() || galli.isInWater()) {
            state.fallPeak = Double.NaN;
            if (state.flapping) {
                state.flapping = false;
                galli.setGallimimusFlapping(false);
            }
            return;
        }

        state.fallPeak = Double.isNaN(state.fallPeak) ? y : Math.max(state.fallPeak, y);
        if (galli.getDeltaMovement().y < 0.0D && state.fallPeak - y >= 3.0D) {
            if (!state.flapping) {
                state.flapping = true;
                galli.setGallimimusFlapping(true);
            }
            galli.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.SLOW_FALLING, 10, 0, false, false, false));
        }
    }


    private static boolean tickGallimimusBuryState(BHCreatureEntity galli, GallimimusState state, long now) {
        int phase = galli.getGallimimusBuryState();
        if (phase == 1) {
            if (--state.buryPhaseTicks <= 0) {
                galli.setGallimimusBuryState(2);
                state.buriedUntil = now + 200L;
            }
            return true;
        }
        if (phase == 2) {
            if (now >= state.buriedUntil) {
                galli.setGallimimusBuryState(3);
                state.buryPhaseTicks = 24;
            }
            return true;
        }
        if (phase == 3) {
            if (--state.buryPhaseTicks <= 0) {
                galli.setGallimimusBuryState(4);
                galli.setNoAi(false);
                galli.setSprinting(true);
                state.panicUntil = now + 120L;
                state.nextScareCheck = now + 320L;
            }
            return true;
        }
        if (phase == 4) {
            if (now >= state.panicUntil) {
                galli.setGallimimusBuryState(0);
                galli.setSprinting(false);
            }
            return true;
        }

        if (galli.tickCount % 10 != 0 || now < state.nextScareCheck
                || galli.isBaby() || galli.isPassenger() || galli.isGallimimusWet()
                || !galli.onGround() || galli.isInWater()) {
            return false;
        }

        if (!hasNearbyGallimimusPredator(galli)) {
            return false;
        }

        state.nextScareCheck = now + 200L;
        if (isSoftGroundBelow(galli)) {
            galli.setGallimimusBuryState(1);
            galli.setNoAi(true);
            galli.setSprinting(false);
            state.buryPhaseTicks = 13;
        } else {
            galli.setGallimimusBuryState(4);
            galli.setNoAi(false);
            galli.setSprinting(true);
            state.panicUntil = now + 120L;
        }
        return true;
    }

    private static boolean isSoftGroundBelow(BHCreatureEntity galli) {
        BlockPos below = BlockPos.containing(galli.getX(), galli.getBoundingBox().minY - 0.1D, galli.getZ());
        String id = BuiltInRegistries.BLOCK.getKey(galli.level().getBlockState(below).getBlock()).getPath();
        return GALLI_SOFT_GROUND.contains(id);
    }

    private static boolean hasNearbyGallimimusPredator(BHCreatureEntity galli) {
        return !galli.level().getEntitiesOfClass(LivingEntity.class, galli.getBoundingBox().inflate(9.0D),
                candidate -> candidate != galli && candidate.isAlive() && isGallimimusPredator(candidate)).isEmpty();
    }

    private static boolean isGallimimusPredator(LivingEntity candidate) {
        if (candidate instanceof Player) {
            return false;
        }
        if (candidate instanceof net.minecraft.world.entity.monster.Monster) {
            return true;
        }
        if (candidate instanceof BHCreatureEntity creature) {
            if (creature.isTame()) {
                return false;
            }
            for (String family : creature.getSpec().families()) {
                if ("carnivore".equals(family) || "giganotosaurus".equals(family)
                        || "tyrannosaurus".equals(family) || "predator".equals(family)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static final class GallimimusState {
        private int wetTicks;
        private int dryTicks;
        private int actionTicks;
        private boolean wet;
        private boolean shakePending;
        private long shakeExpires;
        private double fallPeak = Double.NaN;
        private boolean flapping;
        private int buryPhaseTicks;
        private long buriedUntil;
        private long panicUntil;
        private long nextScareCheck;
    }




    @SubscribeEvent
    public static void onPlayerRiderAttack(AttackEntityEvent event) {
        Player rider = event.getEntity();
        BHIchtyornisAI.onPlayerAttack(rider, event.getTarget());
        if (!(event.getTarget() instanceof BHCreatureEntity mount)
                || rider.getVehicle() != mount || !RIDER_ATTACKS.containsKey(mount.getSpeciesId())) {
            return;
        }
        event.setCanceled(true);
        mount.addTag(RIDER_HIT_TAG);
    }

    @SubscribeEvent
    public static void onHuehueHoofUse(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player.level().isClientSide
                || !BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()).getPath()
                .equals("huehuecanauhtlus_hoof")) {
            return;
        }
        if (!(player.getVehicle() instanceof BHCreatureEntity huehue)
                || !"huehuecanauhtlus".equals(huehue.getSpeciesId())
                || huehue.isBaby()) {
            return;
        }

        long now = huehue.level().getGameTime();
        if (HUEHUE_DASH_COOLDOWNS.getOrDefault(player.getUUID(), 0L) > now
                || HUEHUE_DASHES.containsKey(huehue.getUUID())) {
            return;
        }

        event.setCanceled(true);
        HUEHUE_DASH_COOLDOWNS.put(player.getUUID(), now + 100L);
        Vec3 view = huehue.getLookAngle();
        Vec3 velocity = huehue.getDeltaMovement();
        huehue.setDeltaMovement(view.x * 0.9D, Math.max(0.12D, velocity.y), view.z * 0.9D);
        huehue.setHuehueDashing(true);
        huehue.hurtMarked = true;
        HUEHUE_DASHES.put(huehue.getUUID(), new HuehueDashState(player.getUUID(), view));
        huehue.level().playSound(null, huehue.blockPosition(), SoundEvents.HORSE_GALLOP,
                SoundSource.NEUTRAL, 1.0F, 1.2F);
    }

    private static void tickHuehueHelmet(Player player) {
        if (player.tickCount % 20 != 0) {
            return;
        }
        String id = BuiltInRegistries.ITEM.getKey(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getItem()).getPath();
        if ("huehuecanauhtlus_helmet".equals(id)) {
            player.addTag("has_huehue_helmet");
            player.addTag("safe_player");
        } else {
            player.removeTag("has_huehue_helmet");
            player.removeTag("safe_player");
        }
    }

    private static void tickHuehue(BHCreatureEntity huehue) {
        if (huehue.isBaby() || huehue.tickCount % 20 != 0) {
            return;
        }

        long now = huehue.level().getGameTime();
        int mark = huehue.getHuehueMark();
        if (mark == 0) {
            huehue.addTag("needs_water");
            huehue.removeTag("has_water_tag");
        } else if (mark == 3) {
            huehue.removeTag("needs_water");
            huehue.addTag("has_water_tag");
        } else {
            huehue.removeTag("needs_water");
            huehue.removeTag("has_water_tag");
        }

        if (huehue.isPassenger()) {
            return;
        }

        if (mark == 2) {
            int ticks = HUEHUE_IRRIGATION_TICKS.computeIfAbsent(huehue.getUUID(), ignored -> 60);
            growHuehueCrops(huehue);
            ticks -= 20;
            if (ticks <= 0) {
                HUEHUE_IRRIGATION_TICKS.remove(huehue.getUUID());
                huehue.setHuehueMark(0);
            } else {
                HUEHUE_IRRIGATION_TICKS.put(huehue.getUUID(), ticks);
            }
        }

        if (mark == 3 && huehue.getTarget() != null && huehue.getTarget().isAlive()) {
            LivingEntity target = huehue.getTarget();
            if (!huehue.isHuehueSpitting()) {
                huehue.setHuehueSpitting(true);
                HUEHUE_SPIT_TICKS.put(huehue.getUUID(), 60);
                target.hurt(huehue.damageSources().magic(), 8.0F);
                if (huehue.level() instanceof ServerLevel server) {
                    server.sendParticles(ParticleTypes.SPLASH,
                            target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                            8, 0.25D, 0.2D, 0.25D, 0.02D);
                }
                huehue.level().playSound(null, huehue.blockPosition(), SoundEvents.BREWING_STAND_BREW,
                        SoundSource.NEUTRAL, 0.8F, 1.1F);
                huehue.setHuehueMark(0);
            }
        }

        Integer spitTicks = HUEHUE_SPIT_TICKS.get(huehue.getUUID());
        if (huehue.getHuehueMark() == 1 && !huehue.isRiderRoaring()) {
            Long roarUntil = RIDER_ROAR_UNTIL.get(huehue.getUUID());
            if (roarUntil != null && now >= roarUntil) {
                huehue.setHuehueMark(0);
            }
        }
        if (spitTicks != null) {
            spitTicks -= 20;
            if (spitTicks <= 0) {
                HUEHUE_SPIT_TICKS.remove(huehue.getUUID());
                huehue.setHuehueSpitting(false);
            } else {
                HUEHUE_SPIT_TICKS.put(huehue.getUUID(), spitTicks);
            }
        }
    }

    private static void growHuehueCrops(BHCreatureEntity huehue) {
        BlockPos origin = huehue.blockPosition();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos pos = origin.offset(dx, 0, dz);
                var state = huehue.level().getBlockState(pos);
                String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                if (!Set.of("wheat", "carrots", "potatoes", "beetroots").contains(id)
                        || !state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_7)) {
                    continue;
                }
                int age = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_7);
                if (age < 7) {
                    huehue.level().setBlock(pos, state.setValue(
                            net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_7, age + 1), 3);
                    if (huehue.level() instanceof ServerLevel server) {
                        server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                pos.getX() + 0.5D, pos.getY() + 0.6D, pos.getZ() + 0.5D,
                                2, 0.12D, 0.08D, 0.12D, 0.0D);
                    }
                }
            }
        }
    }

    private static void tickHuehueDash(BHCreatureEntity huehue) {
        HuehueDashState state = HUEHUE_DASHES.get(huehue.getUUID());
        if (state == null) {
            return;
        }
        if (!huehue.isAlive() || state.ticks >= 16) {
            HUEHUE_DASHES.remove(huehue.getUUID());
            huehue.setHuehueDashing(false);
            return;
        }

        state.ticks++;
        if (huehue.level() instanceof ServerLevel server && state.ticks % 2 == 0) {
            server.sendParticles(ParticleTypes.CLOUD,
                    huehue.getX(), huehue.getY() + 0.4D, huehue.getZ(),
                    2, 0.2D, 0.1D, 0.2D, 0.01D);
        }

        AABB area = huehue.getBoundingBox().inflate(4.5D);
        List<Entity> riders = huehue.getPassengers();
        for (LivingEntity target : huehue.level().getEntitiesOfClass(LivingEntity.class, area,
                candidate -> candidate != huehue && candidate.isAlive()
                        && !candidate.isAlliedTo(huehue)
                        && riders.stream().noneMatch(rider -> rider.getUUID().equals(candidate.getUUID()))
                        && !(candidate instanceof TamableAnimal tame && tame.isTame())
                        && !(candidate instanceof BHCreatureEntity creature && creature.isTame()))) {
            if (!state.hit.add(target.getUUID())) {
                continue;
            }
            target.hurt(huehue.damageSources().mobAttack(huehue), 18.0F);
            target.push(state.direction.x * 2.5D, 0.4D, state.direction.z * 2.5D);
            target.hurtMarked = true;
            if (huehue.level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.CRIT,
                        target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                        5, 0.2D, 0.2D, 0.2D, 0.05D);
            }
        }
    }

    private static final class HuehueDashState {
        private final UUID rider;
        private final Vec3 direction;
        private final Set<UUID> hit = new HashSet<>();
        private int ticks;
        private HuehueDashState(UUID rider, Vec3 direction) {
            this.rider = rider;
            this.direction = direction;
        }
    }

    @SubscribeEvent
    public static void onAraFeatherUse(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!"ara_erythrocephala_feather".equals(
                BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath())) {
            return;
        }
        if (!(player.getVehicle() instanceof BHCreatureEntity ara)
                || !"ara_erythrocephala".equals(ara.getSpeciesId())
                || ara.isBaby() || !ara.isAlive()) {
            return;
        }
        event.setCanceled(true);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        launchAraMissile(player, ara);
    }

    private static void launchAraMissile(Player rider, BHCreatureEntity ara) {
        if (ARA_MISSILES.containsKey(ara.getUUID())) {
            return;
        }
        Vec3 look = rider.getLookAngle().normalize();
        rider.stopRiding();
        Vec3 origin = rider.position().add(look.scale(1.5D)).add(0.0D, 1.0D, 0.0D);
        ara.moveTo(origin.x, origin.y, origin.z, rider.getYRot(), 0.0F);
        ara.setAraMissile(true);
        ara.setNoAi(true);
        ara.setNoGravity(true);
        ara.setDeltaMovement(look.scale(1.8D).add(0.0D, 0.3D, 0.0D));
        ara.hurtMarked = true;
        int damage = switch (ara.getAraArmor()) {
            case 1 -> 4;
            case 2 -> 6;
            case 3 -> 8;
            case 4 -> 10;
            case 5 -> 14;
            default -> 2;
        };
        ARA_MISSILES.put(ara.getUUID(), new AraMissileState(rider.getUUID(), damage));
        ara.level().playSound(null, ara.blockPosition(), SoundEvents.GHAST_SHOOT,
                SoundSource.NEUTRAL, 0.8F, 1.2F);
    }

    private static void tickAraPassenger(Player player) {
        if (!(player.getVehicle() instanceof BHCreatureEntity ara)
                || !"ara_erythrocephala".equals(ara.getSpeciesId())) {
            return;
        }
        boolean deepWater = player.isInWater()
                || player.level().getFluidState(BlockPos.containing(
                        player.getX(), player.getY() + 1.0D, player.getZ())).is(FluidTags.WATER);
        if (!player.isShiftKeyDown() && !deepWater) {
            return;
        }
        player.stopRiding();
        Vec3 look = player.getLookAngle();
        ara.moveTo(player.getX() - look.x * 1.5D, player.getY(),
                player.getZ() - look.z * 1.5D, player.getYRot(), 0.0F);
        ara.setDeltaMovement(Vec3.ZERO);
        ara.hurtMarked = true;
    }

    private static void tickAraMissile(BHCreatureEntity ara) {
        AraMissileState state = ARA_MISSILES.get(ara.getUUID());
        if (state == null) {
            return;
        }
        state.ticks++;
        if (!ara.isAlive() || state.ticks > 120) {
            finishAraMissile(ara, state);
            return;
        }

        Vec3 position = ara.position();
        if (state.returning) {
            Player rider = ara.level() instanceof ServerLevel server
                    ? server.getPlayerByUUID(state.rider) : null;
            if (rider == null || !rider.isAlive()) {
                finishAraMissile(ara, state);
                return;
            }
            Vec3 delta = rider.position().subtract(position);
            double distance = Math.max(0.001D, delta.length());
            if (distance < 2.0D) {
                finishAraMissile(ara, state);
                return;
            }
            ara.setDeltaMovement(delta.scale(0.1D).add(0.0D, 0.03D, 0.0D));
            ara.hurtMarked = true;
            return;
        }

        if (ara.level() instanceof ServerLevel server && state.ticks % 2 == 0) {
            server.sendParticles(ParticleTypes.CLOUD,
                    position.x, position.y + 0.2D, position.z,
                    1, 0.08D, 0.08D, 0.08D, 0.0D);
        }

        AABB hitArea = ara.getBoundingBox().inflate(1.5D);
        for (LivingEntity target : ara.level().getEntitiesOfClass(LivingEntity.class, hitArea,
                candidate -> candidate != ara && candidate.isAlive()
                        && !candidate.getUUID().equals(state.rider))) {
            target.hurt(ara.damageSources().mobAttack(ara), state.damage);
            state.returning = true;
            ara.setAraMissile(false);
            return;
        }

        BlockPos blockPos = BlockPos.containing(position);
        var hitBlock = ara.level().getBlockState(blockPos);
        if (!hitBlock.isAir() && ara.level().getFluidState(blockPos).isEmpty()) {
            state.returning = true;
            ara.setAraMissile(false);
            return;
        }

        if (state.ticks >= 20) {
            state.returning = true;
            ara.setAraMissile(false);
        }
    }

    private static void finishAraMissile(BHCreatureEntity ara, AraMissileState state) {
        ARA_MISSILES.remove(ara.getUUID());
        ara.setAraMissile(false);
        ara.setNoAi(false);
        ara.setNoGravity(false);
    }

    private static final class AraMissileState {
        private final UUID rider;
        private final int damage;
        private int ticks;
        private boolean returning;
        private AraMissileState(UUID rider, int damage) {
            this.rider = rider;
            this.damage = damage;
        }
    }



    private static void tickRiderAnimationTimers(BHCreatureEntity mount) {
        long now = mount.level().getGameTime();
        Long attackUntil = RIDER_ATTACK_UNTIL.get(mount.getUUID());
        if (attackUntil != null && now >= attackUntil) {
            RIDER_ATTACK_UNTIL.remove(mount.getUUID());
            mount.setRiderAttacking(false);
        }
        Long roarUntil = RIDER_ROAR_UNTIL.get(mount.getUUID());
        if (roarUntil != null && now >= roarUntil) {
            RIDER_ROAR_UNTIL.remove(mount.getUUID());
            mount.setRiderRoaring(false);
            if ("huehuecanauhtlus".equals(mount.getSpeciesId()) && mount.getHuehueMark() == 1) {
                mount.setHuehueMark(0);
            }
        }
    }

    private static void tickRiderMount(Player player) {
        if (!(player.getVehicle() instanceof BHCreatureEntity mount)) {
            player.removeTag(RIDING_DINO_TAG);
            return;
        }
        RiderAttackConfig config = RIDER_ATTACKS.get(mount.getSpeciesId());
        if (config == null) {
            player.removeTag(RIDING_DINO_TAG);
            return;
        }
        player.addTag(RIDING_DINO_TAG);

        if (mount.getTags().contains(RIDER_HIT_TAG)) {
            mount.removeTag(RIDER_HIT_TAG);
            performRiderAttack(mount, player, config);
        }
        if (mount.getTags().contains(RIDER_ROAR_TAG)) {
            mount.removeTag(RIDER_ROAR_TAG);
            performRiderRoar(mount, config);
        }

        long now = mount.level().getGameTime();
        Long attackUntil = RIDER_ATTACK_UNTIL.get(mount.getUUID());
        if (attackUntil != null && now >= attackUntil) {
            RIDER_ATTACK_UNTIL.remove(mount.getUUID());
            mount.setRiderAttacking(false);
        }
        Long roarUntil = RIDER_ROAR_UNTIL.get(mount.getUUID());
        if (roarUntil != null && now >= roarUntil) {
            RIDER_ROAR_UNTIL.remove(mount.getUUID());
            mount.setRiderRoaring(false);
        }
    }

    private static void performRiderAttack(BHCreatureEntity mount, Player rider, RiderAttackConfig config) {
        long now = mount.level().getGameTime();
        if (RIDER_ATTACK_COOLDOWNS.getOrDefault(mount.getUUID(), 0L) > now) {
            return;
        }
        RIDER_ATTACK_COOLDOWNS.put(mount.getUUID(), now + config.cooldownTicks());
        mount.setRiderAttacking(true);
        RIDER_ATTACK_UNTIL.put(mount.getUUID(), now + 20L);

        Vec3 look = rider.getLookAngle();
        double horizontal = Math.max(0.001D, Math.hypot(look.x, look.z));
        double dirX = look.x / horizontal;
        double dirZ = look.z / horizontal;
        double minDot = Math.cos(Math.toRadians(config.arcDegrees() * 0.5D));
        AABB area = mount.getBoundingBox().inflate(config.range());
        for (LivingEntity target : mount.level().getEntitiesOfClass(LivingEntity.class, area,
                candidate -> candidate != mount && candidate != rider && candidate.isAlive()
                        && !candidate.isAlliedTo(mount)
                        && !candidate.getTags().contains("tamed")
                        && !(candidate instanceof Player)
                        && !(candidate instanceof TamableAnimal tame && tame.isTame())
                        && !(candidate instanceof BHCreatureEntity creature && creature.isTame()))) {
            double dx = target.getX() - mount.getX();
            double dz = target.getZ() - mount.getZ();
            double distance = Math.hypot(dx, dz);
            if (distance > config.range() || distance > 0.3D
                    && (dx * dirX + dz * dirZ) / distance < minDot) {
                continue;
            }
            if (target.hurt(rider.damageSources().playerAttack(rider), config.damage())
                    && config.bleed()) {
                applyBleeding(target);
            }
        }
    }

    private static void performRiderRoar(BHCreatureEntity mount, RiderAttackConfig config) {
        long now = mount.level().getGameTime();
        if (RIDER_ROAR_COOLDOWNS.getOrDefault(mount.getUUID(), 0L) > now) {
            return;
        }
        RIDER_ROAR_COOLDOWNS.put(mount.getUUID(), now + config.roarCooldownTicks());
        mount.setRiderRoaring(true);
        RIDER_ROAR_UNTIL.put(mount.getUUID(), now + 45L);
        if ("huehuecanauhtlus".equals(mount.getSpeciesId())) {
            mount.setHuehueMark(1);
        }
        mount.level().playSound(null, mount.blockPosition(), SoundEvents.RAVAGER_ROAR,
                SoundSource.NEUTRAL, 1.0F, 0.9F);
    }

    private record RiderAttackConfig(double range, float damage, int cooldownTicks,
                                     double arcDegrees, boolean bleed, int roarCooldownTicks) {
    }

    private static void tickHutaraptorGlide(BHCreatureEntity raptor) {
        if (raptor.isInWater()) {
            raptor.setHutaraptorGliding(false);
            return;
        }
        Player rider = raptor.getPassengers().stream()
                .filter(Player.class::isInstance)
                .map(Player.class::cast)
                .findFirst()
                .orElse(null);
        if (rider == null) {
            raptor.setHutaraptorGliding(false);
            return;
        }

        Vec3 raptorVelocity = raptor.getDeltaMovement();
        Vec3 riderVelocity = rider.getDeltaMovement();
        if (raptorVelocity.y < -0.1D && riderVelocity.y > 0.05D) {
            Vec3 view = rider.getLookAngle();
            raptor.setDeltaMovement(view.x * 0.35D, -0.22D, view.z * 0.35D);
            raptor.setHutaraptorGliding(true);
            raptor.hurtMarked = true;
            if (raptor.level() instanceof ServerLevel server && raptor.tickCount % 3 == 0) {
                server.sendParticles(ParticleTypes.SNOWFLAKE,
                        raptor.getX(), raptor.getY() + 0.1D, raptor.getZ(),
                        1, 0.25D, 0.05D, 0.25D, 0.0D);
            }
        } else {
            raptor.setHutaraptorGliding(false);
        }
    }

    private static void tickSabertoothSalmon(BHCreatureEntity salmon) {
        if (!salmon.isInWater() || salmon.getTarget() != null || salmon.tickCount % 20 != 0) {
            return;
        }
        long now = salmon.level().getGameTime();
        if (SABER_JUMP_COOLDOWNS.getOrDefault(salmon.getUUID(), 0L) > now) {
            return;
        }

        boolean busy = false;
        AABB nearby = salmon.getBoundingBox().inflate(10.0D);
        for (Player player : salmon.level().getEntitiesOfClass(Player.class, nearby)) {
            if (player.isSpectator() || player.distanceToSqr(salmon) > 100.0D) {
                continue;
            }
            ItemStack main = player.getMainHandItem();
            ItemStack off = player.getOffhandItem();
            if (main.is(Items.ROTTEN_FLESH) || main.is(Items.BONE)
                    || off.is(Items.ROTTEN_FLESH) || off.is(Items.BONE)) {
                busy = true;
                break;
            }
        }
        if (busy) {
            return;
        }

        int nearbySalmons = salmon.level().getEntitiesOfClass(BHCreatureEntity.class,
                salmon.getBoundingBox().inflate(2.5D),
                candidate -> candidate != salmon && "sabertooth_salmon".equals(candidate.getSpeciesId())).size();
        if (nearbySalmons > 0) {
            return;
        }

        BlockPos origin = salmon.blockPosition();
        boolean nearSurface = false;
        for (int y = 1; y <= 4; y++) {
            if (salmon.level().getBlockState(origin.above(y)).isAir()) {
                nearSurface = true;
                break;
            }
        }
        if (!nearSurface || salmon.getDeltaMovement().y >= 0.3D) {
            return;
        }

        Vec3 look = salmon.getLookAngle();
        salmon.setDeltaMovement(salmon.getDeltaMovement().add(
                look.x * 1.15D, 1.5D, look.z * 1.15D));
        salmon.hurtMarked = true;
        salmon.level().playSound(null, origin, SoundEvents.DOLPHIN_JUMP,
                SoundSource.NEUTRAL, 0.8F, 0.9F + salmon.getRandom().nextFloat() * 0.2F);
        SABER_JUMP_COOLDOWNS.put(salmon.getUUID(), now + 200L);
    }


    private static final Set<String> THYLA_PREY_TYPES = Set.of(
            "both:gallimimus", "both:ara_erythrocephala", "both:ara_erythrocephala_egg",
            "boh:archelon", "boh:baluar", "both:horseshoe_crab", "boh:diplocaulus",
            "both:dodo", "both:dodo_egg", "both:fertile_dodo_egg", "both:gallimimus_egg",
            "both:huehuecanauhtlus_egg", "both:ichtyornis", "both:ichtyornis_egg",
            "boh:lambeosaurus", "boh:lambeosaurus_egg", "both:maip", "both:maip_egg",
            "both:microraptor", "both:microraptor_egg", "boh:palaeoniscum",
            "boh:hutaraptor", "boh:hutaraptor_egg", "both:sabertooth_salmon",
            "boh:slovenicus", "both:stenonichus", "both:stenonichus_egg",
            "boh:thoracopterus", "both:thylacine", "both:postosuchus", "both:postosuchus_egg",
            "minecraft:chicken", "minecraft:rabbit", "minecraft:cat", "minecraft:ocelot",
            "minecraft:fox", "minecraft:wolf", "minecraft:parrot", "minecraft:bat",
            "minecraft:bee", "minecraft:frog", "minecraft:tadpole", "minecraft:cod",
            "minecraft:salmon", "minecraft:tropical_fish", "minecraft:pufferfish",
            "minecraft:silverfish", "minecraft:endermite", "minecraft:cave_spider",
            "minecraft:axolotl", "minecraft:allay", "minecraft:armadillo",
            "minecraft:sheep", "minecraft:pig", "minecraft:cow", "minecraft:mooshroom",
            "minecraft:goat", "minecraft:panda", "minecraft:llama", "minecraft:trader_llama",
            "minecraft:turtle", "minecraft:donkey", "minecraft:mule", "minecraft:horse"
    );
    private static final Set<String> THYLA_SMALL_ADULTS = Set.of(
            "both:ara_erythrocephala", "both:dodo", "both:dodo_egg", "both:fertile_dodo_egg",
            "both:huehuecanauhtlus_egg", "both:ichtyornis", "both:ichtyornis_egg",
            "both:microraptor", "both:microraptor_egg", "boh:palaeoniscum",
            "boh:slovenicus", "boh:thoracopterus", "both:thylacine",
            "minecraft:chicken", "minecraft:rabbit", "minecraft:cat", "minecraft:ocelot",
            "minecraft:fox", "minecraft:wolf", "minecraft:parrot", "minecraft:bat",
            "minecraft:bee", "minecraft:frog", "minecraft:tadpole", "minecraft:cod",
            "minecraft:salmon", "minecraft:tropical_fish", "minecraft:pufferfish",
            "minecraft:silverfish", "minecraft:endermite", "minecraft:cave_spider",
            "minecraft:axolotl", "minecraft:allay", "minecraft:armadillo"
    );

    private static void markThylacinePrey(LivingEntity entity) {
        if (entity instanceof Player) {
            return;
        }
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        if (!THYLA_PREY_TYPES.contains(id)) {
            return;
        }
        boolean baby = entity instanceof AgeableMob ageable && ageable.isBaby();
        if (baby || THYLA_SMALL_ADULTS.contains(id)) {
            entity.addTag("presa_tilacino");
        } else {
            entity.removeTag("presa_tilacino");
        }
    }

    private static void onThylacineHurt(BHCreatureEntity thylacine, LivingEntity attacker) {
        long now = thylacine.level().getGameTime();
        if (attacker != null && attacker != thylacine
                && !(thylacine.isTame() && attacker instanceof Player)
                && !"thylacine".equals(attacker instanceof BHCreatureEntity c ? c.getSpeciesId() : "")) {
            attacker.addTag("colera_tilacino");
        }

        long cooldown = THYLACINE_ROAR_COOLDOWNS.getOrDefault(thylacine.getUUID(), 0L);
        if (now >= cooldown) {
            thylacine.setThylacineRoaring(true);
            THYLACINE_ROAR_UNTIL.put(thylacine.getUUID(), now + 45L);
            THYLACINE_ROAR_COOLDOWNS.put(thylacine.getUUID(), now + 205L);
            thylacine.level().playSound(null, thylacine.blockPosition(), SoundEvents.WOLF_GROWL,
                    SoundSource.NEUTRAL, 1.5F, 0.8F);
        }
    }

    private static void tickThylacineRoar(BHCreatureEntity thylacine) {
        Long until = THYLACINE_ROAR_UNTIL.get(thylacine.getUUID());
        if (until != null && thylacine.level().getGameTime() >= until) {
            THYLACINE_ROAR_UNTIL.remove(thylacine.getUUID());
            thylacine.setThylacineRoaring(false);
        }
    }

    @SubscribeEvent
    public static void clearThylacineRageTarget(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead instanceof BHCreatureEntity ichthy && "ichtyornis".equals(ichthy.getSpeciesId())) {
            BHIchtyornisAI.onDeath(ichthy);
        }
        dead.removeTag("colera_tilacino");
        THYLACINE_ROAR_UNTIL.remove(dead.getUUID());
    }



    @SubscribeEvent
    public static void onJukeboxInteract(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !level.getBlockState(event.getPos()).is(Blocks.JUKEBOX)) {
            return;
        }
        ACTIVE_JUKEBOXES.computeIfAbsent(level, ignored -> new HashMap<>())
                .computeIfAbsent(event.getPos().immutable(), ignored -> new HashMap<>());
    }

    @SubscribeEvent
    public static void onJukeboxLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.getGameTime() % 10L != 0L) {
            return;
        }
        Map<BlockPos, Map<UUID, BHCreatureEntity>> jukeboxes = ACTIVE_JUKEBOXES.get(level);
        if (jukeboxes == null || jukeboxes.isEmpty()) {
            return;
        }

        var iterator = jukeboxes.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            BlockPos pos = entry.getKey();
            Map<UUID, BHCreatureEntity> tracked = entry.getValue();
            if (!level.getBlockState(pos).is(Blocks.JUKEBOX)
                    || !(level.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox)
                    || !jukebox.isRecordPlaying()) {
                tracked.values().forEach(entity -> {
                    if (entity.isAlive()) entity.setCanDance(false);
                });
                iterator.remove();
                continue;
            }

            AABB area = new AABB(pos).inflate(7.0D);
            Set<UUID> seen = new HashSet<>();
            for (BHCreatureEntity entity : level.getEntitiesOfClass(BHCreatureEntity.class, area,
                    candidate -> canUseJukeboxDance(candidate))) {
                if (entity.position().distanceToSqr(Vec3.atCenterOf(pos)) > 49.0D) {
                    continue;
                }
                seen.add(entity.getUUID());
                tracked.put(entity.getUUID(), entity);
                entity.setCanDance(true);
            }

            var oldEntities = tracked.entrySet().iterator();
            while (oldEntities.hasNext()) {
                var trackedEntry = oldEntities.next();
                if (!seen.contains(trackedEntry.getKey())) {
                    BHCreatureEntity entity = trackedEntry.getValue();
                    if (entity.isAlive()) entity.setCanDance(false);
                    oldEntities.remove();
                }
            }
        }

        if (jukeboxes.isEmpty()) {
            ACTIVE_JUKEBOXES.remove(level);
        }
    }

    private static boolean canUseJukeboxDance(BHCreatureEntity entity) {
        if (entity.isBaby() || entity.isPassenger() || entity.isOrderedToSit()
                || entity.isSleeping() || entity.getTarget() != null || entity.isInWater()
                || entity.isSprinting() || !entity.onGround()
                || entity.getDeltaMovement().horizontalDistanceSqr() > 0.0009D) {
            return false;
        }
        return "dodo".equals(entity.getSpeciesId()) || "hutaraptor".equals(entity.getSpeciesId());
    }

    private static void tickMaip(BHCreatureEntity maip) {
        if (maip.level().dimension() == net.minecraft.world.level.Level.OVERWORLD
                && maip.getTags().contains("maip_natural")) {
            long time = Math.floorMod(maip.level().getDayTime(), 24000L);
            boolean night = time >= 13000L && time < 23000L;
            if (night) {
                maip.removeTag("maip_natural");
            } else {
                maip.discard();
                MAIP_ROAR_COOLDOWNS.remove(maip.getUUID());
                return;
            }
        }

        if (maip.tickCount % 20 != 0) {
            return;
        }
        long now = maip.level().getGameTime();
        if (!maip.isMaipRoarCooldown()) {
            MAIP_ROAR_COOLDOWNS.remove(maip.getUUID());
            return;
        }
        long started = MAIP_ROAR_COOLDOWNS.computeIfAbsent(maip.getUUID(), ignored -> now);
        if (now - started >= 180L) {
            maip.setMaipRoarCooldown(false);
            MAIP_ROAR_COOLDOWNS.remove(maip.getUUID());
        }
    }

    private static void tickLambeGrazing(BHCreatureEntity lambeo) {
        LambeGrazingState state = LAMBE_GRAZING.computeIfAbsent(
                lambeo.getUUID(), ignored -> new LambeGrazingState());

        if (state.untilTick > 0L) {
            if (lambeo.level().getGameTime() >= state.untilTick) {
                if (state.blockToEat != null) {
                    var grass = lambeo.level().getBlockState(state.blockToEat);
                    String path = BuiltInRegistries.BLOCK.getKey(grass.getBlock()).getPath();
                    if (path.equals("grass_block")) {
                        lambeo.level().setBlock(state.blockToEat, Blocks.DIRT.defaultBlockState(), 3);
                    } else if (path.equals("tall_grass") || path.equals("short_dry_grass")
                            || path.equals("tall_dry_grass")) {
                        lambeo.level().destroyBlock(state.blockToEat, false);
                    }
                }
                state.untilTick = 0L;
                state.blockToEat = null;
                lambeo.setLambeGrazing(false);
                lambeo.setNoAi(false);
            } else {
                lambeo.setLambeGrazing(true);
                lambeo.setNoAi(true);
                lambeo.setDeltaMovement(0.0D, lambeo.getDeltaMovement().y, 0.0D);
            }
            return;
        }

        boolean sampleTick = lambeo.isBaby() ? lambeo.tickCount % 20 == 0 : lambeo.tickCount % 40 == 0;
        if (!sampleTick || !lambeo.onGround() || lambeo.isInWater() || lambeo.isPassenger()
                || lambeo.isSleeping() || lambeo.getTarget() != null || lambeo.isSprinting()) {
            return;
        }

        float chance = lambeo.isBaby() ? 0.02F : 0.001F;
        if (lambeo.getRandom().nextFloat() >= chance) {
            return;
        }

        BlockPos feet = lambeo.blockPosition();
        BlockPos soilPos = feet.below();
        BlockPos candidate = lambeo.level().getBlockState(feet).isAir() ? soilPos : feet;
        String id = BuiltInRegistries.BLOCK.getKey(lambeo.level().getBlockState(candidate).getBlock()).getPath();
        if (!id.equals("grass_block") && !id.equals("tall_grass")
                && !id.equals("short_dry_grass") && !id.equals("tall_dry_grass")) {
            return;
        }

        state.blockToEat = candidate.immutable();
        state.untilTick = lambeo.level().getGameTime() + 40L;
        lambeo.setLambeGrazing(true);
        lambeo.setNoAi(true);
        lambeo.getNavigation().stop();
        lambeo.setDeltaMovement(0.0D, lambeo.getDeltaMovement().y, 0.0D);
    }

    private static void applyLambeAxeCombo(Player player) {
        if (player.getTags().contains("axe_1")) {
            player.removeTag("axe_1");
            player.removeTag("axe_2");
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.BLINDNESS, 40, 0, false, true, true));
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, true, true));
        } else {
            player.addTag("axe_1");
        }
    }

    private static final class LambeGrazingState {
        private long untilTick;
        private BlockPos blockToEat;
    }

    private static void tickMicroraptorPlayerPassenger(Player player) {
        if (!player.isShiftKeyDown() && !player.isInWater()) {
            return;
        }
        List<Entity> passengers = List.copyOf(player.getPassengers());
        for (Entity passenger : passengers) {
            if (!(passenger instanceof BHCreatureEntity micro)
                    || !"microraptor".equals(micro.getSpeciesId())) {
                continue;
            }
            player.ejectPassengers();
            Vec3 look = player.getLookAngle();
            micro.stopRiding();
            micro.moveTo(player.getX() - look.x * 1.5D,
                    player.getY(), player.getZ() - look.z * 1.5D,
                    player.getYRot(), 0.0F);
            micro.setDeltaMovement(Vec3.ZERO);
            micro.setMicroraptorGliding(false);
            micro.hurtMarked = true;
        }
    }

    private static void tickMicroraptor(BHCreatureEntity micro) {
        if (micro.isBaby() || micro.isPassenger()) {
            micro.setMicroraptorGliding(false);
            return;
        }

        if (!micro.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)) {
            micro.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.SLOW_FALLING,
                    9999999, 0, false, false, false));
        }

        BlockPos position = micro.blockPosition();
        boolean inLiquid = micro.isInWater()
                || !micro.level().getFluidState(position).isEmpty()
                && !micro.level().getFluidState(position).is(net.minecraft.tags.FluidTags.WATER);
        boolean midAir = !micro.onGround();
        Vec3 velocity = micro.getDeltaMovement();

        if (!inLiquid && midAir && velocity.y < -0.01D) {
            micro.setMicroraptorGliding(true);
            double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
            if (horizontalSpeed < 0.35D) {
                Vec3 view = micro.getLookAngle();
                micro.setDeltaMovement(velocity.add(view.x * 0.04D, 0.0D, view.z * 0.04D));
                micro.hurtMarked = true;
            }
        } else {
            micro.setMicroraptorGliding(false);
        }
    }

    @SubscribeEvent
    public static void onMicroraptorBreed(BabyEntitySpawnEvent event) {
        if (!(event.getParentA() instanceof BHCreatureEntity parentA)
                || !(event.getParentB() instanceof BHCreatureEntity parentB)
                || !"microraptor".equals(parentA.getSpeciesId())
                || !"microraptor".equals(parentB.getSpeciesId())
                || !(parentA.level() instanceof ServerLevel level)) {
            return;
        }
        var eggItem = BHRegistries.REGISTERED_ITEMS.get("microraptor_egg");
        if (eggItem == null) {
            return;
        }
        Vec3 midpoint = parentA.position().add(parentB.position()).scale(0.5D);
        net.minecraft.world.entity.item.ItemEntity egg = new net.minecraft.world.entity.item.ItemEntity(
                level, midpoint.x, midpoint.y + 0.25D, midpoint.z,
                new ItemStack(eggItem.get()));
        level.addFreshEntity(egg);
        level.playSound(null, BlockPos.containing(midpoint), SoundEvents.CHICKEN_EGG,
                SoundSource.NEUTRAL, 0.7F, 1.0F);
        event.setCanceled(true);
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


    private static void tickDodoWater(BHCreatureEntity dodo) {
        DodoWaterState state = DODO_WATER.computeIfAbsent(dodo.getUUID(), ignored -> new DodoWaterState());
        if (dodo.tickCount % 2 != 0) {
            return;
        }

        double x = dodo.getX();
        double y = dodo.getY();
        double z = dodo.getZ();
        boolean wet = dodo.isInWater();
        if (!wet) {
            for (double offset : new double[] {-0.7D, -0.2D, 0.1D, 0.4D, 0.8D}) {
                if (dodo.level().getFluidState(BlockPos.containing(x, y + offset, z)).is(FluidTags.WATER)) {
                    wet = true;
                    break;
                }
            }
        }

        if (!state.initialized) {
            state.initialized = true;
            state.wet = wet;
            dodo.setDodoWet(wet);
            return;
        }

        if (wet) {
            state.dryTicks = 0;
            if (!state.wet) {
                state.wet = true;
                dodo.setDodoWet(true);
            }
        } else if (state.wet) {
            state.dryTicks += 2;
            if (state.dryTicks >= 20) {
                state.wet = false;
                state.dryTicks = 0;
                dodo.setDodoWet(false);
            }
        }

        if (!state.wet || dodo.isPassenger() || dodo.isOrderedToSit()) {
            return;
        }

        double surface = findDodoWaterSurface(dodo.level(), x, y, z);
        if (Double.isNaN(surface) || y > surface + 0.5D) {
            return;
        }

        Vec3 velocity = dodo.getDeltaMovement();
        if (velocity.y > 0.15D) {
            return;
        }

        double difference = surface - 0.3D - y;
        double vertical = Math.max(-0.08D, Math.min(0.08D, 0.025D + difference * 0.3D));
        if (Math.abs(difference) < 0.02D) {
            vertical = 0.025D;
        }
        dodo.setDeltaMovement(velocity.x, vertical, velocity.z);
        dodo.hurtMarked = true;
    }

    private static double findDodoWaterSurface(net.minecraft.world.level.Level level,
                                               double x, double y, double z) {
        int baseY = Mth.floor(y + 0.4D);
        int found = Integer.MIN_VALUE;
        for (int offset = 0; offset < 4; offset++) {
            if (level.getFluidState(BlockPos.containing(x, baseY - offset, z)).is(FluidTags.WATER)) {
                found = baseY - offset;
                break;
            }
        }
        if (found == Integer.MIN_VALUE) {
            return Double.NaN;
        }
        int top = found;
        for (int offset = 0; offset < 12; offset++) {
            if (!level.getFluidState(BlockPos.containing(x, top + 1, z)).is(FluidTags.WATER)) {
                break;
            }
            top++;
        }
        return top + 0.88D;
    }

    private static final class DodoWaterState {
        private boolean initialized;
        private boolean wet;
        private int dryTicks;
    }


    private static final Set<String> DODO_DIG_GROUND = Set.of(
            "grass_block", "dirt", "coarse_dirt", "rooted_dirt", "podzol", "farmland", "mud"
    );

    public static boolean startDodoFlowerDig(BHCreatureEntity dodo, Player player, ItemStack held) {
        if (dodo.level().isClientSide || !"dodo".equals(dodo.getSpeciesId())
                || !dodo.isTame() || dodo.isBaby() || dodo.isInWater()
                || !dodo.onGround() || dodo.isPassenger() || dodo.isSleeping()
                || !isDodoDigGround(dodo)
                || !BuiltInRegistries.ITEM.getKey(held.getItem()).getPath().equals("glistering_melon_slice")) {
            return false;
        }

        DodoDigState state = DODO_DIG.computeIfAbsent(dodo.getUUID(), ignored -> new DodoDigState());
        if (state.startTick > 0L) {
            return false;
        }
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        beginDodoDig(dodo, state, true);
        return true;
    }

    private static boolean isDodoDigGround(BHCreatureEntity dodo) {
        BlockPos below = dodo.blockPosition().below();
        String block = BuiltInRegistries.BLOCK.getKey(dodo.level().getBlockState(below).getBlock()).getPath();
        return DODO_DIG_GROUND.contains(block);
    }

    private static void beginDodoDig(BHCreatureEntity dodo, DodoDigState state, boolean flowerMode) {
        state.startTick = dodo.level().getGameTime();
        state.flowerMode = flowerMode;
        state.lootSpawned = false;
        state.ate = false;
        state.heldItem = null;
        dodo.setDodoAction(1);
        dodo.setNoAi(true);
        dodo.getNavigation().stop();
        Vec3 velocity = dodo.getDeltaMovement();
        dodo.setDeltaMovement(0.0D, velocity.y, 0.0D);
    }

    private static void tickDodoDig(BHCreatureEntity dodo) {
        DodoDigState state = DODO_DIG.computeIfAbsent(dodo.getUUID(), ignored -> new DodoDigState());
        long now = dodo.level().getGameTime();

        if (state.startTick == 0L) {
            if (dodo.isBaby() || dodo.isTame() || dodo.isDodoWet() || !dodo.onGround()
                    || dodo.isInWater() || dodo.isPassenger() || dodo.isSleeping()) {
                return;
            }
            if (state.nextStartTick == 0L) {
                state.nextStartTick = now + 1200L;
                return;
            }
            if (now < state.nextStartTick) {
                return;
            }
            state.nextStartTick = now + 1200L;
            if (isDodoDigGround(dodo)) {
                beginDodoDig(dodo, state, false);
            }
            return;
        }

        if (dodo.isBaby() || dodo.isDodoWet() || dodo.isInWater() || !dodo.onGround()
                || dodo.isPassenger() || dodo.isSleeping()) {
            finishDodoDig(dodo, state, now);
            return;
        }

        long elapsed = now - state.startTick;
        if (!state.lootSpawned && elapsed >= 35L) {
            ItemStack loot;
            if (state.flowerMode) {
                loot = new ItemStack(dodo.getRandom().nextBoolean() ? Items.TORCHFLOWER_SEEDS : Items.PITCHER_POD);
            } else {
                Item[] food = {Items.WHEAT, Items.BEETROOT, Items.CARROT};
                loot = new ItemStack(food[dodo.getRandom().nextInt(food.length)]);
            }
            Vec3 view = dodo.getLookAngle();
            Vec3 beak = dodo.position().add(view.x * 0.45D, 0.55D, view.z * 0.45D);
            state.heldItem = new ItemEntity(dodo.level(), beak.x, beak.y, beak.z, loot);
            state.heldItem.setNoPickUpDelay();
            state.heldItem.setPickUpDelay(Short.MAX_VALUE);
            state.heldItem.setDeltaMovement(Vec3.ZERO);
            dodo.level().addFreshEntity(state.heldItem);
            state.lootSpawned = true;
        }

        if (!state.ate && elapsed >= 50L) {
            state.ate = true;
            if (state.flowerMode) {
                if (state.heldItem != null && state.heldItem.isAlive()) {
                    Vec3 view = dodo.getLookAngle();
                    Vec3 drop = dodo.position().add(view.x * 0.8D, 0.5D, view.z * 0.8D);
                    state.heldItem.setPos(drop.x, drop.y, drop.z);
                    state.heldItem.setDeltaMovement(view.x * 0.12D, 0.12D, view.z * 0.12D);
                    state.heldItem.setPickUpDelay(10);
                }
                dodo.setDodoAction(0);
                dodo.level().playSound(null, dodo.blockPosition(), SoundEvents.ITEM_PICKUP,
                        SoundSource.NEUTRAL, 0.6F, 1.1F);
            } else {
                dodo.setDodoAction(2);
                dodo.level().playSound(null, dodo.blockPosition(), SoundEvents.GENERIC_EAT,
                        SoundSource.NEUTRAL, 0.8F, 1.0F);
                if (dodo.level() instanceof ServerLevel server) {
                    server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            dodo.getX(), dodo.getY() + 0.5D, dodo.getZ(),
                            4, 0.15D, 0.1D, 0.15D, 0.0D);
                }
            }
        }

        if (elapsed >= 90L) {
            if (!state.flowerMode && state.heldItem != null && state.heldItem.isAlive()) {
                state.heldItem.discard();
            }
            finishDodoDig(dodo, state, now);
        }
    }

    private static void finishDodoDig(BHCreatureEntity dodo, DodoDigState state, long now) {
        if (!state.flowerMode && state.heldItem != null && state.heldItem.isAlive()) {
            state.heldItem.discard();
        }
        state.heldItem = null;
        state.startTick = 0L;
        state.flowerMode = false;
        state.lootSpawned = false;
        state.ate = false;
        state.nextStartTick = Math.max(state.nextStartTick, now + 40L);
        dodo.setDodoAction(0);
        dodo.setNoAi(false);
    }

    private static final class DodoDigState {
        private long startTick;
        private long nextStartTick;
        private boolean flowerMode;
        private boolean lootSpawned;
        private boolean ate;
        private ItemEntity heldItem;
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
