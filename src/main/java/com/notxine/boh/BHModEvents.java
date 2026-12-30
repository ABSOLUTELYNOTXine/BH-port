package com.notxine.boh;

import com.notxine.boh.generated.BHGeneratedCatalog;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = BHMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BHModEvents {
    private BHModEvents() {
    }

    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        for (BHGeneratedCatalog.EntitySpec spec : BHGeneratedCatalog.ENTITIES) {
            RegistryObject<EntityType<BHCreatureEntity>> entity = BHRegistries.ENTITIES.get(spec.id());
            if (entity != null) {
                event.put(entity.get(), BHCreatureEntity.createAttributes(spec).build());
            }
        }
    }
}
