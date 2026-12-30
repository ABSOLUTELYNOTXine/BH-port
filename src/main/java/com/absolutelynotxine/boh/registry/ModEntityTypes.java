package com.absolutelynotxine.boh.registry;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import com.absolutelynotxine.boh.entity.DodoEntity;
import com.absolutelynotxine.boh.entity.DunkleosteusEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntityTypes {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, BeastsOfTheHorizon.MOD_ID);

    public static final RegistryObject<EntityType<DodoEntity>> DODO = ENTITY_TYPES.register(
            "dodo",
            () -> EntityType.Builder.of(DodoEntity::new, MobCategory.CREATURE)
                    .sized(0.75F, 0.85F)
                    .clientTrackingRange(8)
                    .build("dodo")
    );

    public static final RegistryObject<EntityType<DunkleosteusEntity>> DUNKLEOSTEUS = ENTITY_TYPES.register(
            "dunkleosteus",
            () -> EntityType.Builder.of(DunkleosteusEntity::new, MobCategory.WATER_CREATURE)
                    .sized(2.4F, 1.4F)
                    .clientTrackingRange(10)
                    .build("dunkleosteus")
    );

    private ModEntityTypes() {
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(DODO.get(), DodoEntity.createAttributes().build());
        event.put(DUNKLEOSTEUS.get(), DunkleosteusEntity.createAttributes().build());
    }

    public static void registerSpawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register(
                DODO.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Animal::checkAnimalSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
        event.register(
                DUNKLEOSTEUS.get(),
                SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                WaterAnimal::checkSurfaceWaterAnimalSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
    }
}
