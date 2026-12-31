package com.notxine.boh.client;

import com.notxine.boh.BHMod;
import com.notxine.boh.BHRegistries;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BHMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BHClientEvents {
    private BHClientEvents() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        BHRegistries.ENTITIES.forEach((id, entity) -> {
            if ("thoracopterus".equals(id)) {
                event.registerEntityRenderer(entity.get(), BHThoracopterusRenderer::new);
            } else {
                event.registerEntityRenderer(entity.get(), BHCreatureRenderer::new);
            }
        });
        BHRegistries.INCUBATING_EGGS.values().forEach(entity ->
                event.registerEntityRenderer(entity.get(), BHCreatureRenderer::new));
        BHRegistries.PROJECTILES.values().forEach(entity ->
                event.registerEntityRenderer(entity.get(), ThrownItemRenderer::new));
    }
}
