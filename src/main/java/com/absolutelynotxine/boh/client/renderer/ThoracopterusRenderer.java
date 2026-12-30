package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.entity.ThoracopterusEntity;
import net.minecraft.client.model.CodModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class ThoracopterusRenderer extends MobRenderer<ThoracopterusEntity, CodModel<ThoracopterusEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/fish/cod.png");

    public ThoracopterusRenderer(EntityRendererProvider.Context context) {
        super(context, new CodModel<>(context.bakeLayer(ModelLayers.COD)), 0.35F);
    }

    @Override
    public ResourceLocation getTextureLocation(ThoracopterusEntity entity) {
        return TEXTURE;
    }
}
