package com.notxine.boh;

import com.notxine.boh.generated.BHGeneratedCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = BHMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BHModEvents {
    private BHModEvents() {
    }

    @SubscribeEvent
    public static void registerSpawnPlacements(SpawnPlacementRegisterEvent event) {
        for (BHGeneratedCatalog.EntitySpec spec : BHGeneratedCatalog.ENTITIES) {
            if (!spec.spawnable() || spec.projectile() || spec.incubatingEgg()) {
                continue;
            }
            var registryEntry = BHRegistries.ENTITIES.get(spec.id());
            if (registryEntry == null) {
                continue;
            }
            boolean aquatic = "WATER_CREATURE".equals(spec.category()) || "WATER_AMBIENT".equals(spec.category());
            SpawnPlacements.Type placement = aquatic ? SpawnPlacements.Type.IN_WATER : SpawnPlacements.Type.ON_GROUND;
            Heightmap.Types heightmap = aquatic
                    ? Heightmap.Types.MOTION_BLOCKING
                    : Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
            event.register(
                    registryEntry.get(),
                    placement,
                    heightmap,
                    (entityType, level, reason, pos, random) -> {
                        if (aquatic) {
                            return level.getFluidState(pos).is(FluidTags.WATER);
                        }
                        BlockPos below = pos.below();
                        return level.getBlockState(pos).isAir()
                                && level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)
                                && level.getFluidState(pos).isEmpty();
                    },
                    SpawnPlacementRegisterEvent.Operation.REPLACE
            );
        }
    }

    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        for (BHGeneratedCatalog.EntitySpec spec : BHGeneratedCatalog.ENTITIES) {
            RegistryObject<EntityType<BHCreatureEntity>> entity = BHRegistries.ENTITIES.get(spec.id());
            if (entity != null) {
                event.put(entity.get(), BHCreatureEntity.createAttributes(spec).build());
            }
            var eggEntity = BHRegistries.INCUBATING_EGGS.get(spec.id());
            if (eggEntity != null) {
                event.put(eggEntity.get(), BHCreatureEntity.createAttributes(spec).build());
            }
        }
    }
}
