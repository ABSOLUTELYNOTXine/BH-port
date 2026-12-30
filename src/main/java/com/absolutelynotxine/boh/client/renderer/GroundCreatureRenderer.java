package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.entity.GroundCreatureEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PigModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.SaddleLayer;
import net.minecraft.resources.ResourceLocation;

public final class GroundCreatureRenderer extends MobRenderer<GroundCreatureEntity, PigModel<GroundCreatureEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/pig/pig.png");

    public GroundCreatureRenderer(EntityRendererProvider.Context context) {
        super(context, new PigModel<>(context.bakeLayer(ModelLayers.PIG)), 0.45F);
        this.addLayer(new SaddleLayer<>(
                this,
                new PigModel<>(context.bakeLayer(ModelLayers.PIG_SADDLE)),
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/pig/pig_saddle.png")
        ));
    }

    @Override
    protected void scale(GroundCreatureEntity entity, PoseStack poseStack, float partialTick) {
        float scale = entity.getType().getDescriptionId().contains("lambeosaurus") ? 1.8F
                : entity.getType().getDescriptionId().contains("maip")
                || entity.getType().getDescriptionId().contains("majungasaurus")
                || entity.getType().getDescriptionId().contains("postosuchus") ? 1.35F
                : entity.getType().getDescriptionId().contains("microraptor")
                || entity.getType().getDescriptionId().contains("pebasiconcha") ? 0.65F : 1.0F;
        poseStack.scale(scale, scale, scale);
    }

    @Override
    public ResourceLocation getTextureLocation(GroundCreatureEntity entity) {
        return TEXTURE;
    }
}
