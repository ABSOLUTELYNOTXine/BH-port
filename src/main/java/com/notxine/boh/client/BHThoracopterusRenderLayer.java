package com.notxine.boh.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.notxine.boh.BHCreatureEntity;
import com.notxine.boh.BHMod;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public final class BHThoracopterusRenderLayer extends GeoRenderLayer<BHCreatureEntity> {
    public enum Channel { EYES, FINS, TAIL }

    private static final String[] EYES = {"morado", "celeste", "durazno", "cafe", "rojo", "amarillo"};
    private static final String[] FINS = {"verde", "dorado", "coral", "morado", "arena", "vino", "rosa", "ciruela", "turquesa", "rojo"};
    private static final String[] TAIL = {"negro", "lavanda", "azul", "gris", "marino", "rojo", "durazno", "vino", "carbon", "naranja"};

    private final Channel channel;

    public BHThoracopterusRenderLayer(BHThoracopterusRenderer renderer, Channel channel) {
        super(renderer);
        this.channel = channel;
    }

    private ResourceLocation texture(BHCreatureEntity entity) {
        String folder;
        String name;
        switch (channel) {
            case EYES -> {
                folder = "eyes";
                name = EYES[entity.getThoracopterusEyes()];
            }
            case FINS -> {
                folder = "fins";
                name = FINS[entity.getThoracopterusFins()];
            }
            default -> {
                folder = "tail";
                name = TAIL[entity.getThoracopterusTail()];
            }
        }
        return new ResourceLocation(BHMod.MOD_ID,
                "textures/entity/thoracopterus/" + folder + "/" + name + ".png");
    }

    @Override
    public void render(PoseStack poseStack, BHCreatureEntity entity, BakedGeoModel bakedModel,
                       RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                       float partialTick, int packedLight, int packedOverlay) {
        RenderType layerType = RenderType.entityTranslucentCull(texture(entity));
        VertexConsumer layerBuffer = bufferSource.getBuffer(layerType);
        getRenderer().reRender(bakedModel, poseStack, bufferSource, entity, layerType, layerBuffer,
                partialTick, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
    }
}
