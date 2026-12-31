package com.absolutelynotxine.boh.client.layer;

import com.absolutelynotxine.boh.client.model.GranAlcaModel;
import com.absolutelynotxine.boh.entity.GranAlcaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class GranAlcaChestLayer extends RenderLayer<GranAlcaEntity, GranAlcaModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "boh", "textures/entity/gran_alca/saddle.png"
    );

    public GranAlcaChestLayer(RenderLayerParent<GranAlcaEntity, GranAlcaModel> parent) {
        super(parent);
    }

    @Override
    public void render(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            GranAlcaEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        if (!entity.isChested() || entity.isBaby()) {
            return;
        }
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        this.getParentModel().renderHarness(
                poseStack,
                consumer,
                packedLight,
                OverlayTexture.NO_OVERLAY
        );
    }
}
