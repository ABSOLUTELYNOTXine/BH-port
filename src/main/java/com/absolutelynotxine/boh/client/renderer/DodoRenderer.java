package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.entity.DodoEntity;
import net.minecraft.client.model.ChickenModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class DodoRenderer extends MobRenderer<DodoEntity, ChickenModel<DodoEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/chicken.png");

    public DodoRenderer(EntityRendererProvider.Context context) {
        super(context, new ChickenModel<>(context.bakeLayer(ModelLayers.CHICKEN)), 0.35F);
    }

    @Override
    public ResourceLocation getTextureLocation(DodoEntity entity) {
        return TEXTURE;
    }
}
