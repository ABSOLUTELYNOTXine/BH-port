package com.absolutelynotxine.boh.client.bedrock;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import software.bernie.geckolib.core.molang.MolangParser;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;

public final class SourceBedrockRenderer<E extends Entity>
        extends GeoReplacedEntityRenderer<E, SourceBedrockAnimatable> {
    private final SourceBedrockAnimatable sourceAnimatable;

    public SourceBedrockRenderer(
            EntityRendererProvider.Context context,
            EntityType<?> replacingType,
            String species,
            float shadowRadius
    ) {
        this(context, new SourceBedrockAnimatable(replacingType, species), species, shadowRadius);
    }

    private SourceBedrockRenderer(
            EntityRendererProvider.Context context,
            SourceBedrockAnimatable animatable,
            String species,
            float shadowRadius
    ) {
        super(context, new SourceBedrockGeoModel(species), animatable);
        this.sourceAnimatable = animatable;
        this.shadowRadius = shadowRadius;
        this.addRenderLayer(new SourceBedrockTextureLayer(this));
    }

    @Override
    public void render(
            E entity,
            float entityYaw,
            float partialTick,
            com.mojang.blaze3d.vertex.PoseStack poseStack,
            net.minecraft.client.renderer.MultiBufferSource bufferSource,
            int packedLight
    ) {
        this.sourceAnimatable.setCurrentEntity(entity);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        this.sourceAnimatable.setMolangVariable(
                entity.getUUID(),
                "rot_v",
                MolangParser.INSTANCE.getVariable("variable.rot_v").get()
        );
    }

    @Override
    public void doPostRenderCleanup() {
        super.doPostRenderCleanup();
        this.sourceAnimatable.setCurrentEntity(null);
    }
}
