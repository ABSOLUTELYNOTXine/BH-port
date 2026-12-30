package com.notxine.boh;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(BHMod.MOD_ID)
public final class BHMod {
    public static final String MOD_ID = "boh";

    public BHMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        BHRegistries.register(modBus);
    }
}
