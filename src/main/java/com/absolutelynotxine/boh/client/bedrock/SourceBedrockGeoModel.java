package com.absolutelynotxine.boh.client.bedrock;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.model.GeoModel;

public final class SourceBedrockGeoModel extends GeoModel<SourceBedrockAnimatable> {
    private final String species;

    public SourceBedrockGeoModel(String species) {
        this.species = species;
    }

    @Override
    public ResourceLocation getModelResource(SourceBedrockAnimatable animatable) {
        Entity entity = animatable.getCurrentEntity();
        if (entity == null) {
            throw new IllegalStateException("A source Bedrock model was requested before its entity was assigned: " + this.species);
        }
        return BedrockAssetCatalog.model(this.species, entity);
    }

    @Override
    public ResourceLocation getTextureResource(SourceBedrockAnimatable animatable) {
        Entity entity = animatable.getCurrentEntity();
        if (entity == null) {
            throw new IllegalStateException("A source Bedrock texture was requested before its entity was assigned: " + this.species);
        }
        return BedrockAssetCatalog.texture(this.species, entity);
    }

    @Override
    public ResourceLocation getAnimationResource(SourceBedrockAnimatable animatable) {
        return BedrockAssetCatalog.animationResource();
    }
}
