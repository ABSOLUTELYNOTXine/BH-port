package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.entity.DunkleosteusEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.CodModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class DunkleosteusRenderer extends MobRenderer<DunkleosteusEntity, CodModel<DunkleosteusEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/fish/cod.png");

    public DunkleosteusRenderer(EntityRendererProvider.Context context) {
        super(context, new CodModel<>(context.bakeLayer(ModelLayers.COD)), 0.55F);
    }

    @Override
    protected void scale(DunkleosteusEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(2.25F, 2.25F, 2.25F);
    }

    @Override
    public ResourceLocation getTextureLocation(DunkleosteusEntity entity) {
        return TEXTURE;
    }
}
