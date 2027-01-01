package com.absolutelynotxine.boh.registry;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import com.absolutelynotxine.boh.entity.AquaticCreatureEntity;
import com.absolutelynotxine.boh.entity.DiplocaulusEntity;
import com.absolutelynotxine.boh.entity.SabertoothSalmonEntity;
import com.absolutelynotxine.boh.entity.StenonichusEntity;
import com.absolutelynotxine.boh.entity.ArchelonEntity;
import com.absolutelynotxine.boh.entity.AnurognathusEntity;
import com.absolutelynotxine.boh.entity.AraEntity;
import com.absolutelynotxine.boh.entity.IchtyornisEntity;
import com.absolutelynotxine.boh.entity.HuehuecanauhtlusEntity;
import com.absolutelynotxine.boh.entity.GallimimusEntity;
import com.absolutelynotxine.boh.entity.PebasiconchaEntity;
import com.absolutelynotxine.boh.entity.SacabambaspisEntity;
import com.absolutelynotxine.boh.entity.CrabEntity;
import com.absolutelynotxine.boh.entity.SlovenicusEntity;
import com.absolutelynotxine.boh.entity.PlesiosaurusEntity;
import com.absolutelynotxine.boh.entity.MaipEntity;
import com.absolutelynotxine.boh.entity.PostosuchusEntity;
import com.absolutelynotxine.boh.entity.LambeosaurusEntity;
import com.absolutelynotxine.boh.entity.MajungasaurusEntity;
import com.absolutelynotxine.boh.entity.MicroraptorEntity;
import com.absolutelynotxine.boh.entity.HutaraptorEntity;
import com.absolutelynotxine.boh.entity.ThylacineEntity;
import com.absolutelynotxine.boh.entity.ThoracopterusEntity;
import com.absolutelynotxine.boh.entity.DodoEntity;
import com.absolutelynotxine.boh.entity.FertileDodoEggEntity;
import com.absolutelynotxine.boh.entity.GallimimusEggEntity;
import com.absolutelynotxine.boh.entity.PrehistoricEggProjectileEntity;
import com.absolutelynotxine.boh.entity.DunkleosteusEntity;
import com.absolutelynotxine.boh.entity.FlyingCreatureEntity;
import com.absolutelynotxine.boh.entity.GroundCreatureEntity;
import com.absolutelynotxine.boh.entity.BaluarEntity;
import com.absolutelynotxine.boh.entity.GranAlcaEntity;
import com.absolutelynotxine.boh.entity.PalaeoniscumEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.Difficulty;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.Mob;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

