package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.client.model.BedrockGeoModel;
import com.absolutelynotxine.boh.entity.DiplocaulusEntity;
import com.absolutelynotxine.boh.entity.PortedFishEntity;
import com.absolutelynotxine.boh.entity.SabertoothSalmonEntity;
import com.absolutelynotxine.boh.entity.StenonichusEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Mob;

public final class BedrockGeoRenderer<T extends Mob>
        extends MobRenderer<T, BedrockGeoModel<T>> {
    private final String species;

    public BedrockGeoRenderer(EntityRendererProvider.Context context, String species, float shadowRadius) {
        super(context, new BedrockGeoModel<>(
                species,
                context.bakeLayer(BedrockGeoModel.layerLocation(species, false)),
                BedrockGeoModel.hasBabyGeometry(species)
                        ? context.bakeLayer(BedrockGeoModel.layerLocation(species, true))
                        : null
        ), shadowRadius);
        this.species = species;
    }

    @Override
    protected void scale(T entity, PoseStack poseStack, float partialTick) {
        if (this.species.equals("diplocaulus")
                && entity instanceof PortedFishEntity fish && fish.isBaby()) {
            poseStack.scale(0.58F, 0.58F, 0.58F);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        if (entity instanceof StenonichusEntity steno) {
            String[] adult = {"white", "gray", "dark"};
            String[] baby = {"baby_white", "baby_gray", "baby_dark"};
            boolean isBaby = steno.isBaby();
            String texture = (isBaby ? baby : adult)[Math.max(0, Math.min(2, steno.getVariant()))];
            return texture("steno/" + texture + ".png");
        }
        if (entity instanceof DiplocaulusEntity diplo) {
            String[] variants = {
                    "olive", "blue", "violet", "pale", "golden",
                    "rose", "ember", "amethyst", "ochre"
            };
            String variant = variants[Math.max(0, Math.min(8, diplo.getVariant()))];
            return texture("diplo/" + variant + ".png");
        }
        if (entity instanceof SabertoothSalmonEntity salmon) {
            String[] variants = {"orange", "olive", "bastion", "sunflower", "sulfur", "golden"};
            String variant = salmon.isBaby()
                    ? "baby"
                    : variants[Math.max(0, Math.min(5, salmon.getVariant()))];
            return texture("saber/" + variant + ".png");
        }
        return texture(this.species + ".png");
    }

    private static ResourceLocation texture(String path) {
        return ResourceLocation.fromNamespaceAndPath("boh", "textures/entity/" + path);
    }
}