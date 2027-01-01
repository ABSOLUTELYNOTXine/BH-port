package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.client.model.ArchelonModel;
import com.absolutelynotxine.boh.entity.ArchelonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class ArchelonRenderer extends MobRenderer<ArchelonEntity, ArchelonModel> {
    public ArchelonRenderer(EntityRendererProvider.Context context) {
        super(context, new ArchelonModel(
                context.bakeLayer(ArchelonModel.ADULT_LAYER),
                context.bakeLayer(ArchelonModel.BABY_LAYER)
        ), 0.8F);
    }

    @Override
    protected void scale(ArchelonEntity entity, PoseStack poseStack, float partialTick) {
        if (entity.isBaby()) {
            poseStack.scale(0.55F, 0.55F, 0.55F);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ArchelonEntity entity) {
        return ResourceLocation.fromNamespaceAndPath(
                "minecraft",
                "textures/entity/turtle/big_sea_turtle.png"
        );
    }
}
