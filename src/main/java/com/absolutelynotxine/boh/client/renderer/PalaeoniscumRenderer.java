package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.client.model.PalaeoniscumModel;
import com.absolutelynotxine.boh.entity.PalaeoniscumEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class PalaeoniscumRenderer extends MobRenderer<PalaeoniscumEntity, PalaeoniscumModel> {
    public PalaeoniscumRenderer(EntityRendererProvider.Context context) {
        super(context, new PalaeoniscumModel(
                context.bakeLayer(PalaeoniscumModel.LAYER_LOCATION)
        ), 0.2F);
    }

    @Override
    protected void scale(PalaeoniscumEntity entity, PoseStack poseStack, float partialTick) {
        if (entity.isBaby()) {
            poseStack.scale(0.55F, 0.55F, 0.55F);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(PalaeoniscumEntity entity) {
        return ResourceLocation.fromNamespaceAndPath("boh", "textures/entity/palaeoniscum.png");
    }
}
