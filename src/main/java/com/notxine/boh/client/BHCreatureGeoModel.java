package com.notxine.boh.client;

import com.notxine.boh.BHCreatureEntity;
import com.notxine.boh.BHMod;
import com.notxine.boh.generated.BHGeneratedCatalog;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class BHCreatureGeoModel extends GeoModel<BHCreatureEntity> {
    private ResourceLocation location(String path) {
        return new ResourceLocation(BHMod.MOD_ID, path);
    }

    @Override
    public ResourceLocation getModelResource(BHCreatureEntity entity) {
        BHGeneratedCatalog.ModelSpec spec = BHGeneratedCatalog.model(entity.getSpeciesId());
        return location(entity.isBaby() ? spec.babyModel() : spec.model());
    }

    @Override
    public ResourceLocation getTextureResource(BHCreatureEntity entity) {
        return location(BHGeneratedCatalog.model(entity.getSpeciesId()).texture());
    }

    @Override
    public ResourceLocation getAnimationResource(BHCreatureEntity entity) {
        return location(BHGeneratedCatalog.model(entity.getSpeciesId()).animation());
    }
}
