package com.absolutelynotxine.boh.registry;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import com.absolutelynotxine.boh.worldgen.MultiBlockPlantFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, BeastsOfTheHorizon.MOD_ID);

    public static final RegistryObject<Feature<net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration>>
            MULTI_BLOCK_PLANT = FEATURES.register("multi_block_plant", MultiBlockPlantFeature::new);

    private ModFeatures() {
    }
}
