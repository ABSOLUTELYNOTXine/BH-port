package com.absolutelynotxine.boh.client.renderer;

import com.absolutelynotxine.boh.client.model.PrehistoricCreatureModel;
import com.absolutelynotxine.boh.entity.AraEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class AraHelmetLayer extends RenderLayer<AraEntity, PrehistoricCreatureModel<AraEntity>> {
    private final ItemRenderer itemRenderer;

    public AraHelmetLayer(
            RenderLayerParent<AraEntity, PrehistoricCreatureModel<AraEntity>> parent,
            ItemRenderer itemRenderer
    ) {
        super(parent);
        this.itemRenderer = itemRenderer;
    }

    @Override
    public void render(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            AraEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        ItemStack helmet = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (helmet.isEmpty()) {
            return;
        }

        poseStack.pushPose();
        this.getParentModel().getHeadPart().translateAndRotate(poseStack);
        poseStack.translate(0.0D, -0.22D, 0.0D);
        poseStack.scale(0.7F, 0.7F, 0.7F);
        this.itemRenderer.renderStatic(
                helmet,
                ItemDisplayContext.HEAD,
                packedLight,
                OverlayTexture.NO_OVERLAY,
                poseStack,
                bufferSource,
                entity.level(),
                entity.getId()
        );
        poseStack.popPose();
    }
}
