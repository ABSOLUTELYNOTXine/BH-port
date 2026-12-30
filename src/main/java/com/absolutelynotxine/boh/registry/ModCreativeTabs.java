package com.absolutelynotxine.boh.registry;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BeastsOfTheHorizon.MOD_ID);

    public static final RegistryObject<CreativeModeTab> MAIN = CREATIVE_MODE_TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.boh"))
                    .icon(() -> new ItemStack(ModItems.DODO_SPAWN_EGG.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.DODO_SPAWN_EGG.get());
                        output.accept(ModItems.DUNKLEOSTEUS_SPAWN_EGG.get());
                    })
                    .build()
    );

    private ModCreativeTabs() {
    }
}
