package com.notxine.boh.client;

import com.notxine.boh.BHCreatureEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class BHThoracopterusRenderer extends GeoEntityRenderer<BHCreatureEntity> {
    public BHThoracopterusRenderer(EntityRendererProvider.Context context) {
        super(context, new BHCreatureGeoModel());
        shadowRadius = 0.25F;
        addRenderLayer(new BHThoracopterusRenderLayer(this, BHThoracopterusRenderLayer.Channel.EYES));
        addRenderLayer(new BHThoracopterusRenderLayer(this, BHThoracopterusRenderLayer.Channel.FINS));
        addRenderLayer(new BHThoracopterusRenderLayer(this, BHThoracopterusRenderLayer.Channel.TAIL));
    }
}
