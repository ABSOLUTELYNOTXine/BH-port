package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.entity.AquaticCreatureEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.CodModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class AquaticCreatureRenderer extends MobRenderer<AquaticCreatureEntity, CodModel<AquaticCreatureEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/fish/cod.png");

    public AquaticCreatureRenderer(EntityRendererProvider.Context context) {
        super(context, new CodModel<>(context.bakeLayer(ModelLayers.COD)), 0.35F);
    }

    @Override
    protected void scale(AquaticCreatureEntity entity, PoseStack poseStack, float partialTick) {
        float scale = entity.getType().getDescriptionId().contains("pleciosaurus") ? 2.0F
                : entity.getType().getDescriptionId().contains("archelon") ? 1.6F : 1.0F;
        poseStack.scale(scale, scale, scale);
    }

    @Override
    public ResourceLocation getTextureLocation(AquaticCreatureEntity entity) {
        return TEXTURE;
    }
}
