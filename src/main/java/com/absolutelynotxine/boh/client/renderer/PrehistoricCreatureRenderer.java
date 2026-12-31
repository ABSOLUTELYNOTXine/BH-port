package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.client.model.PrehistoricCreatureModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Mob;
import com.absolutelynotxine.boh.entity.SlovenicusEntity;
import com.absolutelynotxine.boh.entity.ArchelonEntity;

public final class PrehistoricCreatureRenderer<T extends Mob>
        extends MobRenderer<T, PrehistoricCreatureModel<T>> {
    private final ResourceLocation texture;

    public PrehistoricCreatureRenderer(EntityRendererProvider.Context context, String species, float shadowRadius) {
        super(context, new PrehistoricCreatureModel<>(
                context.bakeLayer(PrehistoricCreatureModel.layerLocation(species)),
                species
        ), shadowRadius);
        this.texture = ResourceLocation.fromNamespaceAndPath("boh", "textures/entity/" + species + ".png");
    }

    @Override
    protected void scale(T entity, PoseStack poseStack, float partialTick) {
        if (entity instanceof SlovenicusEntity slovenicus && slovenicus.isBabyForm()) {
            poseStack.scale(0.5F, 0.5F, 0.5F);
        } else if (entity instanceof AgeableMob ageable && ageable.isBaby()) {
            poseStack.scale(0.55F, 0.55F, 0.55F);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        if (entity instanceof SlovenicusEntity slovenicus) {
            String[] variants = {"red", "orange", "pink", "purple", "lemon", "blue", "green"};
            return ResourceLocation.fromNamespaceAndPath(
                    "boh",
                    "textures/entity/slovenicus_" + variants[slovenicus.getVariant()] + ".png"
            );
        }
        if (entity instanceof ArchelonEntity archelon) {
            String stage = archelon.isBaby() ? "baby_archelon_" : "archelon_";
            String color = archelon.getColorVariant() == 1 ? "red" : "blue";
            return ResourceLocation.fromNamespaceAndPath(
                    "boh",
                    "textures/entity/archelon/" + stage + color + ".png"
            );
        }
        return this.texture;
    }
}
