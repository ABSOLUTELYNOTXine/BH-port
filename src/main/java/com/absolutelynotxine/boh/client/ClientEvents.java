package com.absolutelynotxine.boh.client;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import com.absolutelynotxine.boh.client.renderer.AquaticCreatureRenderer;
import com.absolutelynotxine.boh.client.renderer.ArchelonRenderer;
import com.absolutelynotxine.boh.client.renderer.DodoRenderer;
import com.absolutelynotxine.boh.client.renderer.DunkleosteusRenderer;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import com.absolutelynotxine.boh.client.renderer.FlyingCreatureRenderer;
import com.absolutelynotxine.boh.client.renderer.GroundCreatureRenderer;
import com.absolutelynotxine.boh.client.renderer.ThoracopterusRenderer;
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
        event.registerEntityRenderer(ModEntityTypes.FERTILE_DODO_EGG.get(), ItemEntityRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.GALLIMIMUS_EGG_ENTITY.get(), ItemEntityRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.BALUAR.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.CRAB.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.GALLIMIMUS.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.GRAN_ALCA.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.LAMBEOSAURUS.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.MAIP.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.MAJUNGASAURUS.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.MICRORAPTOR.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.PEBASICONCHA.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.POSTOSUCHUS.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.HUTARAPTOR.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.STENONICHUS.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.THYLACINE.get(), GroundCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.ANUROGNATHUS.get(), FlyingCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.ARA.get(), FlyingCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.HUEHUECANUH_TLUS.get(), FlyingCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.ICHTYORNIS.get(), FlyingCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.ARCHELON.get(), ArchelonRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.DIPLOCAULUS.get(), AquaticCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.PALA_EONISCUM.get(), AquaticCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.PLECIOSAURUS.get(), AquaticCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.SABERTOOTH_SALMON.get(), AquaticCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.SACABAMBASPIS.get(), AquaticCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.SLOVENICUS.get(), AquaticCreatureRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.THORACOPTERUS.get(), ThoracopterusRenderer::new);
    }
}
