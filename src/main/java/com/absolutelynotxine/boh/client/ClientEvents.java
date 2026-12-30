package com.absolutelynotxine.boh.client;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import com.absolutelynotxine.boh.client.renderer.DodoRenderer;
import com.absolutelynotxine.boh.client.renderer.DunkleosteusRenderer;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(
        modid = BeastsOfTheHorizon.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT
)
public final class ClientEvents {
    private ClientEvents() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntityTypes.DODO.get(), DodoRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.DUNKLEOSTEUS.get(), DunkleosteusRenderer::new);
    }
}
