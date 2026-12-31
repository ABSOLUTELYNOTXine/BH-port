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
        if ("thoracopterus".equals(entity.getSpeciesId())) {
            String[] bases = {"azul", "vino", "terracota", "cafe", "gris", "rojo", "coral", "rosa", "negro", "naranja", "oliva"};
            return location("textures/entity/thoracopterus/base/" + bases[entity.getThoracopterusBase()] + ".png");
        }
        BHGeneratedCatalog.ModelSpec spec = BHGeneratedCatalog.model(entity.getSpeciesId());
        String[] variants = entity.isBaby() && spec.babyTextures().length > 0
                ? spec.babyTextures()
                : spec.textures();
        if (variants == null || variants.length == 0) {
            return location(spec.texture());
        }
        return location(variants[Math.floorMod(entity.getVariant(), variants.length)]);
    }

    @Override
    public ResourceLocation getAnimationResource(BHCreatureEntity entity) {
        return location(BHGeneratedCatalog.model(entity.getSpeciesId()).animation());
    }
}
