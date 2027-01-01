package com.absolutelynotxine.boh.client;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import com.absolutelynotxine.boh.client.model.BedrockGeoModel;
import com.absolutelynotxine.boh.client.model.PrehistoricCreatureModel;
import com.absolutelynotxine.boh.client.model.PalaeoniscumModel;
import com.absolutelynotxine.boh.client.model.ArchelonModel;
import com.absolutelynotxine.boh.client.model.GranAlcaModel;
import com.absolutelynotxine.boh.client.renderer.BedrockGeoRenderer;
import com.absolutelynotxine.boh.client.renderer.PrehistoricCreatureRenderer;
import com.absolutelynotxine.boh.client.renderer.AraRenderer;
import com.absolutelynotxine.boh.client.renderer.PalaeoniscumRenderer;
import com.absolutelynotxine.boh.client.renderer.ArchelonRenderer;
import com.absolutelynotxine.boh.client.renderer.GranAlcaRenderer;
import com.absolutelynotxine.boh.client.particle.StenonichusZzzParticle;
import com.absolutelynotxine.boh.registry.ModParticles;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(
        modid = BeastsOfTheHorizon.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT
)
public final class ClientEvents {
    private static final String[] SPECIES = {
            "dodo", "dunkleosteus", "baluar", "crab", "gallimimus",
            "lambeosaurus", "maip", "majungasaurus", "microraptor", "pebasiconcha",
            "postosuchus", "hutaraptor", "thylacine", "anurognathus",
            "ara", "huehuecanauhtlus", "ichtyornis", "pleciosaurus",
            "sacabambaspis", "slovenicus", "thoracopterus"
    };

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void registerParticleFactories(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(
                ModParticles.STENONICHUS_ZZZ.get(),
                StenonichusZzzParticle.Provider::new
        );
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ArchelonModel.ADULT_LAYER, ArchelonModel::createAdultLayer);
        event.registerLayerDefinition(ArchelonModel.BABY_LAYER, ArchelonModel::createBabyLayer);
        event.registerLayerDefinition(GranAlcaModel.ADULT_LAYER, GranAlcaModel::createAdultLayer);
        event.registerLayerDefinition(GranAlcaModel.BABY_LAYER, GranAlcaModel::createBabyLayer);
        event.registerLayerDefinition(PalaeoniscumModel.LAYER_LOCATION, PalaeoniscumModel::createBodyLayer);

        for (String species : new String[]{"stenonichus", "diplocaulus", "sabertooth_salmon"}) {
            event.registerLayerDefinition(
                    BedrockGeoModel.layerLocation(species, false),
                    () -> BedrockGeoModel.createLayer(species, false)
            );
        }
        for (String species : new String[]{"stenonichus", "sabertooth_salmon"}) {
            event.registerLayerDefinition(
                    BedrockGeoModel.layerLocation(species, true),
                    () -> BedrockGeoModel.createLayer(species, true)
            );
        }

        for (String species : SPECIES) {
            event.registerLayerDefinition(
                    PrehistoricCreatureModel.layerLocation(species),
                    () -> PrehistoricCreatureModel.createLayer(species)
            );
        }
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntityTypes.FERTILE_DODO_EGG.get(), ItemEntityRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.GALLIMIMUS_EGG_ENTITY.get(), ItemEntityRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.PREHISTORIC_EGG_PROJECTILE.get(), ThrownItemRenderer::new);
        register(event, ModEntityTypes.DODO.get(), "dodo", 0.35F);
        register(event, ModEntityTypes.DUNKLEOSTEUS.get(), "dunkleosteus", 0.6F);
        register(event, ModEntityTypes.BALUAR.get(), "baluar", 0.4F);
        register(event, ModEntityTypes.CRAB.get(), "crab", 0.3F);
        register(event, ModEntityTypes.GALLIMIMUS.get(), "gallimimus", 0.5F);
        event.registerEntityRenderer(ModEntityTypes.GRAN_ALCA.get(), GranAlcaRenderer::new);
        register(event, ModEntityTypes.LAMBEOSAURUS.get(), "lambeosaurus", 0.8F);
        register(event, ModEntityTypes.MAIP.get(), "maip", 0.7F);
        register(event, ModEntityTypes.MAJUNGASAURUS.get(), "majungasaurus", 0.7F);
        register(event, ModEntityTypes.MICRORAPTOR.get(), "microraptor", 0.3F);
        register(event, ModEntityTypes.PEBASICONCHA.get(), "pebasiconcha", 0.25F);
        register(event, ModEntityTypes.POSTOSUCHUS.get(), "postosuchus", 0.65F);
        register(event, ModEntityTypes.HUTARAPTOR.get(), "hutaraptor", 0.5F);
        event.registerEntityRenderer(
                ModEntityTypes.STENONICHUS.get(),
                context -> new BedrockGeoRenderer<>(context, "stenonichus", 0.45F)
        );
        register(event, ModEntityTypes.THYLACINE.get(), "thylacine", 0.35F);
        register(event, ModEntityTypes.ANUROGNATHUS.get(), "anurognathus", 0.25F);
        event.registerEntityRenderer(ModEntityTypes.ARA.get(), AraRenderer::new);
        register(event, ModEntityTypes.HUEHUECANUH_TLUS.get(), "huehuecanauhtlus", 0.6F);
        register(event, ModEntityTypes.ICHTYORNIS.get(), "ichtyornis", 0.3F);
        event.registerEntityRenderer(ModEntityTypes.ARCHELON.get(), ArchelonRenderer::new);
        event.registerEntityRenderer(
                ModEntityTypes.DIPLOCAULUS.get(),
                context -> new BedrockGeoRenderer<>(context, "diplocaulus", 0.3F)
        );
        event.registerEntityRenderer(ModEntityTypes.PALA_EONISCUM.get(), PalaeoniscumRenderer::new);
        register(event, ModEntityTypes.PLECIOSAURUS.get(), "pleciosaurus", 0.75F);
        event.registerEntityRenderer(
                ModEntityTypes.SABERTOOTH_SALMON.get(),
                context -> new BedrockGeoRenderer<>(context, "sabertooth_salmon", 0.4F)
        );
        register(event, ModEntityTypes.SACABAMBASPIS.get(), "sacabambaspis", 0.2F);
        register(event, ModEntityTypes.SLOVENICUS.get(), "slovenicus", 0.25F);
        register(event, ModEntityTypes.THORACOPTERUS.get(), "thoracopterus", 0.25F);
    }

    private static <T extends Mob> void register(
            EntityRenderersEvent.RegisterRenderers event,
            EntityType<T> type,
            String species,
            float shadowRadius
    ) {
        event.registerEntityRenderer(type, context ->
                new PrehistoricCreatureRenderer<>(context, species, shadowRadius));
    }
}