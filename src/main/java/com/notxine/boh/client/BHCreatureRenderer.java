package com.notxine.boh.client;

import com.notxine.boh.BHCreatureEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class BHCreatureRenderer extends GeoEntityRenderer<BHCreatureEntity> {
    public BHCreatureRenderer(EntityRendererProvider.Context context) {
        super(context, new BHCreatureGeoModel());
        shadowRadius = 0.8F;
    }
}
