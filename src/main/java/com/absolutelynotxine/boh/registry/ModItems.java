package com.absolutelynotxine.boh.registry;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, BeastsOfTheHorizon.MOD_ID);

    public static final RegistryObject<Item> DODO_SPAWN_EGG = ITEMS.register(
            "dodo_spawn_egg",
            () -> new ForgeSpawnEggItem(
                    ModEntityTypes.DODO,
                    0x8A6B48,
                    0xD8C7A2,
                    new Item.Properties()
            )
    );

    public static final RegistryObject<Item> DUNKLEOSTEUS_SPAWN_EGG = ITEMS.register(
            "dunkleosteus_spawn_egg",
            () -> new ForgeSpawnEggItem(
                    ModEntityTypes.DUNKLEOSTEUS,
                    0x35464A,
                    0xB8A99A,
                    new Item.Properties()
            )
    );

    private ModItems() {
    }
}
