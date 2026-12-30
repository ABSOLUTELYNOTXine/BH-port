package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.entity.ArchelonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.TurtleModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class ArchelonRenderer extends MobRenderer<ArchelonEntity, TurtleModel<ArchelonEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/turtle/big_sea_turtle.png");

    public ArchelonRenderer(EntityRendererProvider.Context context) {
        super(context, new TurtleModel<>(context.bakeLayer(ModelLayers.TURTLE)), 0.65F);
    }

    @Override
    protected void scale(ArchelonEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.5F, 1.5F, 1.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(ArchelonEntity entity) {
        return TEXTURE;
    }
}
