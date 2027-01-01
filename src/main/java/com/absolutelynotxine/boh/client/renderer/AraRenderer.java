package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.client.model.PrehistoricCreatureModel;
import com.absolutelynotxine.boh.entity.AraEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class AraRenderer extends MobRenderer<AraEntity, PrehistoricCreatureModel<AraEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("boh", "textures/entity/ara.png");

    public AraRenderer(EntityRendererProvider.Context context) {
        super(
                context,
                new PrehistoricCreatureModel<>(
                        context.bakeLayer(PrehistoricCreatureModel.layerLocation("ara")),
                        "ara"
                ),
                0.3F
        );
        this.addLayer(new AraHelmetLayer(this, context.getItemRenderer()));
    }

    @Override
    protected void scale(AraEntity entity, PoseStack poseStack, float partialTick) {
        if (entity.isBaby()) {
            poseStack.scale(0.6F, 0.6F, 0.6F);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(AraEntity entity) {
        return TEXTURE;
    }
}