public final class ModEntityTypes {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, BeastsOfTheHorizon.MOD_ID);

    public static final RegistryObject<EntityType<DodoEntity>> DODO = ENTITY_TYPES.register(
            "dodo",
            () -> EntityType.Builder.of(DodoEntity::new, MobCategory.CREATURE)
                    .sized(0.65F, 0.6F)
                    .clientTrackingRange(8)
                    .build("dodo")
    );

    public static final RegistryObject<EntityType<DunkleosteusEntity>> DUNKLEOSTEUS = ENTITY_TYPES.register(
            "dunkleosteus",
            () -> EntityType.Builder.of(DunkleosteusEntity::new, MobCategory.WATER_CREATURE)
                    .sized(2.0F, 1.8F)
                    .clientTrackingRange(10)
                    .build("dunkleosteus")
    );

    public static final RegistryObject<EntityType<BaluarEntity>> BALUAR = ENTITY_TYPES.register(
            "baluar",
            () -> EntityType.Builder.of(BaluarEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.0F)
                    .clientTrackingRange(8)
                    .build("baluar")
    );
    public static final RegistryObject<EntityType<CrabEntity>> CRAB = ENTITY_TYPES.register(
            "crab",
            () -> EntityType.Builder.of(CrabEntity::new, MobCategory.CREATURE)
                    .sized(0.8F, 0.3F)
                    .clientTrackingRange(8)
                    .build("crab")
    );
    public static final RegistryObject<EntityType<GallimimusEntity>> GALLIMIMUS = ENTITY_TYPES.register(
            "gallimimus",
            () -> EntityType.Builder.of(GallimimusEntity::new, MobCategory.CREATURE)
                    .sized(1.0F, 2.5F)
                    .clientTrackingRange(8)
                    .build("gallimimus")
    );
    public static final RegistryObject<EntityType<GranAlcaEntity>> GRAN_ALCA = ENTITY_TYPES.register(
            "gran_alca",
            () -> EntityType.Builder.of(GranAlcaEntity::new, MobCategory.CREATURE)
                    .sized(0.90F, 1.80F)
                    .clientTrackingRange(8)
                    .build("gran_alca")
    );
    public static final RegistryObject<EntityType<LambeosaurusEntity>> LAMBEOSAURUS = ENTITY_TYPES.register(
            "lambeosaurus",
            () -> EntityType.Builder.of(LambeosaurusEntity::new, MobCategory.CREATURE)
                    .sized(2.2F, 3.1F)
                    .clientTrackingRange(10)
                    .build("lambeosaurus")
    );
    public static final RegistryObject<EntityType<MaipEntity>> MAIP = ENTITY_TYPES.register(
            "maip",
            () -> EntityType.Builder.of(MaipEntity::new, MobCategory.CREATURE)
                    .sized(1.30F, 1.80F)
                    .clientTrackingRange(10)
                    .build("maip")
    );
    public static final RegistryObject<EntityType<MajungasaurusEntity>> MAJUNGASAURUS = ENTITY_TYPES.register(
            "majungasaurus",
            () -> EntityType.Builder.of(MajungasaurusEntity::new, MobCategory.MONSTER)
                    .sized(1.6F, 3.0F)
                    .clientTrackingRange(10)
                    .build("majungasaurus")
    );
    public static final RegistryObject<EntityType<MicroraptorEntity>> MICRORAPTOR = ENTITY_TYPES.register(
            "microraptor",
            () -> EntityType.Builder.of(MicroraptorEntity::new, MobCategory.CREATURE)
                    .sized(0.5F, 0.6F)
                    .clientTrackingRange(8)
                    .build("microraptor")
    );
    public static final RegistryObject<EntityType<PebasiconchaEntity>> PEBASICONCHA = ENTITY_TYPES.register(
            "pebasiconcha",
            () -> EntityType.Builder.of(PebasiconchaEntity::new, MobCategory.CREATURE)
                    .sized(0.65F, 0.55F)
                    .clientTrackingRange(8)
                    .build("pebasiconcha")
    );
    public static final RegistryObject<EntityType<PostosuchusEntity>> POSTOSUCHUS = ENTITY_TYPES.register(
            "postosuchus",
            () -> EntityType.Builder.of(PostosuchusEntity::new, MobCategory.CREATURE)
                    .sized(1.1F, 1.3F)
                    .clientTrackingRange(10)
                    .build("postosuchus")
    );
    public static final RegistryObject<EntityType<HutaraptorEntity>> HUTARAPTOR = ENTITY_TYPES.register(
            "hutaraptor",
            () -> EntityType.Builder.of(HutaraptorEntity::new, MobCategory.CREATURE)
                    .sized(1.05F, 1.25F)
                    .clientTrackingRange(10)
                    .build("hutaraptor")
    );
    public static final RegistryObject<EntityType<StenonichusEntity>> STENONICHUS = ENTITY_TYPES.register(
            "stenonichus",
            () -> EntityType.Builder.of(StenonichusEntity::new, MobCategory.CREATURE)
                    .sized(0.80F, 1.30F)
                    .clientTrackingRange(8)
                    .build("stenonichus")
    );
    public static final RegistryObject<EntityType<ThylacineEntity>> THYLACINE = ENTITY_TYPES.register(
            "thylacine",
            () -> EntityType.Builder.of(ThylacineEntity::new, MobCategory.CREATURE)
                    .sized(0.7F, 0.9F)
                    .clientTrackingRange(8)
                    .build("thylacine")
    );

    public static final RegistryObject<EntityType<AnurognathusEntity>> ANUROGNATHUS = ENTITY_TYPES.register(
            "anurognathus",
            () -> EntityType.Builder.of(AnurognathusEntity::new, MobCategory.CREATURE)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(10)
                    .build("anurognathus")
    );
    public static final RegistryObject<EntityType<AraEntity>> ARA = ENTITY_TYPES.register(
            "ara",
            () -> EntityType.Builder.of(AraEntity::new, MobCategory.CREATURE)
                    .sized(0.5F, 0.9F)
                    .clientTrackingRange(10)
                    .build("ara")
    );
    public static final RegistryObject<EntityType<HuehuecanauhtlusEntity>> HUEHUECANUH_TLUS = ENTITY_TYPES.register(
            "huehuecanauhtlus",
            () -> EntityType.Builder.of(HuehuecanauhtlusEntity::new, MobCategory.CREATURE)
                    .sized(1.5F, 2.2F)
                    .clientTrackingRange(10)
                    .build("huehuecanauhtlus")
    );
    public static final RegistryObject<EntityType<IchtyornisEntity>> ICHTYORNIS = ENTITY_TYPES.register(
            "ichtyornis",
            () -> EntityType.Builder.of(IchtyornisEntity::new, MobCategory.CREATURE)
                    .sized(0.5F, 0.9F)
                    .clientTrackingRange(10)
                    .build("ichtyornis")
    );

    public static final RegistryObject<EntityType<ArchelonEntity>> ARCHELON = ENTITY_TYPES.register(
            "archelon",
            () -> EntityType.Builder.of(ArchelonEntity::new, MobCategory.CREATURE)
                    .sized(2.60F, 1.60F)
                    .clientTrackingRange(10)
                    .build("archelon")
    );
    public static final RegistryObject<EntityType<DiplocaulusEntity>> DIPLOCAULUS = ENTITY_TYPES.register(
            "diplocaulus",
            () -> EntityType.Builder.of(DiplocaulusEntity::new, MobCategory.WATER_CREATURE)
                    .sized(0.82F, 0.48F)
                    .clientTrackingRange(10)
                    .build("diplocaulus")
    );
    public static final RegistryObject<EntityType<PalaeoniscumEntity>> PALA_EONISCUM = ENTITY_TYPES.register(
            "palaeoniscum",
            () -> EntityType.Builder.of(PalaeoniscumEntity::new, MobCategory.WATER_AMBIENT)
                    .sized(0.60F, 0.72F)
                    .clientTrackingRange(10)
                    .build("palaeoniscum")
    );
    public static final RegistryObject<EntityType<PlesiosaurusEntity>> PLECIOSAURUS = ENTITY_TYPES.register(
            "pleciosaurus",
            () -> EntityType.Builder.of(PlesiosaurusEntity::new, MobCategory.WATER_CREATURE)
                    .sized(2.30F, 1.20F)
                    .clientTrackingRange(10)
                    .build("pleciosaurus")
    );
    public static final RegistryObject<EntityType<SabertoothSalmonEntity>> SABERTOOTH_SALMON = ENTITY_TYPES.register(
            "sabertooth_salmon",
            () -> EntityType.Builder.of(SabertoothSalmonEntity::new, MobCategory.WATER_CREATURE)
                    .sized(1.30F, 0.80F)
                    .clientTrackingRange(10)
                    .build("sabertooth_salmon")
    );
    public static final RegistryObject<EntityType<SacabambaspisEntity>> SACABAMBASPIS = ENTITY_TYPES.register(
            "sacabambaspis",
            () -> EntityType.Builder.of(SacabambaspisEntity::new, MobCategory.WATER_CREATURE)
                    .sized(0.55F, 0.35F)
                    .clientTrackingRange(10)
                    .build("sacabambaspis")
    );
    public static final RegistryObject<EntityType<SlovenicusEntity>> SLOVENICUS = ENTITY_TYPES.register(
            "slovenicus",
            () -> EntityType.Builder.of(SlovenicusEntity::new, MobCategory.WATER_AMBIENT)
                    .sized(0.40F, 0.80F)
                    .clientTrackingRange(10)
                    .build("slovenicus")
    );
    public static final RegistryObject<EntityType<ThoracopterusEntity>> THORACOPTERUS = ENTITY_TYPES.register(
            "thoracopterus",
            () -> EntityType.Builder.of(ThoracopterusEntity::new, MobCategory.WATER_CREATURE)
                    .sized(0.60F, 0.35F)
                    .clientTrackingRange(10)
                    .build("thoracopterus")
    );


    public static final RegistryObject<EntityType<FertileDodoEggEntity>> FERTILE_DODO_EGG = ENTITY_TYPES.register(
            "fertile_dodo_egg",
            () -> EntityType.Builder.of(FertileDodoEggEntity::new, MobCategory.MISC)
                    .sized(0.3F, 0.31F)
                    .clientTrackingRange(6)
                    .updateInterval(10)
                    .build("fertile_dodo_egg")
    );

    public static final RegistryObject<EntityType<GallimimusEggEntity>> GALLIMIMUS_EGG_ENTITY = ENTITY_TYPES.register(
            "gallimimus_egg_entity",
            () -> EntityType.Builder.of(GallimimusEggEntity::new, MobCategory.MISC)
                    .sized(0.375F, 0.7F)
                    .clientTrackingRange(6)
                    .updateInterval(10)
                    .build("gallimimus_egg_entity")
    );

    public static final RegistryObject<EntityType<PrehistoricEggProjectileEntity>> PREHISTORIC_EGG_PROJECTILE = ENTITY_TYPES.register(
            "prehistoric_egg_projectile",
            () -> EntityType.Builder.<PrehistoricEggProjectileEntity>of(PrehistoricEggProjectileEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("prehistoric_egg_projectile")
    );

    private ModEntityTypes() {
    }

    private static RegistryObject<EntityType<GroundCreatureEntity>> ground(String id, float width, float height) {
        return ENTITY_TYPES.register(id, () -> EntityType.Builder.of(GroundCreatureEntity::new, MobCategory.CREATURE)
                .sized(width, height)
                .clientTrackingRange(8)
                .build(id));
    }

    private static RegistryObject<EntityType<FlyingCreatureEntity>> flying(String id, float width, float height) {
        return ENTITY_TYPES.register(id, () -> EntityType.Builder.of(FlyingCreatureEntity::new, MobCategory.CREATURE)
                .sized(width, height)
                .clientTrackingRange(10)
                .build(id));
    }

    private static RegistryObject<EntityType<AquaticCreatureEntity>> aquatic(String id, float width, float height) {
        return ENTITY_TYPES.register(id, () -> EntityType.Builder.of(AquaticCreatureEntity::new, MobCategory.WATER_CREATURE)
                .sized(width, height)
                .clientTrackingRange(10)
                .build(id));
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(DODO.get(), DodoEntity.createAttributes().build());
        event.put(DUNKLEOSTEUS.get(), DunkleosteusEntity.createAttributes().build());
        event.put(BALUAR.get(), BaluarEntity.createAttributes().build());
        event.put(CRAB.get(), CrabEntity.createAttributes().build());
        event.put(GALLIMIMUS.get(), GallimimusEntity.createAttributes().build());
        event.put(GRAN_ALCA.get(), GranAlcaEntity.createAttributes().build());
        event.put(LAMBEOSAURUS.get(), LambeosaurusEntity.createAttributes().build());
        event.put(MAIP.get(), MaipEntity.createAttributes().build());
        event.put(MAJUNGASAURUS.get(), MajungasaurusEntity.createAttributes().build());
        event.put(MICRORAPTOR.get(), MicroraptorEntity.createAttributes().build());
        event.put(PEBASICONCHA.get(), GroundCreatureEntity.createAttributes(10.0D).build());
        event.put(POSTOSUCHUS.get(), PostosuchusEntity.createAttributes().build());
        event.put(HUTARAPTOR.get(), HutaraptorEntity.createAttributes().build());
        event.put(STENONICHUS.get(), StenonichusEntity.createAttributes().build());
        event.put(THYLACINE.get(), ThylacineEntity.createAttributes().build());
        event.put(ANUROGNATHUS.get(), AnurognathusEntity.createAttributes(6.0D).build());
        event.put(ARA.get(), AraEntity.createAttributes().build());
        event.put(HUEHUECANUH_TLUS.get(), HuehuecanauhtlusEntity.createAttributes().build());
        event.put(ICHTYORNIS.get(), IchtyornisEntity.createAttributes().build());
        event.put(ARCHELON.get(), ArchelonEntity.createAttributes().build());
        event.put(DIPLOCAULUS.get(), DiplocaulusEntity.createAttributes().build());
        event.put(PALA_EONISCUM.get(), PalaeoniscumEntity.createAttributes().build());
        event.put(PLECIOSAURUS.get(), PlesiosaurusEntity.createAttributes().build());
        event.put(SABERTOOTH_SALMON.get(), SabertoothSalmonEntity.createAttributes().build());
        event.put(SACABAMBASPIS.get(), SacabambaspisEntity.createAttributes(8.0D).build());
        event.put(SLOVENICUS.get(), SlovenicusEntity.createAttributes().build());
        event.put(THORACOPTERUS.get(), AquaticCreatureEntity.createAttributes().build());
    }

    public static void registerSpawnPlacements(SpawnPlacementRegisterEvent event) {
        registerGround(event, DODO);
        event.register(
                BALUAR.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (!Animal.checkAnimalSpawnRules(type, level, reason, pos, random)) {
                        return false;
                    }
                    if (reason == MobSpawnType.NATURAL) {
                        int brightness = level.getLevel().getMaxLocalRawBrightness(pos);
                        if (brightness < 8 || brightness > 15) {
                            return false;
                        }

                        int chunkX = pos.getX() >> 4;
                        int chunkZ = pos.getZ() >> 4;
                        AABB chunkBounds = new AABB(
                                chunkX << 4,
                                level.getLevel().getMinBuildHeight(),
                                chunkZ << 4,
                                (chunkX + 1) << 4,
                                level.getLevel().getMaxBuildHeight(),
                                (chunkZ + 1) << 4
                        );
                        return level.getLevel().getEntitiesOfClass(BaluarEntity.class, chunkBounds).size() < 8;
                    }
                    return true;
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        event.register(
                CRAB.get(),
                SpawnPlacements.Type.NO_RESTRICTIONS,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (reason != MobSpawnType.NATURAL) {
                        return true;
                    }

                    String biomePath = level.getLevel().registryAccess()
                            .registryOrThrow(Registries.BIOME)
                            .getKey(level.getLevel().getBiome(pos).value())
                            .getPath();
                    boolean inWater = level.getLevel().getFluidState(pos).is(FluidTags.WATER);
                    BlockPos floor = pos.below();
                    boolean sand = level.getLevel().getBlockState(floor).is(Blocks.SAND);
                    boolean clay = level.getLevel().getBlockState(floor).is(Blocks.CLAY);

                    int cap = biomePath.equals("beach") ? 2 : 5;
                    int chunkX = pos.getX() >> 4;
                    int chunkZ = pos.getZ() >> 4;
                    AABB chunkBounds = new AABB(
                            chunkX << 4,
                            level.getLevel().getMinBuildHeight(),
                            chunkZ << 4,
                            (chunkX + 1) << 4,
                            level.getLevel().getMaxBuildHeight(),
                            (chunkZ + 1) << 4
                    );
                    if (level.getLevel().getEntitiesOfClass(CrabEntity.class, chunkBounds).size() >= cap) {
                        return false;
                    }

                    if (biomePath.equals("beach")) {
                        return pos.getY() >= 63 && pos.getY() <= 65 && sand;
                    }
                    if (biomePath.equals("lush_caves")) {
                        return clay && (inWater || level.getLevel().getBlockState(pos).isAir());
                    }
                    if (biomePath.equals("warm_ocean") || biomePath.equals("lukewarm_ocean")
                            || biomePath.equals("deep_lukewarm_ocean")) {
                        return pos.getY() <= 64 && (inWater || level.getLevel().getBlockState(pos).isAir());
                    }
                    return false;
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        registerGround(event, GALLIMIMUS);
        event.register(
                GRAN_ALCA.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (reason != MobSpawnType.NATURAL) {
                        return Animal.checkAnimalSpawnRules(type, level, reason, pos, random);
                    }
                    var world = level.getLevel();
                    var biome = world.getBiome(pos);
                    boolean coldCoast = (biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_OCEAN))
                            && biome.value().getBaseTemperature() <= 0.2F;
                    if (!coldCoast || world.getMaxLocalRawBrightness(pos) < 7) {
                        return false;
                    }
                    String ground = BuiltInRegistries.BLOCK.getKey(world.getBlockState(pos.below()).getBlock()).getPath();
                    if (!switch (ground) {
                        case "ice", "packed_ice", "blue_ice", "snow", "snow_layer", "snow_block", "sand", "gravel" -> true;
                        default -> false;
                    }) {
                        return false;
                    }
                    AABB populationArea = new AABB(pos).inflate(24.0D, 8.0D, 24.0D);
                    if (world.getEntitiesOfClass(GranAlcaEntity.class, populationArea).size() >= 5) {
                        return false;
                    }
                    return Animal.checkAnimalSpawnRules(type, level, reason, pos, random);
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        registerGround(event, LAMBEOSAURUS);
        event.register(
                MAIP.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (reason == MobSpawnType.NATURAL) {
                        long time = Math.floorMod(level.getLevel().getDayTime(), 24000L);
                        if (time < 13000L || time >= 23000L) {
                            return false;
                        }
                    }
                    return Animal.checkAnimalSpawnRules(type, level, reason, pos, random);
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        event.register(
                MAJUNGASAURUS.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (reason != MobSpawnType.NATURAL) {
                        return true;
                    }
                    if (level.getLevel().getDifficulty() == Difficulty.PEACEFUL
                            || level.getLevel().getMaxLocalRawBrightness(pos) > 7) {
                        return false;
                    }
                    int chunkX = pos.getX() >> 4;
                    int chunkZ = pos.getZ() >> 4;
                    AABB chunkBounds = new AABB(
                            chunkX << 4,
                            level.getLevel().getMinBuildHeight(),
                            chunkZ << 4,
                            (chunkX + 1) << 4,
                            level.getLevel().getMaxBuildHeight(),
                            (chunkZ + 1) << 4
                    );
                    return level.getLevel().getEntitiesOfClass(MajungasaurusEntity.class, chunkBounds).isEmpty()
                            && Animal.checkAnimalSpawnRules(type, level, reason, pos, random);
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        registerGround(event, MICRORAPTOR);
        registerGround(event, PEBASICONCHA);
        registerGround(event, POSTOSUCHUS);
        registerGround(event, HUTARAPTOR);
        registerStenonichusSpawn(event);
        event.register(
                THYLACINE.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (!Animal.checkAnimalSpawnRules(type, level, reason, pos, random)) {
                        return false;
                    }
                    if (reason != MobSpawnType.NATURAL) {
                        return true;
                    }
                    int brightness = level.getLevel().getMaxLocalRawBrightness(pos);
                    if (brightness < 8 || brightness > 15) {
                        return false;
                    }
                    AABB densityArea = new AABB(pos).inflate(8.0D, 8.0D, 8.0D);
                    return level.getLevel().getEntitiesOfClass(
                            ThylacineEntity.class,
                            densityArea
                    ).size() < 8;
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        event.register(
                ANUROGNATHUS.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (!Animal.checkAnimalSpawnRules(type, level, reason, pos, random)) {
                        return false;
                    }
                    if (reason != MobSpawnType.NATURAL) {
                        return true;
                    }
                    int chunkX = pos.getX() >> 4;
                    int chunkZ = pos.getZ() >> 4;
                    AABB chunkBounds = new AABB(
                            chunkX << 4,
                            level.getLevel().getMinBuildHeight(),
                            chunkZ << 4,
                            (chunkX + 1) << 4,
                            level.getLevel().getMaxBuildHeight(),
                            (chunkZ + 1) << 4
                    );
                    return level.getLevel().getEntitiesOfClass(
                            AnurognathusEntity.class,
                            chunkBounds
                    ).size() < 4;
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        registerGround(event, ARA);
        event.register(
                HUEHUECANUH_TLUS.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (!Animal.checkAnimalSpawnRules(type, level, reason, pos, random)) {
                        return false;
                    }
                    if (reason == MobSpawnType.NATURAL) {
                        int brightness = level.getLevel().getMaxLocalRawBrightness(pos);
                        if (brightness < 8 || brightness > 15) {
                            return false;
                        }

                        int chunkX = pos.getX() >> 4;
                        int chunkZ = pos.getZ() >> 4;
                        AABB chunkBounds = new AABB(
                                chunkX << 4,
                                level.getLevel().getMinBuildHeight(),
                                chunkZ << 4,
                                (chunkX + 1) << 4,
                                level.getLevel().getMaxBuildHeight(),
                                (chunkZ + 1) << 4
                        );
                        return level.getLevel().getEntitiesOfClass(HuehuecanauhtlusEntity.class, chunkBounds).size() < 8;
                    }
                    return true;
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        event.register(
                ICHTYORNIS.get(),
                SpawnPlacements.Type.NO_RESTRICTIONS,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (reason != MobSpawnType.NATURAL) {
                        return true;
                    }

                    int chunkX = pos.getX() >> 4;
                    int chunkZ = pos.getZ() >> 4;
                    AABB chunkBounds = new AABB(
                            chunkX << 4,
                            level.getLevel().getMinBuildHeight(),
                            chunkZ << 4,
                            (chunkX + 1) << 4,
                            level.getLevel().getMaxBuildHeight(),
                            (chunkZ + 1) << 4
                    );
                    if (level.getLevel().getEntitiesOfClass(IchtyornisEntity.class, chunkBounds).size() >= 4) {
                        return false;
                    }

                    var biome = level.getLevel().getBiome(pos);
                    boolean inWater = level.getLevel().getBlockState(pos).getFluidState().is(FluidTags.WATER);
                    if (inWater) {
                        return pos.getY() >= 54
                                && pos.getY() <= 62
                                && biome.is(BiomeTags.IS_OCEAN)
                                && !biome.is(BiomeTags.IS_DEEP_OCEAN);
                    }

                    BlockPos ground = pos.below();
                    boolean validSurface = level.getLevel().getBlockState(ground).is(Blocks.SAND)
                            || level.getLevel().getBlockState(ground).is(Blocks.GRAVEL);
                    int brightness = level.getLevel().getMaxLocalRawBrightness(pos);
                    return validSurface
                            && brightness >= 7
                            && brightness <= 15
                            && biome.is(BiomeTags.IS_BEACH)
                            && Animal.checkAnimalSpawnRules(type, level, reason, pos, random);
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        event.register(
                DUNKLEOSTEUS.get(),
                SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (reason != MobSpawnType.NATURAL) {
                        return true;
                    }
                    if (pos.getY() < 0 || pos.getY() > 64) {
                        return false;
                    }
                    int chunkX = pos.getX() >> 4;
                    int chunkZ = pos.getZ() >> 4;
                    AABB chunkBounds = new AABB(
                            chunkX << 4,
                            level.getLevel().getMinBuildHeight(),
                            chunkZ << 4,
                            (chunkX + 1) << 4,
                            level.getLevel().getMaxBuildHeight(),
                            (chunkZ + 1) << 4
                    );
                    return level.getLevel().getEntitiesOfClass(DunkleosteusEntity.class, chunkBounds).size() < 5
                            && WaterAnimal.checkSurfaceWaterAnimalSpawnRules(type, level, reason, pos, random);
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        event.register(
                ARCHELON.get(),
                SpawnPlacements.Type.NO_RESTRICTIONS,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ArchelonEntity::checkSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        registerDiplocaulusSpawn(event);
        event.register(
                PALA_EONISCUM.get(),
                SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) ->
                        Mob.checkMobSpawnRules(type, level, reason, pos, random)
                                && level.getFluidState(pos).is(FluidTags.WATER)
                                && (reason != MobSpawnType.NATURAL
                                || (pos.getY() >= 50 && pos.getY() <= 64
                                && level.getBiome(pos).is(BiomeTags.IS_OCEAN)
                                && level.getLevel().getEntitiesOfClass(
                                        PalaeoniscumEntity.class,
                                        new AABB(pos).inflate(16.0D, 8.0D, 16.0D)
                                ).size() < 8)),
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        registerWater(event, PLECIOSAURUS);
        registerSabertoothSalmonSpawn(event);
        event.register(
                SACABAMBASPIS.get(),
                SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> WaterAnimal.checkSurfaceWaterAnimalSpawnRules(type, level, reason, pos, random)
                        && (reason != MobSpawnType.NATURAL || hasNearbyLivingCoral(level, pos)),
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        event.register(
                SLOVENICUS.get(),
                SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (!Mob.checkMobSpawnRules(type, level, reason, pos, random)
                            || !level.getFluidState(pos).is(FluidTags.WATER)) {
                        return false;
                    }
                    if (reason != MobSpawnType.NATURAL) {
                        return true;
                    }
                    if (pos.getY() < 0 || pos.getY() > 64) {
                        return false;
                    }
                    AABB populationArea = new AABB(pos).inflate(20.0D, 8.0D, 20.0D);
                    return level.getLevel().getEntitiesOfClass(
                            SlovenicusEntity.class,
                            populationArea
                    ).size() < 20;
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        registerWater(event, THORACOPTERUS);
    }

    private static <T extends Animal> void registerGround(
            SpawnPlacementRegisterEvent event,
            RegistryObject<EntityType<T>> type
    ) {
        event.register(
                type.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Animal::checkAnimalSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
    }

    private static boolean hasNearbyLivingCoral(LevelAccessor level, net.minecraft.core.BlockPos origin) {
        for (int x = -6; x <= 6; x += 2) {
            for (int z = -6; z <= 6; z += 2) {
                for (int y = -10; y <= 1; y++) {
                    var pos = origin.offset(x, y, z);
                    String blockId = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                            .getKey(level.getBlockState(pos).getBlock()).getPath();
                    if (blockId.contains("coral") && !blockId.contains("dead_")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static <T extends WaterAnimal> void registerWater(
            SpawnPlacementRegisterEvent event,
            RegistryObject<EntityType<T>> type
    ) {
        event.register(
                type.get(),
                SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                WaterAnimal::checkSurfaceWaterAnimalSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
    }

    private static void registerStenonichusSpawn(SpawnPlacementRegisterEvent event) {
        event.register(
                STENONICHUS.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (!Animal.checkAnimalSpawnRules(type, level, reason, pos, random)) {
                        return false;
                    }
                    if (reason != MobSpawnType.NATURAL) {
                        return true;
                    }

                    var world = level.getLevel();
                    int brightness = world.getMaxLocalRawBrightness(pos);
                    if (brightness < 8 || brightness > 15) {
                        return false;
                    }

                    String biome = world.registryAccess().registryOrThrow(Registries.BIOME).getKey(world.getBiome(pos).value()).getPath();
                    boolean allowedBiome = switch (biome) {
                        case "plains", "dark_forest", "birch_forest", "old_growth_birch_forest",
                                "savanna", "savanna_plateau", "windswept_savanna",
                                "taiga", "snowy_taiga", "old_growth_pine_taiga",
                                "old_growth_spruce_taiga" -> true;
                        default -> false;
                    };
                    if (!allowedBiome) {
                        return false;
                    }

                    int chunkX = pos.getX() >> 4;
                    int chunkZ = pos.getZ() >> 4;
                    AABB chunkBounds = new AABB(
                            chunkX << 4,
                            world.getMinBuildHeight(),
                            chunkZ << 4,
                            (chunkX + 1) << 4,
                            world.getMaxBuildHeight(),
                            (chunkZ + 1) << 4
                    );
                    return world.getEntitiesOfClass(StenonichusEntity.class, chunkBounds).size() < 8;
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
    }

    private static void registerDiplocaulusSpawn(SpawnPlacementRegisterEvent event) {
        event.register(
                DIPLOCAULUS.get(),
                SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (!Mob.checkMobSpawnRules(type, level, reason, pos, random)
                            || !level.getFluidState(pos).is(FluidTags.WATER)) {
                        return false;
                    }
                    if (reason != MobSpawnType.NATURAL) {
                        return true;
                    }

                    String biome = level.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getKey(level.getLevel().getBiome(pos).value()).getPath();
                    boolean caveHabitat = biome.equals("lush_caves")
                            && level.getLevel().getBlockState(pos.below()).is(Blocks.CLAY);
                    boolean swampHabitat = (biome.equals("swamp") || biome.equals("mangrove_swamp"))
                            && pos.getY() >= 0 && pos.getY() <= 64;
                    if (!caveHabitat && !swampHabitat) {
                        return false;
                    }

                    AABB populationArea = new AABB(pos).inflate(16.0D, 8.0D, 16.0D);
                    return level.getLevel().getEntitiesOfClass(DiplocaulusEntity.class, populationArea).size() < 6;
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
    }

    private static void registerSabertoothSalmonSpawn(SpawnPlacementRegisterEvent event) {
        event.register(
                SABERTOOTH_SALMON.get(),
                SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (!Mob.checkMobSpawnRules(type, level, reason, pos, random)
                            || !level.getFluidState(pos).is(FluidTags.WATER)) {
                        return false;
                    }
                    if (reason != MobSpawnType.NATURAL) {
                        return true;
                    }
                    if (pos.getY() < 0 || pos.getY() > 64) {
                        return false;
                    }

                    var biome = level.getLevel().getBiome(pos);
                    String biomePath = level.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getKey(biome.value()).getPath();
                    if (!biome.is(BiomeTags.IS_OCEAN)
                            && !biomePath.equals("river")
                            && !biomePath.equals("frozen_river")) {
                        return false;
                    }

                    int chunkX = pos.getX() >> 4;
                    int chunkZ = pos.getZ() >> 4;
                    AABB chunkBounds = new AABB(
                            chunkX << 4,
                            level.getLevel().getMinBuildHeight(),
                            chunkZ << 4,
                            (chunkX + 1) << 4,
                            level.getLevel().getMaxBuildHeight(),
                            (chunkZ + 1) << 4
                    );
                    return level.getLevel().getEntitiesOfClass(SabertoothSalmonEntity.class, chunkBounds).size() < 5;
                },
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
    }
}
