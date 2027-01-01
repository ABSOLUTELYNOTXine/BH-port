package com.absolutelynotxine.boh;

import com.absolutelynotxine.boh.registry.ModBlocks;
import com.absolutelynotxine.boh.registry.ModCreativeTabs;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import com.absolutelynotxine.boh.registry.ModItems;
import com.absolutelynotxine.boh.registry.ModSounds;
import com.absolutelynotxine.boh.registry.ModParticles;
import com.absolutelynotxine.boh.registry.ModFeatures;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(BeastsOfTheHorizon.MOD_ID)
public final class BeastsOfTheHorizon {
    public static final String MOD_ID = "boh";

    public BeastsOfTheHorizon(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();

        ModBlocks.BLOCKS.register(modEventBus);
        ModFeatures.FEATURES.register(modEventBus);
        ModEntityTypes.ENTITY_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModSounds.SOUND_EVENTS.register(modEventBus);
        ModParticles.PARTICLE_TYPES.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        modEventBus.addListener(ModEntityTypes::registerAttributes);
        modEventBus.addListener(ModEntityTypes::registerSpawnPlacements);
    }
}
