package com.absolutelynotxine.boh.client.bedrock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.List;

public final class SourceBedrockTextureLayer extends GeoRenderLayer<SourceBedrockAnimatable> {
    public SourceBedrockTextureLayer(GeoRenderer<SourceBedrockAnimatable> renderer) {
        super(renderer);
    }

    @Override
    public void render(
            PoseStack poseStack,
            SourceBedrockAnimatable animatable,
            BakedGeoModel bakedModel,
            RenderType renderType,
            MultiBufferSource bufferSource,
            VertexConsumer buffer,
            float partialTick,
            int packedLight,
            int packedOverlay
    ) {
        Entity entity = animatable.getCurrentEntity();
        if (entity == null) return;

        List<BedrockAssetCatalog.TexturePass> passes =
                BedrockAssetCatalog.additionalTextures(animatable.getSpecies(), entity);
        for (BedrockAssetCatalog.TexturePass pass : passes) {
            List<SourceBedrockVisibility.BoneState> states = SourceBedrockVisibility.capture(bakedModel);
            try {
                SourceBedrockVisibility.apply(bakedModel, pass);
                RenderType layerRenderType = pass.emissive()
                        ? RenderType.eyes(pass.texture())
                        : RenderType.entityCutoutNoCull(pass.texture());
                VertexConsumer layerBuffer = bufferSource.getBuffer(layerRenderType);
                this.getRenderer().reRender(
                        bakedModel,
                        poseStack,
                        bufferSource,
                        animatable,
                        layerRenderType,
                        layerBuffer,
                        partialTick,
                        pass.emissive() ? 0x00F000F0 : packedLight,
                        packedOverlay,
                        1.0F, 1.0F, 1.0F, 1.0F
                );
            } finally {
                SourceBedrockVisibility.restore(states);
            }
        }
    }
}
