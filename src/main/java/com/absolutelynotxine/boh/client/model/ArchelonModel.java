package com.absolutelynotxine.boh.client.model;

import com.absolutelynotxine.boh.entity.ArchelonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

public final class ArchelonModel extends HierarchicalModel<ArchelonEntity> {
    public static final ModelLayerLocation ADULT_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("boh", "archelon"), "adult"
    );
    public static final ModelLayerLocation BABY_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("boh", "archelon"), "baby"
    );

    private record Key(float time, float[] pre, float[] post, boolean catmullRom) {
    }
    private record Track(String bone, String channel, Key[] keys) {
    }
    private record Animation(float length, boolean loop, Track[] tracks) {
    }

    private static final Map<String, Animation> ANIMATIONS = buildAnimations();
    private final ModelPart adultRoot;
    private final ModelPart babyRoot;
    private final Map<String, ModelPart> adultParts = new HashMap<>();
    private final Map<String, ModelPart> babyParts = new HashMap<>();
    private boolean renderBaby;
    private float lastAnimationAge = Float.NaN;
    private float previousYaw;
    private float smoothYaw1;
    private float smoothYaw2;
    private float groundBlend;
    private float finLeft;
    private float finRight;
    private float verticalPitch;
    private boolean physicsInitialized;

    public ArchelonModel(ModelPart adultRoot, ModelPart babyRoot) {
        this.adultRoot = adultRoot;
        this.babyRoot = babyRoot;
        this.adultRoot.y = 24.0F;
        this.babyRoot.y = 24.0F;
        this.adultParts.put("Body", this.adultRoot.getChild("Body"));
        this.adultParts.put("Belly", this.adultParts.get("Body").getChild("Belly"));
        this.adultParts.put("Neck", this.adultParts.get("Body").getChild("Neck"));
        this.adultParts.put("Head", this.adultParts.get("Neck").getChild("Head"));
        this.adultParts.put("Eyes", this.adultParts.get("Head").getChild("Eyes"));
        this.adultParts.put("Jaw", this.adultParts.get("Head").getChild("Jaw"));
        this.adultParts.put("Fin1", this.adultParts.get("Body").getChild("Fin1"));
        this.adultParts.put("Fin3", this.adultParts.get("Body").getChild("Fin3"));
        this.adultParts.put("Tail1", this.adultParts.get("Body").getChild("Tail1"));
        this.adultParts.put("Tail2", this.adultParts.get("Tail1").getChild("Tail2"));
        this.adultParts.put("Fin4", this.adultParts.get("Body").getChild("Fin4"));
        this.adultParts.put("Fin2", this.adultParts.get("Body").getChild("Fin2"));
        this.babyParts.put("Body", this.babyRoot.getChild("Body"));
        this.babyParts.put("Tail1", this.babyParts.get("Body").getChild("Tail1"));
        this.babyParts.put("Neck", this.babyParts.get("Body").getChild("Neck"));
        this.babyParts.put("Fin1", this.babyParts.get("Body").getChild("Fin1"));
        this.babyParts.put("Fin3", this.babyParts.get("Body").getChild("Fin3"));
        this.babyParts.put("Fin2", this.babyParts.get("Body").getChild("Fin2"));
        this.babyParts.put("Fin4", this.babyParts.get("Body").getChild("Fin4"));
    }

    public static LayerDefinition createAdultLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition meshRoot = mesh.getRoot();
        PartDefinition Body = meshRoot.addOrReplaceChild("Body", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -11.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Belly = Body.addOrReplaceChild("Belly", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 1.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        Belly.addOrReplaceChild("cube_0", CubeListBuilder.create().texOffs(0, 0).addBox(-21.0F, -15.0F, -26.0F, 42.0F, 25.0F, 52.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Belly.addOrReplaceChild("cube_1", CubeListBuilder.create().texOffs(0, 77).addBox(0.0F, -6.0F, -26.0F, 0.0F, 6.0F, 52.0F), PartPose.offsetAndRotation(-11.0F, -15.0F, 0.0F, 0.0F, 0.0F, 0.21817F));
        Belly.addOrReplaceChild("cube_2", CubeListBuilder.create().texOffs(0, 77).mirror().addBox(0.0F, -6.0F, -26.0F, 0.0F, 6.0F, 52.0F), PartPose.offsetAndRotation(-21.0F, -15.0F, 0.0F, 0.0F, 0.0F, 0.6545F));
        Belly.addOrReplaceChild("cube_3", CubeListBuilder.create().texOffs(0, 77).mirror().addBox(0.0F, -6.0F, -26.0F, 0.0F, 6.0F, 52.0F), PartPose.offsetAndRotation(11.0F, -15.0F, 0.0F, 0.0F, 0.0F, -0.21817F));
        Belly.addOrReplaceChild("cube_4", CubeListBuilder.create().texOffs(0, 77).addBox(0.0F, -6.0F, -26.0F, 0.0F, 6.0F, 52.0F), PartPose.offsetAndRotation(21.0F, -15.0F, 0.0F, 0.0F, 0.0F, -0.6545F));
        Belly.addOrReplaceChild("cube_5", CubeListBuilder.create().texOffs(0, 77).addBox(0.0F, -21.0F, -26.0F, 0.0F, 6.0F, 52.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Neck = Body.addOrReplaceChild("Neck", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.5F, -26.0F, 0.0F, 0.0F, 0.0F));
        Neck.addOrReplaceChild("cube_6", CubeListBuilder.create().texOffs(0, 135).addBox(-8.0F, -8.0F, -10.0F, 16.0F, 16.0F, 12.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Head = Neck.addOrReplaceChild("Head", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -1.0F, -5.0F, 0.0F, 0.0F, 0.0F));
        Head.addOrReplaceChild("cube_7", CubeListBuilder.create().texOffs(144, 110).addBox(-6.0F, -6.0F, -18.0F, 12.0F, 7.0F, 7.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Head.addOrReplaceChild("cube_8", CubeListBuilder.create().texOffs(62, 178).addBox(-6.0F, 1.0F, -18.0F, 12.0F, 2.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Head.addOrReplaceChild("cube_9", CubeListBuilder.create().texOffs(144, 77).addBox(-10.0F, -6.0F, -11.0F, 20.0F, 6.0F, 11.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Eyes = Head.addOrReplaceChild("Eyes", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -3.0F, -3.0F, 0.0F, 0.0F, 0.0F));
        Eyes.addOrReplaceChild("cube_10", CubeListBuilder.create().texOffs(144, 124).addBox(-10.0F, -1.0F, -2.0F, 19.0F, 1.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Eyes.addOrReplaceChild("cube_11", CubeListBuilder.create().texOffs(144, 124).mirror().addBox(-9.0F, -1.0F, -2.0F, 19.0F, 1.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Jaw = Head.addOrReplaceChild("Jaw", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Jaw.addOrReplaceChild("cube_12", CubeListBuilder.create().texOffs(142, 132).addBox(-10.0F, 0.0F, -11.0F, 20.0F, 7.0F, 11.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Jaw.addOrReplaceChild("cube_13", CubeListBuilder.create().texOffs(144, 94).addBox(-9.0F, -6.0F, -9.0F, 18.0F, 7.0F, 9.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Jaw.addOrReplaceChild("cube_14", CubeListBuilder.create().texOffs(174, 173).addBox(-5.0F, 1.0F, -17.0F, 10.0F, 4.0F, 9.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Fin1 = Body.addOrReplaceChild("Fin1", CubeListBuilder.create(), PartPose.offsetAndRotation(-20.0F, 8.5F, -22.0F, 0.47997F, 0.0F, -1.5708F));
        Fin1.addOrReplaceChild("cube_15", CubeListBuilder.create().texOffs(104, 132).addBox(-1.0F, -1.0F, -7.0F, 3.0F, 31.0F, 16.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Fin1.addOrReplaceChild("cube_16", CubeListBuilder.create().texOffs(104, 77).addBox(1.0F, -1.0F, -7.0F, 0.0F, 35.0F, 20.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Fin3 = Body.addOrReplaceChild("Fin3", CubeListBuilder.create(), PartPose.offsetAndRotation(-19.0F, 8.5F, 24.0F, -0.56723F, 0.0F, -1.5708F));
        Fin3.addOrReplaceChild("cube_17", CubeListBuilder.create().texOffs(0, 163).addBox(0.0F, -1.0F, -5.0F, 2.0F, 22.0F, 13.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Fin3.addOrReplaceChild("cube_18", CubeListBuilder.create().texOffs(56, 135).addBox(1.0F, -1.0F, -5.0F, 0.0F, 26.0F, 17.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Tail1 = Body.addOrReplaceChild("Tail1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 6.0F, 26.0F, 0.04363F, 0.0F, 0.0F));
        Tail1.addOrReplaceChild("cube_19", CubeListBuilder.create().texOffs(142, 150).addBox(-5.0F, -5.0F, -3.0F, 10.0F, 10.0F, 13.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Tail2 = Tail1.addOrReplaceChild("Tail2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 2.0F, 10.0F, -0.04363F, 0.0F, 0.0F));
        Tail2.addOrReplaceChild("cube_20", CubeListBuilder.create().texOffs(142, 173).addBox(0.0F, -6.0F, 0.0F, 0.0F, 9.0F, 16.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Tail2.addOrReplaceChild("cube_21", CubeListBuilder.create().texOffs(30, 178).addBox(-3.0F, -3.0F, -1.0F, 6.0F, 6.0F, 10.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Fin4 = Body.addOrReplaceChild("Fin4", CubeListBuilder.create(), PartPose.offsetAndRotation(19.0F, 8.5F, 24.0F, -0.56723F, 0.0F, 1.5708F));
        Fin4.addOrReplaceChild("cube_22", CubeListBuilder.create().texOffs(56, 135).mirror().addBox(-1.0F, -1.0F, -5.0F, 0.0F, 26.0F, 17.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Fin4.addOrReplaceChild("cube_23", CubeListBuilder.create().texOffs(0, 163).mirror().addBox(-2.0F, -1.0F, -5.0F, 2.0F, 22.0F, 13.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Fin2 = Body.addOrReplaceChild("Fin2", CubeListBuilder.create(), PartPose.offsetAndRotation(20.0F, 8.5F, -22.0F, 0.47997F, 0.0F, 1.5708F));
        Fin2.addOrReplaceChild("cube_24", CubeListBuilder.create().texOffs(104, 132).mirror().addBox(-2.0F, -1.0F, -7.0F, 3.0F, 31.0F, 16.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Fin2.addOrReplaceChild("cube_25", CubeListBuilder.create().texOffs(104, 77).mirror().addBox(-1.0F, -1.0F, -7.0F, 0.0F, 35.0F, 20.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 256, 256);
    }

    public static LayerDefinition createBabyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition meshRoot = mesh.getRoot();
        PartDefinition Body = meshRoot.addOrReplaceChild("Body", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -2.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        Body.addOrReplaceChild("cube_0", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -4.0F, -5.0F, 6.0F, 6.0F, 8.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Body.addOrReplaceChild("cube_1", CubeListBuilder.create().texOffs(0, 14).addBox(-3.0F, -4.0F, -5.0F, 6.0F, 4.0F, 8.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Tail1 = Body.addOrReplaceChild("Tail1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 3.0F, 0.0F, 0.0F, 0.0F));
        Tail1.addOrReplaceChild("cube_2", CubeListBuilder.create().texOffs(28, 17).addBox(0.0F, -1.0F, -1.0F, 0.0F, 2.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Neck = Body.addOrReplaceChild("Neck", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -0.5F, -5.0F, 0.0F, 0.0F, 0.0F));
        Neck.addOrReplaceChild("cube_3", CubeListBuilder.create().texOffs(0, 26).addBox(-2.0F, -1.5F, -3.0F, 4.0F, 3.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Neck.addOrReplaceChild("cube_4", CubeListBuilder.create().texOffs(28, 13).addBox(-1.0F, -1.5F, -4.0F, 2.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Fin1 = Body.addOrReplaceChild("Fin1", CubeListBuilder.create(), PartPose.offsetAndRotation(-2.5F, 2.0F, -3.5F, 0.47997F, 0.0F, -1.5708F));
        Fin1.addOrReplaceChild("cube_5", CubeListBuilder.create().texOffs(16, 26).addBox(0.0F, 0.0F, -1.5F, 0.0F, 7.0F, 5.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Fin1.addOrReplaceChild("cube_6", CubeListBuilder.create().texOffs(28, 0).addBox(-0.5F, 0.0F, -1.5F, 1.0F, 5.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Fin3 = Body.addOrReplaceChild("Fin3", CubeListBuilder.create(), PartPose.offsetAndRotation(-2.5F, 2.0F, 1.5F, -0.56723F, 0.0F, -1.5708F));
        Fin3.addOrReplaceChild("cube_7", CubeListBuilder.create().texOffs(28, 8).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Fin3.addOrReplaceChild("cube_8", CubeListBuilder.create().texOffs(26, 26).addBox(0.0F, 0.0F, -0.5F, 0.0F, 5.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Fin2 = Body.addOrReplaceChild("Fin2", CubeListBuilder.create(), PartPose.offsetAndRotation(2.5F, 2.0F, -3.5F, 0.47997F, 0.0F, 1.5708F));
        Fin2.addOrReplaceChild("cube_9", CubeListBuilder.create().texOffs(28, 0).addBox(-0.5F, 0.0F, -1.5F, 1.0F, 5.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Fin2.addOrReplaceChild("cube_10", CubeListBuilder.create().texOffs(16, 26).addBox(0.0F, 0.0F, -1.5F, 0.0F, 7.0F, 5.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition Fin4 = Body.addOrReplaceChild("Fin4", CubeListBuilder.create(), PartPose.offsetAndRotation(2.5F, 2.0F, 1.5F, -0.56723F, 0.0F, 1.5708F));
        Fin4.addOrReplaceChild("cube_11", CubeListBuilder.create().texOffs(28, 8).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        Fin4.addOrReplaceChild("cube_12", CubeListBuilder.create().texOffs(26, 26).addBox(0.0F, 0.0F, -0.5F, 0.0F, 5.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static Map<String, Animation> buildAnimations() {
        Map<String, Animation> map = new HashMap<>();
        map.put("adult_idle", new Animation(2.8802F, true, new Track[]{
            track("Neck", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.4F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(2.9F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Neck", "position", key(0.0F, new float[]{0.0F, -2.0F, 0.0F}, new float[]{0.0F, -2.0F, 0.0F}, true), key(1.4F, new float[]{0.0F, -3.0F, 0.0F}, new float[]{0.0F, -3.0F, 0.0F}, true), key(2.9F, new float[]{0.0F, -2.0F, 0.0F}, new float[]{0.0F, -2.0F, 0.0F}, true)),
            track("Head", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.7F, new float[]{-5.0F, 0.0F, 0.0F}, new float[]{-5.0F, 0.0F, 0.0F}, true), key(1.4F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(2.2F, new float[]{3.12F, 0.0F, 0.0F}, new float[]{3.12F, 0.0F, 0.0F}, true), key(2.9F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Jaw", "rotation", key(0.0F, new float[]{7.5F, 0.0F, 0.0F}, new float[]{7.5F, 0.0F, 0.0F}, true), key(1.4F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(2.9F, new float[]{7.5F, 0.0F, 0.0F}, new float[]{7.5F, 0.0F, 0.0F}, true)),
            track("Eyes", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true), key(0.2F, new float[]{1.0F, 0.0F, 1.0F}, new float[]{1.0F, 0.0F, 1.0F}, true), key(0.5F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true)),
            track("Fin1", "position", key(0.0F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false)),
            track("Fin3", "position", key(0.0F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false)),
            track("Tail1", "rotation", key(0.0F, new float[]{0.0F, 10.0F, 0.0F}, new float[]{0.0F, 10.0F, 0.0F}, true), key(1.4F, new float[]{0.0F, -10.0F, 0.0F}, new float[]{0.0F, -10.0F, 0.0F}, true), key(2.9F, new float[]{0.0F, 10.0F, 0.0F}, new float[]{0.0F, 10.0F, 0.0F}, true)),
            track("Tail2", "rotation", key(0.0F, new float[]{0.0F, -7.5F, 0.0F}, new float[]{0.0F, -7.5F, 0.0F}, true), key(0.7F, new float[]{-3.5856F, 16.4001F, -12.3541F}, new float[]{-3.5856F, 16.4001F, -12.3541F}, true), key(1.4F, new float[]{0.0F, 10.0F, 0.0F}, new float[]{0.0F, 10.0F, 0.0F}, true), key(2.2F, new float[]{-2.6098F, -14.1953F, 13.6116F}, new float[]{-2.6098F, -14.1953F, 13.6116F}, true), key(3.1F, new float[]{0.0F, -7.5F, 0.0F}, new float[]{0.0F, -7.5F, 0.0F}, true)),
            track("Fin4", "position", key(0.0F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false)),
            track("Fin2", "position", key(0.0F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false)),
            track("Belly", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true), key(3.1F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true))
        }));
        map.put("adult_walk", new Animation(3.1008F, true, new Track[]{
            track("Body", "position", key(0.0F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false), key(0.1F, new float[]{0.0F, -2.0F, 0.0F}, new float[]{0.0F, -2.0F, 0.0F}, false), key(0.3F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false)),
            track("Neck", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.6F, new float[]{7.5F, 0.0F, 0.0F}, new float[]{7.5F, 0.0F, 0.0F}, true), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Neck", "position", key(0.0F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false)),
            track("Head", "rotation", key(0.0F, new float[]{5.0F, 0.0F, 0.0F}, new float[]{5.0F, 0.0F, 0.0F}, true), key(0.8F, new float[]{2.5F, 0.0F, 0.0F}, new float[]{2.5F, 0.0F, 0.0F}, true), key(1.6F, new float[]{5.0F, 0.0F, 0.0F}, new float[]{5.0F, 0.0F, 0.0F}, true), key(2.3F, new float[]{7.81F, 0.0F, 0.0F}, new float[]{7.81F, 0.0F, 0.0F}, true), key(3.1F, new float[]{5.0F, 0.0F, 0.0F}, new float[]{5.0F, 0.0F, 0.0F}, true)),
            track("Head", "position", key(0.0F, new float[]{0.0F, 0.0F, -1.0F}, new float[]{0.0F, 0.0F, -1.0F}, false)),
            track("Fin1", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false), key(1.6F, new float[]{67.5F, 0.0F, 0.0F}, new float[]{67.5F, 0.0F, 0.0F}, false), key(1.9F, new float[]{57.2697F, -18.3859F, 11.4279F}, new float[]{57.2697F, -18.3859F, 11.4279F}, false), key(2.5F, new float[]{32.4657F, -3.7999F, 37.3353F}, new float[]{32.4657F, -3.7999F, 37.3353F}, true), key(2.8F, new float[]{9.2342F, 14.5214F, 15.5893F}, new float[]{9.2342F, 14.5214F, 15.5893F}, false), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false)),
            track("Fin1", "position", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false), key(1.6F, new float[]{0.0F, 0.0F, 4.0F}, new float[]{0.0F, 0.0F, 4.0F}, false), key(2.5F, new float[]{-2.0F, 3.0F, 2.0F}, new float[]{-2.0F, 3.0F, 2.0F}, false), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false)),
            track("Fin1", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(0.3F, new float[]{1.0F, 1.1F, 1.0F}, new float[]{1.0F, 1.1F, 1.0F}, false), key(0.5F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false)),
            track("Fin3", "rotation", key(0.0F, new float[]{25.0F, 0.0F, 0.0F}, new float[]{25.0F, 0.0F, 0.0F}, true), key(0.8F, new float[]{30.3576F, -4.599F, -8.8892F}, new float[]{30.3576F, -4.599F, -8.8892F}, true), key(1.6F, new float[]{35.0F, 0.0F, 0.0F}, new float[]{35.0F, 0.0F, 0.0F}, true), key(3.1F, new float[]{25.0F, 0.0F, 0.0F}, new float[]{25.0F, 0.0F, 0.0F}, true)),
            track("Fin3", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(1.7F, new float[]{1.0F, 1.1F, 1.0F}, new float[]{1.0F, 1.1F, 1.0F}, false), key(3.1F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false)),
            track("Tail1", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.6F, new float[]{12.5F, 0.0F, 0.0F}, new float[]{12.5F, 0.0F, 0.0F}, true), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Tail2", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.8F, new float[]{-10.0F, 0.0F, 0.0F}, new float[]{-10.0F, 0.0F, 0.0F}, true), key(1.6F, new float[]{-10.0F, 0.0F, 0.0F}, new float[]{-10.0F, 0.0F, 0.0F}, true), key(2.3F, new float[]{5.62F, 0.0F, 0.0F}, new float[]{5.62F, 0.0F, 0.0F}, true), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Fin4", "rotation", key(0.0F, new float[]{25.0F, 0.0F, 0.0F}, new float[]{25.0F, 0.0F, 0.0F}, true), key(0.8F, new float[]{29.1183F, 4.7911F, 8.7878F}, new float[]{29.1183F, 4.7911F, 8.7878F}, true), key(1.6F, new float[]{32.5F, 0.0F, 0.0F}, new float[]{32.5F, 0.0F, 0.0F}, true), key(3.1F, new float[]{25.0F, 0.0F, 0.0F}, new float[]{25.0F, 0.0F, 0.0F}, true)),
            track("Fin4", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(1.6F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(3.1F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false)),
            track("Fin2", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.6F, new float[]{67.5F, 0.0F, 0.0F}, new float[]{67.5F, 0.0F, 0.0F}, false), key(1.9F, new float[]{51.1221F, 18.134F, -12.9912F}, new float[]{51.1221F, 18.134F, -12.9912F}, false), key(2.5F, new float[]{32.2956F, 4.0127F, -39.832F}, new float[]{32.2956F, 4.0127F, -39.832F}, true), key(2.8F, new float[]{15.7409F, -15.1444F, -16.4004F}, new float[]{15.7409F, -15.1444F, -16.4004F}, false), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false)),
            track("Fin2", "position", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false), key(1.6F, new float[]{0.0F, 0.0F, 4.0F}, new float[]{0.0F, 0.0F, 4.0F}, false), key(2.5F, new float[]{1.0F, 3.0F, 2.0F}, new float[]{1.0F, 3.0F, 2.0F}, false), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false)),
            track("Fin2", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(0.3F, new float[]{1.0F, 1.1F, 1.0F}, new float[]{1.0F, 1.1F, 1.0F}, false), key(0.5F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false)),
            track("Belly", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.1F, new float[]{0.9148F, 0.0399F, -2.4997F}, new float[]{0.9148F, 0.0399F, -2.4997F}, true), key(0.3F, new float[]{1.5837F, -0.036F, 0.422F}, new float[]{1.5837F, -0.036F, 0.422F}, true), key(0.4F, new float[]{2.333F, -0.1298F, 2.9716F}, new float[]{2.333F, -0.1298F, 2.9716F}, true), key(0.5F, new float[]{1.5837F, -0.036F, 0.422F}, new float[]{1.5837F, -0.036F, 0.422F}, true), key(1.2F, new float[]{2.5F, 0.0F, 0.0F}, new float[]{2.5F, 0.0F, 0.0F}, true), key(2.3F, new float[]{-2.5F, 0.0F, 0.0F}, new float[]{-2.5F, 0.0F, 0.0F}, true), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Belly", "position", key(0.0F, new float[]{0.0F, 1.0F, 0.0F}, new float[]{0.0F, 1.0F, 0.0F}, false), key(2.3F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false), key(3.1F, new float[]{0.0F, 1.0F, 0.0F}, new float[]{0.0F, 1.0F, 0.0F}, false))
        }));
        map.put("adult_swim", new Animation(4.0F, true, new Track[]{
            track("Fin2", "rotation", key(0.0F, new float[]{38.3145F, 7.8365F, 63.8199F}, new float[]{38.3145F, 7.8365F, 63.8199F}, true), key(1.125F, new float[]{-2.4368F, 1.472F, -26.4394F}, new float[]{-2.4368F, 1.472F, -26.4394F}, true), key(2.125F, new float[]{38.2586F, -7.506F, 57.1576F}, new float[]{38.2586F, -7.506F, 57.1576F}, true), key(3.125F, new float[]{-2.4368F, 1.472F, -26.4394F}, new float[]{-2.4368F, 1.472F, -26.4394F}, true), key(4.0F, new float[]{38.3145F, 7.8365F, 63.8199F}, new float[]{38.3145F, 7.8365F, 63.8199F}, true)),
            track("Fin2", "position", key(0.0F, new float[]{1.0F, 0.0F, 0.0F}, new float[]{1.0F, 0.0F, 0.0F}, false)),
            track("Fin1", "rotation", key(0.0F, new float[]{39.9186F, 0.0009F, -63.5415F}, new float[]{39.9186F, 0.0009F, -63.5415F}, true), key(1.125F, new float[]{-2.4797F, -2.6081F, 30.3242F}, new float[]{-2.4797F, -2.6081F, 30.3242F}, true), key(2.125F, new float[]{39.8184F, -0.271F, -62.0833F}, new float[]{39.8184F, -0.271F, -62.0833F}, true), key(3.125F, new float[]{-4.2672F, -0.8614F, 30.2951F}, new float[]{-4.2672F, -0.8614F, 30.2951F}, true), key(4.0F, new float[]{39.9186F, 0.0009F, -63.5415F}, new float[]{39.9186F, 0.0009F, -63.5415F}, true)),
            track("Fin1", "position", key(0.0F, new float[]{-1.0F, 0.0F, 0.0F}, new float[]{-1.0F, 0.0F, 0.0F}, false)),
            track("Fin3", "position", key(0.0F, new float[]{-2.0F, 0.0F, 0.0F}, new float[]{-2.0F, 0.0F, 0.0F}, false)),
            track("Fin4", "position", key(0.0F, new float[]{3.0F, 0.0F, 0.0F}, new float[]{3.0F, 0.0F, 0.0F}, false))
        }));
        map.put("adult_attack", new Animation(0.875F, true, new Track[]{
            track("Body", "position", key(0.625F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false), key(0.6667F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false), key(0.7083F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false)),
            track("Neck", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.25F, new float[]{-14.643F, -2.735F, -1.4605F}, new float[]{-14.643F, -2.735F, -1.4605F}, true), key(0.5F, new float[]{17.857F, -2.735F, -1.4605F}, new float[]{17.857F, -2.735F, -1.4605F}, true), key(0.5833F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.7083F, new float[]{5.0F, 0.0F, 0.0F}, new float[]{5.0F, 0.0F, 0.0F}, true), key(0.875F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Head", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.5F, new float[]{-50.0F, 0.0F, 0.0F}, new float[]{-50.0F, 0.0F, 0.0F}, true), key(0.6667F, new float[]{10.0F, 0.0F, 0.0F}, new float[]{10.0F, 0.0F, 0.0F}, true), key(0.875F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Head", "position", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false), key(0.5F, new float[]{0.0F, 0.0F, 1.0F}, new float[]{0.0F, 0.0F, 1.0F}, false), key(0.6667F, new float[]{0.0F, 0.0F, -3.0F}, new float[]{0.0F, 0.0F, -3.0F}, false), key(0.875F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false)),
            track("Head", "scale", key(0.5F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true), key(0.5833F, new float[]{1.0F, 1.2F, 1.3F}, new float[]{1.0F, 1.2F, 1.3F}, true), key(0.6667F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true)),
            track("Jaw", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.3333F, new float[]{30.0F, 0.0F, 0.0F}, new float[]{30.0F, 0.0F, 0.0F}, true), key(0.5F, new float[]{32.5F, 0.0F, 0.0F}, new float[]{32.5F, 0.0F, 0.0F}, true), key(0.5833F, new float[]{32.68F, 0.0F, 0.0F}, new float[]{32.68F, 0.0F, 0.0F}, true), key(0.7083F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.8333F, new float[]{5.0F, 0.0F, 0.0F}, new float[]{5.0F, 0.0F, 0.0F}, true), key(0.9167F, new float[]{0.0007F, 0.0624F, -0.0443F}, new float[]{0.0007F, 0.0624F, -0.0443F}, true)),
            track("Eyes", "scale", key(0.5F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true), key(0.75F, new float[]{1.0F, 0.0F, 1.0F}, new float[]{1.0F, 0.0F, 1.0F}, true), key(1.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true)),
            track("Belly", "scale", key(0.5F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true), key(0.7083F, new float[]{1.0F, 1.0F, 1.1F}, new float[]{1.0F, 1.0F, 1.1F}, true), key(0.875F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true))
        }));
        map.put("adult_quejar", new Animation(0.75F, false, new Track[]{
            track("Neck", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.125F, new float[]{0.0F, -10.0F, 0.0F}, new float[]{0.0F, -10.0F, 0.0F}, true), key(0.25F, new float[]{1.7689F, -12.3454F, -10.2293F}, new float[]{1.7689F, -12.3454F, -10.2293F}, true), key(0.5417F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Head", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.125F, new float[]{0.0F, 8.75F, 0.0F}, new float[]{0.0F, 8.75F, 0.0F}, true), key(0.25F, new float[]{-2.7471F, -12.1991F, 12.7936F}, new float[]{-2.7471F, -12.1991F, 12.7936F}, true), key(0.375F, new float[]{1.907F, -14.185F, -7.7372F}, new float[]{1.907F, -14.185F, -7.7372F}, true), key(0.5417F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Jaw", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.25F, new float[]{12.5F, 0.0F, 0.0F}, new float[]{12.5F, 0.0F, 0.0F}, true), key(0.5F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Eyes", "rotation", key(0.75F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Eyes", "scale", key(0.25F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true), key(0.375F, new float[]{1.0F, 0.0F, 1.0F}, new float[]{1.0F, 0.0F, 1.0F}, true), key(0.75F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true)),
            track("Belly", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(0.125F, new float[]{1.0F, 1.1F, 1.0F}, new float[]{1.0F, 1.1F, 1.0F}, false), key(0.25F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(0.4167F, new float[]{1.0F, 1.0F, 1.1571F}, new float[]{1.0F, 1.0F, 1.1571F}, false), key(0.5417F, new float[]{1.0F, 1.0F, 1.1F}, new float[]{1.0F, 1.0F, 1.1F}, false), key(0.625F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false))
        }));
        map.put("adult_mirar", new Animation(2.75F, false, new Track[]{
            track("Neck", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.25F, new float[]{0.0F, 12.5F, 0.0F}, new float[]{0.0F, 12.5F, 0.0F}, true), key(1.0F, new float[]{0.0F, 17.5F, 0.0F}, new float[]{0.0F, 17.5F, 0.0F}, true), key(1.25F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.5F, new float[]{0.0F, -12.5F, 0.0F}, new float[]{0.0F, -12.5F, 0.0F}, true), key(2.25F, new float[]{0.0F, -17.5F, 0.0F}, new float[]{0.0F, -17.5F, 0.0F}, true), key(2.75F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Head", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.25F, new float[]{0.0F, -12.5F, 0.0F}, new float[]{0.0F, -12.5F, 0.0F}, true), key(1.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.25F, new float[]{0.0F, 12.5F, 0.0F}, new float[]{0.0F, 12.5F, 0.0F}, true), key(2.25F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(2.5F, new float[]{0.0F, -5.0F, 0.0F}, new float[]{0.0F, -5.0F, 0.0F}, true), key(2.75F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Jaw", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.0F, new float[]{10.0F, 0.0F, 0.0F}, new float[]{10.0F, 0.0F, 0.0F}, true), key(1.5F, new float[]{10.0F, 0.0F, 0.0F}, new float[]{10.0F, 0.0F, 0.0F}, true), key(2.75F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true))
        }));
        map.put("baby_idle", new Animation(2.8802F, true, new Track[]{
            track("Head", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.7F, new float[]{-5.0F, 0.0F, 0.0F}, new float[]{-5.0F, 0.0F, 0.0F}, true), key(1.4F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(2.2F, new float[]{3.12F, 0.0F, 0.0F}, new float[]{3.12F, 0.0F, 0.0F}, true), key(2.9F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Jaw", "rotation", key(0.0F, new float[]{7.5F, 0.0F, 0.0F}, new float[]{7.5F, 0.0F, 0.0F}, true), key(1.4F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(2.9F, new float[]{7.5F, 0.0F, 0.0F}, new float[]{7.5F, 0.0F, 0.0F}, true)),
            track("Eyes", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true), key(0.2F, new float[]{1.0F, 0.0F, 1.0F}, new float[]{1.0F, 0.0F, 1.0F}, true), key(0.5F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true)),
            track("Tail2", "rotation", key(0.0F, new float[]{0.0F, -7.5F, 0.0F}, new float[]{0.0F, -7.5F, 0.0F}, true), key(0.7F, new float[]{-3.5856F, 16.4001F, -12.3541F}, new float[]{-3.5856F, 16.4001F, -12.3541F}, true), key(1.4F, new float[]{0.0F, 10.0F, 0.0F}, new float[]{0.0F, 10.0F, 0.0F}, true), key(2.2F, new float[]{-2.6098F, -14.1953F, 13.6116F}, new float[]{-2.6098F, -14.1953F, 13.6116F}, true), key(3.1F, new float[]{0.0F, -7.5F, 0.0F}, new float[]{0.0F, -7.5F, 0.0F}, true)),
            track("Belly", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true), key(3.1F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true)),
            track("Tail1", "rotation", key(0.0F, new float[]{0.0F, 10.0F, 0.0F}, new float[]{0.0F, 10.0F, 0.0F}, true), key(1.4F, new float[]{0.0F, -10.0F, 0.0F}, new float[]{0.0F, -10.0F, 0.0F}, true), key(2.9F, new float[]{0.0F, 10.0F, 0.0F}, new float[]{0.0F, 10.0F, 0.0F}, true)),
            track("Neck", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.4F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(2.9F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Neck", "position", key(0.0F, new float[]{0.0F, -1.0F, -1.0F}, new float[]{0.0F, -1.0F, -1.0F}, true))
        }));
        map.put("baby_walk", new Animation(3.1008F, true, new Track[]{
            track("Head", "rotation", key(0.0F, new float[]{5.0F, 0.0F, 0.0F}, new float[]{5.0F, 0.0F, 0.0F}, true), key(0.8F, new float[]{2.5F, 0.0F, 0.0F}, new float[]{2.5F, 0.0F, 0.0F}, true), key(1.6F, new float[]{5.0F, 0.0F, 0.0F}, new float[]{5.0F, 0.0F, 0.0F}, true), key(2.3F, new float[]{7.81F, 0.0F, 0.0F}, new float[]{7.81F, 0.0F, 0.0F}, true), key(3.1F, new float[]{5.0F, 0.0F, 0.0F}, new float[]{5.0F, 0.0F, 0.0F}, true)),
            track("Head", "position", key(0.0F, new float[]{0.0F, 0.0F, -1.0F}, new float[]{0.0F, 0.0F, -1.0F}, false)),
            track("Tail2", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.8F, new float[]{-10.0F, 0.0F, 0.0F}, new float[]{-10.0F, 0.0F, 0.0F}, true), key(1.6F, new float[]{-10.0F, 0.0F, 0.0F}, new float[]{-10.0F, 0.0F, 0.0F}, true), key(2.3F, new float[]{5.62F, 0.0F, 0.0F}, new float[]{5.62F, 0.0F, 0.0F}, true), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Belly", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.1F, new float[]{0.9148F, 0.0399F, -2.4997F}, new float[]{0.9148F, 0.0399F, -2.4997F}, true), key(0.3F, new float[]{1.5837F, -0.036F, 0.422F}, new float[]{1.5837F, -0.036F, 0.422F}, true), key(0.4F, new float[]{2.333F, -0.1298F, 2.9716F}, new float[]{2.333F, -0.1298F, 2.9716F}, true), key(0.5F, new float[]{1.5837F, -0.036F, 0.422F}, new float[]{1.5837F, -0.036F, 0.422F}, true), key(1.2F, new float[]{2.5F, 0.0F, 0.0F}, new float[]{2.5F, 0.0F, 0.0F}, true), key(2.3F, new float[]{-2.5F, 0.0F, 0.0F}, new float[]{-2.5F, 0.0F, 0.0F}, true), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Belly", "position", key(0.0F, new float[]{0.0F, 1.0F, 0.0F}, new float[]{0.0F, 1.0F, 0.0F}, false), key(2.3F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false), key(3.1F, new float[]{0.0F, 1.0F, 0.0F}, new float[]{0.0F, 1.0F, 0.0F}, false)),
            track("Tail1", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.6F, new float[]{12.5F, 0.0F, 0.0F}, new float[]{12.5F, 0.0F, 0.0F}, true), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Neck", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.5F, new float[]{-2.52F, 0.0F, 0.0F}, new float[]{-2.52F, 0.0F, 0.0F}, true), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Neck", "position", key(0.0F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false), key(1.5F, new float[]{0.0F, -1.0F, -1.0F}, new float[]{0.0F, -1.0F, -1.0F}, false), key(3.1F, new float[]{0.0F, -1.0F, 0.0F}, new float[]{0.0F, -1.0F, 0.0F}, false)),
            track("Fin1", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false), key(1.6F, new float[]{67.5F, 0.0F, 0.0F}, new float[]{67.5F, 0.0F, 0.0F}, false), key(1.9F, new float[]{57.2697F, -18.3859F, 11.4279F}, new float[]{57.2697F, -18.3859F, 11.4279F}, false), key(2.5F, new float[]{32.4657F, -3.7999F, 37.3353F}, new float[]{32.4657F, -3.7999F, 37.3353F}, true), key(2.8F, new float[]{9.2342F, 14.5214F, 15.5893F}, new float[]{9.2342F, 14.5214F, 15.5893F}, false), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false)),
            track("Fin3", "rotation", key(0.0F, new float[]{25.0F, 0.0F, 0.0F}, new float[]{25.0F, 0.0F, 0.0F}, true), key(0.8F, new float[]{30.3576F, -4.599F, -8.8892F}, new float[]{30.3576F, -4.599F, -8.8892F}, true), key(1.6F, new float[]{35.0F, 0.0F, 0.0F}, new float[]{35.0F, 0.0F, 0.0F}, true), key(3.1F, new float[]{25.0F, 0.0F, 0.0F}, new float[]{25.0F, 0.0F, 0.0F}, true)),
            track("Fin3", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(1.7F, new float[]{1.0F, 1.1F, 1.0F}, new float[]{1.0F, 1.1F, 1.0F}, false), key(3.1F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false)),
            track("Fin2", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.6F, new float[]{67.5F, 0.0F, 0.0F}, new float[]{67.5F, 0.0F, 0.0F}, false), key(1.9F, new float[]{51.1221F, 18.134F, -12.9912F}, new float[]{51.1221F, 18.134F, -12.9912F}, false), key(2.5F, new float[]{32.2956F, 4.0127F, -39.832F}, new float[]{32.2956F, 4.0127F, -39.832F}, true), key(2.8F, new float[]{15.7409F, -15.1444F, -16.4004F}, new float[]{15.7409F, -15.1444F, -16.4004F}, false), key(3.1F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false)),
            track("Fin4", "rotation", key(0.0F, new float[]{25.0F, 0.0F, 0.0F}, new float[]{25.0F, 0.0F, 0.0F}, true), key(0.8F, new float[]{29.1183F, 4.7911F, 8.7878F}, new float[]{29.1183F, 4.7911F, 8.7878F}, true), key(1.6F, new float[]{32.5F, 0.0F, 0.0F}, new float[]{32.5F, 0.0F, 0.0F}, true), key(3.1F, new float[]{25.0F, 0.0F, 0.0F}, new float[]{25.0F, 0.0F, 0.0F}, true)),
            track("Fin4", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(1.6F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(3.1F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false))
        }));
        map.put("baby_swim", new Animation(4.0F, true, new Track[]{
            track("Neck", "position", key(0.0F, new float[]{0.0F, 0.0F, -1.0F}, new float[]{0.0F, 0.0F, -1.0F}, false)),
            track("Fin1", "rotation", key(0.0F, new float[]{39.9186F, 0.0009F, -63.5415F}, new float[]{39.9186F, 0.0009F, -63.5415F}, true), key(1.125F, new float[]{-2.4797F, -2.6081F, 30.3242F}, new float[]{-2.4797F, -2.6081F, 30.3242F}, true), key(2.125F, new float[]{39.8184F, -0.271F, -62.0833F}, new float[]{39.8184F, -0.271F, -62.0833F}, true), key(3.125F, new float[]{-4.2672F, -0.8614F, 30.2951F}, new float[]{-4.2672F, -0.8614F, 30.2951F}, true), key(4.0F, new float[]{39.9186F, 0.0009F, -63.5415F}, new float[]{39.9186F, 0.0009F, -63.5415F}, true)),
            track("Fin1", "position", key(0.0F, new float[]{-1.0F, 1.0F, 0.0F}, new float[]{-1.0F, 1.0F, 0.0F}, false)),
            track("Fin3", "position", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false)),
            track("Fin2", "rotation", key(0.0F, new float[]{38.3145F, 7.8365F, 63.8199F}, new float[]{38.3145F, 7.8365F, 63.8199F}, true), key(1.125F, new float[]{-2.4368F, 1.472F, -26.4394F}, new float[]{-2.4368F, 1.472F, -26.4394F}, true), key(2.125F, new float[]{38.2586F, -7.506F, 57.1576F}, new float[]{38.2586F, -7.506F, 57.1576F}, true), key(3.125F, new float[]{-2.4368F, 1.472F, -26.4394F}, new float[]{-2.4368F, 1.472F, -26.4394F}, true), key(4.0F, new float[]{38.3145F, 7.8365F, 63.8199F}, new float[]{38.3145F, 7.8365F, 63.8199F}, true)),
            track("Fin2", "position", key(0.0F, new float[]{1.0F, 1.0F, 0.0F}, new float[]{1.0F, 1.0F, 0.0F}, false)),
            track("Fin4", "position", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, false))
        }));
        map.put("baby_quejar", new Animation(0.75F, false, new Track[]{
            track("Head", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.125F, new float[]{0.0F, 8.75F, 0.0F}, new float[]{0.0F, 8.75F, 0.0F}, true), key(0.25F, new float[]{-2.7471F, -12.1991F, 12.7936F}, new float[]{-2.7471F, -12.1991F, 12.7936F}, true), key(0.375F, new float[]{1.907F, -14.185F, -7.7372F}, new float[]{1.907F, -14.185F, -7.7372F}, true), key(0.5417F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Jaw", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.25F, new float[]{12.5F, 0.0F, 0.0F}, new float[]{12.5F, 0.0F, 0.0F}, true), key(0.5F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Eyes", "rotation", key(0.75F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Eyes", "scale", key(0.25F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true), key(0.375F, new float[]{1.0F, 0.0F, 1.0F}, new float[]{1.0F, 0.0F, 1.0F}, true), key(0.75F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, true)),
            track("Belly", "scale", key(0.0F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(0.125F, new float[]{1.0F, 1.1F, 1.0F}, new float[]{1.0F, 1.1F, 1.0F}, false), key(0.25F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false), key(0.4167F, new float[]{1.0F, 1.0F, 1.1571F}, new float[]{1.0F, 1.0F, 1.1571F}, false), key(0.5417F, new float[]{1.0F, 1.0F, 1.1F}, new float[]{1.0F, 1.0F, 1.1F}, false), key(0.625F, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, false)),
            track("Neck", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.125F, new float[]{0.0F, -10.0F, 0.0F}, new float[]{0.0F, -10.0F, 0.0F}, true), key(0.25F, new float[]{1.7689F, -12.3454F, -10.2293F}, new float[]{1.7689F, -12.3454F, -10.2293F}, true), key(0.5417F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true))
        }));
        map.put("baby_mirar", new Animation(2.75F, false, new Track[]{
            track("Head", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.25F, new float[]{0.0F, -12.5F, 0.0F}, new float[]{0.0F, -12.5F, 0.0F}, true), key(1.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.25F, new float[]{0.0F, 12.5F, 0.0F}, new float[]{0.0F, 12.5F, 0.0F}, true), key(2.25F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(2.5F, new float[]{0.0F, -5.0F, 0.0F}, new float[]{0.0F, -5.0F, 0.0F}, true), key(2.75F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Jaw", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.0F, new float[]{10.0F, 0.0F, 0.0F}, new float[]{10.0F, 0.0F, 0.0F}, true), key(1.5F, new float[]{10.0F, 0.0F, 0.0F}, new float[]{10.0F, 0.0F, 0.0F}, true), key(2.75F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true)),
            track("Neck", "rotation", key(0.0F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(0.25F, new float[]{0.0F, 12.5F, 0.0F}, new float[]{0.0F, 12.5F, 0.0F}, true), key(1.0F, new float[]{0.0F, 17.5F, 0.0F}, new float[]{0.0F, 17.5F, 0.0F}, true), key(1.25F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true), key(1.5F, new float[]{0.0F, -12.5F, 0.0F}, new float[]{0.0F, -12.5F, 0.0F}, true), key(2.25F, new float[]{0.0F, -17.5F, 0.0F}, new float[]{0.0F, -17.5F, 0.0F}, true), key(2.75F, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, true))
        }));
        return Map.copyOf(map);
    }

    private static Track track(String bone, String channel, Key... keys) {
        return new Track(bone, channel, keys);
    }

    private static Key key(float time, float[] pre, float[] post, boolean catmullRom) {
        return new Key(time, pre, post, catmullRom);
    }

    @Override
    public void setupAnim(ArchelonEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.renderBaby = entity.isBaby();
        ModelPart activeRoot = this.root();
        activeRoot.resetPose();
        activeRoot.y = 24.0F;
        Map<String, ModelPart> parts = this.renderBaby ? this.babyParts : this.adultParts;
        float seconds = ageInTicks / 20.0F;
        boolean moving = entity.getDeltaMovement().horizontalDistanceSqr() > 0.0004D;
        String mainAnimation;
        if (entity.isInWater()) {
            if (this.renderBaby) {
                mainAnimation = moving ? "baby_swim" : "baby_idle_swim";
            } else {
                mainAnimation = moving ? "adult_swim" : "adult_idle_swim";
            }
        } else if (moving) {
            mainAnimation = this.renderBaby ? "baby_walk" : "adult_walk";
        } else {
            mainAnimation = this.renderBaby ? "baby_idle" : "adult_idle";
        }

        applyAnimation(mainAnimation, seconds, parts);
        if (!this.renderBaby && this.attackTime > 0.0F) {
            applyAnimation("adult_attack", (1.0F - this.attackTime) * 0.875F, parts);
        }
        if (entity.getExtraAnimation() == 1) {
            applyAnimation(this.renderBaby ? "baby_quejar" : "adult_quejar",
                    entity.getExtraAnimationSeconds(ageInTicks - entity.tickCount), parts);
        } else if (entity.getExtraAnimation() == 2) {
            applyAnimation(this.renderBaby ? "baby_mirar" : "adult_mirar",
                    entity.getExtraAnimationSeconds(ageInTicks - entity.tickCount), parts);
        }
        this.applySwimExpression(entity, seconds, parts, moving);
        this.applyPhysics(entity, ageInTicks, parts);
    }

    private void applySwimExpression(
            ArchelonEntity entity,
            float seconds,
            Map<String, ModelPart> parts,
            boolean moving
    ) {
        if (!entity.isInWater()) {
            return;
        }

        boolean baby = this.renderBaby;
        float phase180 = seconds * 180.0F;
        float phase90 = seconds * 90.0F;

        ModelPart body = parts.get("Body");
        ModelPart neck = parts.get("Neck");
        ModelPart head = parts.get("Head");
        ModelPart fin1 = parts.get("Fin1");
        ModelPart fin2 = parts.get("Fin2");
        ModelPart fin3 = parts.get("Fin3");
        ModelPart fin4 = parts.get("Fin4");
        ModelPart tail1 = parts.get("Tail1");
        ModelPart tail2 = parts.get("Tail2");

        float bodyPitch;
        float neckPitch;
        float tailPitch;
        if (baby) {
            bodyPitch = moving ? sinDegrees(phase180) * 5.0F : -10.0F + sinDegrees(phase180) * 5.0F;
            neckPitch = moving ? sinDegrees(phase180 - 60.0F) * -5.0F
                    : 12.5F + sinDegrees(phase180) * 5.0F;
            tailPitch = moving ? sinDegrees(phase180 + 75.0F) * -15.0F
                    : sinDegrees(phase180 + 75.0F) * -5.0F;
        } else {
            bodyPitch = sinDegrees(phase180) * 5.0F;
            neckPitch = moving ? sinDegrees(phase180 - 60.0F) * -5.0F
                    : 5.0F + sinDegrees(phase90 - 60.0F) * -5.0F;
            tailPitch = sinDegrees(phase180 + 75.0F) * -15.0F;
        }

        float bodyVerticalPhase = moving && !baby ? phase180 : phase90;
        if (body != null) {
            body.xRot -= radians(bodyPitch);
            body.zRot -= radians(sinDegrees(phase90) * 5.0F);
            body.y -= -sinDegrees(bodyVerticalPhase - 60.0F) * 2.0F;
            body.z += sinDegrees(phase90);
        }
        if (neck != null) {
            neck.xRot -= radians(neckPitch);
            float neckRollPhase = moving ? phase90 : (baby ? phase90 : phase180);
            float neckRoll = baby && !moving
                    ? sinDegrees(phase90) * 5.0F
                    : sinDegrees(neckRollPhase - 60.0F) * -5.0F;
            neck.zRot -= radians(neckRoll);
            if (baby) {
                neck.z -= 1.0F;
            }
        }
        if (head != null) {
            float headPitchPhase = baby || moving ? phase180 : phase90;
            float headRollPhase = baby || moving ? phase90 : phase180;
            head.xRot -= radians((!baby && !moving ? 5.0F : 0.0F)
                    + sinDegrees(headPitchPhase + 30.0F) * -5.0F);
            head.zRot -= radians(sinDegrees(headRollPhase + 30.0F) * -5.0F);
        }
        if (tail1 != null) {
            float tailRollPhase = moving ? phase90 : (baby ? phase90 : phase180);
            tail1.xRot -= radians(tailPitch);
            tail1.zRot -= radians(sinDegrees(tailRollPhase + 60.0F) * -5.0F);
        }
        if (tail2 != null) {
            float tail2PitchPhase = baby || moving ? phase180 : phase90;
            tail2.xRot -= radians(sinDegrees(tail2PitchPhase + 30.0F) * -20.0F);
            tail2.zRot -= radians(sinDegrees(phase90) * -5.0F);
        }

        if (fin1 != null) {
            float fin1BasePitch = !baby && !moving ? 30.0F : 0.0F;
            fin1.xRot -= radians(fin1BasePitch + sinDegrees(phase180 - 150.0F) * 15.0F);
            fin1.zRot -= radians(-45.0F + sinDegrees(phase180 - 60.0F) * 15.0F);
            if (baby || moving) {
                fin1.x -= 1.0F;
            }
            if (baby) {
                fin1.y -= 1.0F;
            }
        }
        if (fin2 != null) {
            fin2.xRot -= radians(sinDegrees(phase180 - 150.0F) * 15.0F);
            fin2.zRot -= radians(45.0F + sinDegrees(phase180 - 60.0F) * -15.0F);
            if (baby || moving) {
                fin2.x += 1.0F;
            }
            if (baby) {
                fin2.y -= 1.0F;
            }
        }
        if (fin3 != null) {
            float baseX = moving && !baby ? 0.3986F : 0.0F;
            float baseY = moving && !baby ? -8.7425F : 0.0F;
            float baseZ = moving && !baby ? -41.6295F : -45.0F;
            fin3.xRot -= radians(baseX + sinDegrees(phase180 - 150.0F) * 15.0F);
            fin3.yRot += radians(baseY);
            fin3.zRot -= radians(baseZ + sinDegrees(phase180 - 60.0F) * 15.0F);
            if (moving && !baby) {
                fin3.x -= 2.0F;
            }
        }
        if (fin4 != null) {
            float baseX = moving && !baby ? -6.5444F : 0.0F;
            float baseY = moving && !baby ? 6.8194F : 0.0F;
            float baseZ = moving && !baby ? 46.621F : 45.0F;
            fin4.xRot -= radians(baseX + sinDegrees(phase180 - 150.0F) * 15.0F);
            fin4.yRot += radians(baseY);
            fin4.zRot -= radians(baseZ + sinDegrees(phase180 - 60.0F) * -15.0F);
            if (moving && !baby) {
                fin4.x += 3.0F;
            }
        }
    }

    private void applyPhysics(ArchelonEntity entity, float ageInTicks, Map<String, ModelPart> parts) {
        float deltaSeconds = 0.05F;
        if (!Float.isNaN(this.lastAnimationAge)) {
            deltaSeconds = Mth.clamp(Math.abs(ageInTicks - this.lastAnimationAge) / 20.0F, 0.0F, 0.1F);
        }
        this.lastAnimationAge = ageInTicks;
        float bodyYaw = entity.yBodyRot;
        if (!this.physicsInitialized) {
            this.previousYaw = bodyYaw;
            this.smoothYaw1 = bodyYaw;
            this.smoothYaw2 = bodyYaw;
            this.physicsInitialized = true;
        }

        float bodyError = Mth.wrapDegrees(bodyYaw - this.previousYaw);
        this.previousYaw += bodyError * 2.5F * deltaSeconds;
        float yawError = Mth.wrapDegrees(bodyYaw - this.previousYaw);
        float firstError = Mth.wrapDegrees(this.previousYaw - this.smoothYaw1);
        this.smoothYaw1 += firstError * 6.0F * deltaSeconds;
        float secondError = Mth.wrapDegrees(this.smoothYaw1 - this.smoothYaw2);
        this.smoothYaw2 += secondError * 6.0F * deltaSeconds;

        float groundTarget = entity.onGround() && !entity.isInWater() ? 1.0F : 0.0F;
        this.groundBlend += (groundTarget - this.groundBlend) * Mth.clamp(8.0F * deltaSeconds, 0.0F, 1.0F);
        float turn = Mth.clamp(yawError / 25.0F, -1.0F, 1.0F) * this.groundBlend;
        float leftTarget = Math.max(turn, 0.0F) * 20.0F;
        float rightTarget = Math.max(-turn, 0.0F) * 20.0F;
        this.finLeft += (leftTarget - this.finLeft) * Mth.clamp(8.0F * deltaSeconds, 0.0F, 1.0F);
        this.finRight += (rightTarget - this.finRight) * Mth.clamp(8.0F * deltaSeconds, 0.0F, 1.0F);

        float pitchTarget = entity.isInWater() || !entity.onGround()
                ? Mth.clamp((float) (-entity.getDeltaMovement().y * 25.0D), -45.0F, 45.0F)
                : 0.0F;
        this.verticalPitch += (pitchTarget - this.verticalPitch)
                * Mth.clamp(4.0F * deltaSeconds, 0.0F, 1.0F);

        ModelPart body = parts.get("Body");
        ModelPart neck = parts.get("Neck");
        ModelPart head = parts.get("Head");
        ModelPart tail1 = parts.get("Tail1");
        ModelPart tail2 = parts.get("Tail2");
        ModelPart fin1 = parts.get("Fin1");
        ModelPart fin2 = parts.get("Fin2");
        ModelPart fin3 = parts.get("Fin3");
        ModelPart fin4 = parts.get("Fin4");
        if (body != null) {
            body.xRot -= radians(this.verticalPitch);
            body.yRot += radians(-yawError);
        }
        if (neck != null) neck.yRot += radians(0.5F * yawError);
        if (head != null) head.yRot += radians(0.5F * yawError);
        if (tail1 != null) tail1.yRot += radians(-0.8F * firstError);
        if (tail2 != null) tail2.yRot += radians(-secondError);
        if (fin1 != null) fin1.zRot -= radians(this.finLeft);
        if (fin3 != null) fin3.zRot -= radians(this.finLeft);
        if (fin2 != null) fin2.zRot += radians(this.finRight);
        if (fin4 != null) fin4.zRot += radians(this.finRight);
    }

    private static float radians(float degrees) {
        return degrees * Mth.DEG_TO_RAD;
    }

    private static float sinDegrees(float degrees) {
        return Mth.sin(degrees * Mth.DEG_TO_RAD);
    }

    private static void applyAnimation(String name, float time, Map<String, ModelPart> parts) {
        Animation animation = ANIMATIONS.get(name);
        if (animation == null || animation.tracks.length == 0) return;
        float t = time;
        if (animation.length > 0.0F) {
            if (animation.loop) {
                t %= animation.length;
                if (t < 0.0F) t += animation.length;
            } else {
                t = Mth.clamp(t, 0.0F, animation.length);
            }
        }
        for (Track track : animation.tracks) {
            ModelPart part = parts.get(track.bone);
            if (part == null) continue;
            float[] value = sample(track.keys, t, animation.length, animation.loop);
            switch (track.channel) {
                case "rotation" -> {
                    part.xRot += -value[0] * Mth.DEG_TO_RAD;
                    part.yRot += value[1] * Mth.DEG_TO_RAD;
                    part.zRot += -value[2] * Mth.DEG_TO_RAD;
                }
                case "position" -> {
                    part.x += value[0];
                    part.y -= value[1];
                    part.z += value[2];
                }
                case "scale" -> {
                    part.xScale *= value[0];
                    part.yScale *= value[1];
                    part.zScale *= value[2];
                }
                default -> { }
            }
        }
    }

    private static float[] sample(Key[] keys, float time, float length, boolean loop) {
        if (keys.length == 0) return new float[]{0.0F,0.0F,0.0F};
        if (keys.length == 1) return keys[0].post().clone();
        float t = time;
        if (loop && length > 0.0F) { t %= length; if (t < 0.0F) t += length; }
        if (t <= keys[0].time()) return keys[0].pre().clone();
        if (t >= keys[keys.length - 1].time()) return keys[keys.length - 1].post().clone();
        int right = 1;
        while (right < keys.length && keys[right].time() < t) right++;
        Key a = keys[right - 1], b = keys[right];
        float leftTime = a.time(), rightTime = b.time();
        float span = Math.max(1.0E-5F, rightTime - leftTime);
        float u = Mth.clamp((t - leftTime) / span, 0.0F, 1.0F);
        float[] av = a.post(), bv = b.pre(), output = new float[3];
        if (!a.catmullRom()) {
            for (int i = 0; i < 3; i++) output[i] = av[i] + (bv[i] - av[i]) * u;
            return output;
        }
        Key p0 = keys[Math.max(0, right - 2)], p3 = keys[Math.min(keys.length - 1, right + 1)];
        float[] p0v = p0.post(), p3v = p3.pre();
        float u2 = u * u, u3 = u2 * u;
        for (int i = 0; i < 3; i++) {
            float m0 = (bv[i] - p0v[i]) * span / Math.max(1.0E-5F, rightTime - p0.time());
            float m1 = (p3v[i] - av[i]) * span / Math.max(1.0E-5F, p3.time() - leftTime);
            output[i] = (2*u3 - 3*u2 + 1)*av[i] + (u3-2*u2+u)*m0
                    + (-2*u3+3*u2)*bv[i] + (u3-u2)*m1;
        }
        return output;
    }

    @Override
    public ModelPart root() {
        return this.renderBaby ? this.babyRoot : this.adultRoot;
    }
}
