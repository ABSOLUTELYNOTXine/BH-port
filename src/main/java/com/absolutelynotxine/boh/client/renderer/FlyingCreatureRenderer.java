package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.entity.FlyingCreatureEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ChickenModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class FlyingCreatureRenderer extends MobRenderer<FlyingCreatureEntity, ChickenModel<FlyingCreatureEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/chicken.png");

    public FlyingCreatureRenderer(EntityRendererProvider.Context context) {
        super(context, new ChickenModel<>(context.bakeLayer(ModelLayers.CHICKEN)), 0.3F);
    }

    @Override
    protected void scale(FlyingCreatureEntity entity, PoseStack poseStack, float partialTick) {
        float scale = entity.getType().getDescriptionId().contains("huehuecanauhtlus") ? 1.5F : 1.0F;
        poseStack.scale(scale, scale, scale);
    }

    @Override
    public ResourceLocation getTextureLocation(FlyingCreatureEntity entity) {
        return TEXTURE;
    }
}
