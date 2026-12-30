package com.absolutelynotxine.boh.world;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraftforge.event.world.BiomeLoadingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

@Mod.EventBusSubscriber(
        modid = BeastsOfTheHorizon.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class ModWorldEvents {
    private static final Set<String> DODO_BIOMES = Set.of(
            "plains",
            "sunflower_plains",
            "forest",
            "flower_forest",
            "birch_forest",
            "old_growth_birch_forest",
            "meadow"
    );

    private ModWorldEvents() {
    }

    @SubscribeEvent
    public static void addDodoSpawns(BiomeLoadingEvent event) {
        ResourceLocation biome = event.getName();
        if (biome == null || !DODO_BIOMES.contains(biome.getPath())) {
            return;
        }

        event.getSpawns().getSpawner(MobCategory.CREATURE).add(
                new MobSpawnSettings.SpawnerData(ModEntityTypes.DODO.get(), 7, 2, 4)
        );
    }
}
