package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.client.layer.GranAlcaChestLayer;
import com.absolutelynotxine.boh.client.model.GranAlcaModel;
import com.absolutelynotxine.boh.entity.GranAlcaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class GranAlcaRenderer extends MobRenderer<GranAlcaEntity, GranAlcaModel> {
    public GranAlcaRenderer(EntityRendererProvider.Context context) {
        super(context, new GranAlcaModel(
                context.bakeLayer(GranAlcaModel.ADULT_LAYER),
                context.bakeLayer(GranAlcaModel.BABY_LAYER)
        ), 0.4F);
        this.addLayer(new GranAlcaChestLayer(this));
    }

    @Override
    protected void scale(GranAlcaEntity entity, PoseStack poseStack, float partialTick) {
    }

    @Override
    public ResourceLocation getTextureLocation(GranAlcaEntity entity) {
        String variant = entity.getVariant() == 0 ? "v1" : "v2";
        String stage = entity.isBaby() ? "baby" : "";
        return ResourceLocation.fromNamespaceAndPath(
                "boh",
                "textures/entity/gran_alca/" + variant + stage + ".png"
        );
    }
}
