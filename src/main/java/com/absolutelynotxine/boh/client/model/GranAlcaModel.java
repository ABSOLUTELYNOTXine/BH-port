package com.absolutelynotxine.boh.client.model;

import com.absolutelynotxine.boh.entity.GranAlcaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

public final class GranAlcaModel extends HierarchicalModel<GranAlcaEntity> {
    public static final ModelLayerLocation ADULT_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("boh", "gran_alca"), "adult"
    );
    public static final ModelLayerLocation BABY_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("boh", "gran_alca_baby"), "baby"
    );

    private record Key(float time, float x, float y, float z, boolean catmullRom) {
        private float[] vector() {
            return new float[]{this.x, this.y, this.z};
        }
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
    private float alcaWet;
    private float gpPreviousYaw;
    private float gpL0;
    private float gpL1;
    private float swimYaw;
    private float swimYawC1;
    private float alcaVerticalSpeed;
    private float alcaGroundSpeed;
    private float alcaTilt;
    private boolean proceduralStateInitialized;

    public GranAlcaModel(ModelPart adultRoot, ModelPart babyRoot) {
        this.adultRoot = adultRoot;
        this.babyRoot = babyRoot;
        this.adultRoot.y = 24.0F;
        this.babyRoot.y = 24.0F;
        this.adultParts.put("Root", this.adultRoot.getChild("Root"));
        this.adultParts.put("Leg1", this.adultParts.get("Root").getChild("Leg1"));
        this.adultParts.put("Leg2", this.adultParts.get("Root").getChild("Leg2"));
        this.adultParts.put("Body", this.adultParts.get("Root").getChild("Body"));
        this.adultParts.put("Wing1", this.adultParts.get("Body").getChild("Wing1"));
        this.adultParts.put("Tail1", this.adultParts.get("Body").getChild("Tail1"));
        this.adultParts.put("Neck", this.adultParts.get("Body").getChild("Neck"));
        this.adultParts.put("Collar", this.adultParts.get("Neck").getChild("Collar"));
        this.adultParts.put("Head", this.adultParts.get("Neck").getChild("Head"));
        this.adultParts.put("Eyes", this.adultParts.get("Head").getChild("Eyes"));
        this.adultParts.put("Sobjaw", this.adultParts.get("Head").getChild("Sobjaw"));
        this.adultParts.put("Jaw", this.adultParts.get("Head").getChild("Jaw"));
        this.adultParts.put("Arnes", this.adultParts.get("Body").getChild("Arnes"));
        this.adultParts.put("Wing2", this.adultParts.get("Body").getChild("Wing2"));
        this.babyParts.put("Root", this.babyRoot.getChild("Root"));
        this.babyParts.put("Body", this.babyParts.get("Root").getChild("Body"));
        this.babyParts.put("Wing1", this.babyParts.get("Body").getChild("Wing1"));
        this.babyParts.put("Wing2", this.babyParts.get("Body").getChild("Wing2"));
        this.babyParts.put("Tail1", this.babyParts.get("Body").getChild("Tail1"));
        this.babyParts.put("Eyes", this.babyParts.get("Body").getChild("Eyes"));
        this.babyParts.put("Leg1", this.babyParts.get("Root").getChild("Leg1"));
        this.babyParts.put("Leg2", this.babyParts.get("Root").getChild("Leg2"));
    }

    public static LayerDefinition createAdultLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition bone_Root = root.addOrReplaceChild("Root", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -10.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Leg1 = bone_Root.addOrReplaceChild("Leg1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-4.5F, 10.0F, 4.5F, 0.0F, 0.0F, 0.0F));
        bone_Leg1.addOrReplaceChild("cube_Leg1_0",
                CubeListBuilder.create().texOffs(58, 39).addBox(-3.5F, 0.0F, -1.0F, 7.0F, 0.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, -0.5F, 0.0F, 0.7853981633974483F, 0.0F));
        PartDefinition bone_Leg2 = bone_Root.addOrReplaceChild("Leg2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(4.5F, 10.0F, 4.5F, 0.0F, 0.0F, 0.0F));
        bone_Leg2.addOrReplaceChild("cube_Leg2_0",
                CubeListBuilder.create().texOffs(58, 39).addBox(-3.5F, 0.0F, -1.0F, 7.0F, 0.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, -0.5F, 0.0F, -0.7853981633974483F, 0.0F));
        PartDefinition bone_Body = bone_Root.addOrReplaceChild("Body", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Body.addOrReplaceChild("cube_Body_0",
                CubeListBuilder.create().texOffs(40, 0).addBox(0.0F, -21.0F, -6.0F, 0.0F, 20.0F, 10.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Body.addOrReplaceChild("cube_Body_1",
                CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -19.0F, -5.0F, 10.0F, 19.0F, 10.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Body.addOrReplaceChild("cube_Body_2",
                CubeListBuilder.create().texOffs(60, 8).addBox(0.0F, -19.0F, 5.0F, 0.0F, 19.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Wing1 = bone_Body.addOrReplaceChild("Wing1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-4.5F, -11.0F, -2.0F, 0.0F, 0.0F, -0.39269908169872414F));
        bone_Wing1.addOrReplaceChild("cube_Wing1_0",
                CubeListBuilder.create().texOffs(52, 68).addBox(-0.5F, 0.0F, -1.0F, 1.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Wing1.addOrReplaceChild("cube_Wing1_1",
                CubeListBuilder.create().texOffs(62, 66).addBox(-0.5F, 2.0F, 2.0F, 1.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Wing1.addOrReplaceChild("cube_Wing1_2",
                CubeListBuilder.create().texOffs(24, 48).addBox(-0.5F, 0.0F, -3.0F, 0.0F, 10.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Wing1.addOrReplaceChild("cube_Wing1_3",
                CubeListBuilder.create().texOffs(58, 68).addBox(-0.5F, 2.0F, 1.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Tail1 = bone_Body.addOrReplaceChild("Tail1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -0.5F, -5.0F, 0.0F, 0.0F, 0.0F));
        bone_Tail1.addOrReplaceChild("cube_Tail1_0",
                CubeListBuilder.create().texOffs(60, 0).addBox(-2.0F, -0.5F, -7.0F, 4.0F, 1.0F, 7.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Tail1.addOrReplaceChild("cube_Tail1_1",
                CubeListBuilder.create().texOffs(40, 30).addBox(-4.0F, 0.5F, -9.0F, 8.0F, 0.0F, 9.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Neck = bone_Body.addOrReplaceChild("Neck", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -18.0F, 5.0F, 0.0F, 0.0F, 0.0F));
        bone_Neck.addOrReplaceChild("cube_Neck_0",
                CubeListBuilder.create().texOffs(40, 39).addBox(-2.0F, -13.0F, -2.0F, 4.0F, 15.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Neck.addOrReplaceChild("cube_Neck_1",
                CubeListBuilder.create().texOffs(0, 60).addBox(0.0F, -6.0F, -2.0F, 0.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Collar = bone_Neck.addOrReplaceChild("Collar", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -7.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Collar.addOrReplaceChild("cube_Collar_0",
                CubeListBuilder.create().texOffs(66, 8).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 5.0F, new CubeDeformation(0.05F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Head = bone_Neck.addOrReplaceChild("Head", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -11.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Head.addOrReplaceChild("cube_Head_0",
                CubeListBuilder.create().texOffs(58, 49).addBox(-3.0F, -3.0F, 0.0F, 6.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Head.addOrReplaceChild("cube_Head_1",
                CubeListBuilder.create().texOffs(62, 59).addBox(-3.0F, -4.0F, -2.0F, 6.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Eyes = bone_Head.addOrReplaceChild("Eyes", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -2.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Eyes.addOrReplaceChild("cube_Eyes_0",
                CubeListBuilder.create().texOffs(66, 22).addBox(-3.0F, -1.0F, 0.0F, 6.0F, 2.0F, 2.0F, new CubeDeformation(0.02F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Sobjaw = bone_Head.addOrReplaceChild("Sobjaw", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.0F, 0.0F, 5.0F, 0.0F, 0.0F, 0.0F));
        bone_Sobjaw.addOrReplaceChild("cube_Sobjaw_0",
                CubeListBuilder.create().texOffs(66, 15).addBox(-0.5F, -2.0F, 0.0F, 3.0F, 2.0F, 5.0F, new CubeDeformation(0.02F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Sobjaw.addOrReplaceChild("cube_Sobjaw_1",
                CubeListBuilder.create().texOffs(14, 60).addBox(-0.5F, 0.0F, 3.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.02F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Sobjaw.addOrReplaceChild("cube_Sobjaw_2",
                CubeListBuilder.create().texOffs(14, 66).addBox(-1.0F, -3.0F, 5.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Sobjaw.addOrReplaceChild("cube_Sobjaw_3",
                CubeListBuilder.create().texOffs(40, 68).addBox(-1.0F, 1.0F, 7.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Jaw = bone_Head.addOrReplaceChild("Jaw", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-0.5F, 0.0F, 5.0F, 0.0F, 0.0F, 0.0F));
        bone_Jaw.addOrReplaceChild("cube_Jaw_0",
                CubeListBuilder.create().texOffs(40, 59).addBox(-1.0F, 0.0F, 0.0F, 3.0F, 1.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Jaw.addOrReplaceChild("cube_Jaw_1",
                CubeListBuilder.create().texOffs(30, 66).addBox(0.5F, 1.0F, -3.0F, 0.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Jaw.addOrReplaceChild("cube_Jaw_2",
                CubeListBuilder.create().texOffs(66, 26).addBox(-1.0F, 1.0F, 5.0F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Arnes = bone_Body.addOrReplaceChild("Arnes", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Arnes.addOrReplaceChild("cube_Arnes_0",
                CubeListBuilder.create().texOffs(58, 45).addBox(-5.0F, 0.0F, -4.0F, 10.0F, 0.0F, 4.0F, new CubeDeformation(0.03F)),
                PartPose.offsetAndRotation(0.0F, -19.0F, -1.0F, -0.8726646259971648F, 0.0F, 0.0F));
        bone_Arnes.addOrReplaceChild("cube_Arnes_1",
                CubeListBuilder.create().texOffs(0, 48).addBox(-4.0F, -17.0F, -9.0F, 8.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Arnes.addOrReplaceChild("cube_Arnes_2",
                CubeListBuilder.create().texOffs(0, 29).addBox(-5.0F, -19.0F, -5.0F, 10.0F, 9.0F, 10.0F, new CubeDeformation(0.03F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Wing2 = bone_Body.addOrReplaceChild("Wing2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(4.5F, -11.0F, -2.0F, 0.0F, 0.0F, 0.39269908169872414F));
        bone_Wing2.addOrReplaceChild("cube_Wing2_0",
                CubeListBuilder.create().texOffs(24, 48).mirror().addBox(0.5F, 0.0F, -3.0F, 0.0F, 10.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Wing2.addOrReplaceChild("cube_Wing2_1",
                CubeListBuilder.create().texOffs(52, 68).mirror().addBox(-0.5F, 0.0F, -1.0F, 1.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Wing2.addOrReplaceChild("cube_Wing2_2",
                CubeListBuilder.create().texOffs(62, 66).mirror().addBox(-0.5F, 2.0F, 2.0F, 1.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Wing2.addOrReplaceChild("cube_Wing2_3",
                CubeListBuilder.create().texOffs(58, 68).mirror().addBox(-0.5F, 2.0F, 1.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition createBabyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition bone_Root = root.addOrReplaceChild("Root", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Body = bone_Root.addOrReplaceChild("Body", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -2.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Body.addOrReplaceChild("cube_Body_0",
                CubeListBuilder.create().texOffs(0, 9).addBox(-2.0F, -3.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Body.addOrReplaceChild("cube_Body_1",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -6.0F, -2.0F, 4.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Body.addOrReplaceChild("cube_Body_2",
                CubeListBuilder.create().texOffs(16, 9).addBox(-2.0F, -6.0F, 4.0F, 4.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Body.addOrReplaceChild("cube_Body_3",
                CubeListBuilder.create().texOffs(0, 16).addBox(0.0F, -2.0F, -3.0F, 0.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-2.0F, -4.0F, -1.0F, 0.0F, -0.08726646259971647F, 0.0F));
        bone_Body.addOrReplaceChild("cube_Body_4",
                CubeListBuilder.create().texOffs(0, 16).mirror().addBox(0.0F, -2.0F, -3.0F, 0.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(2.0F, -4.0F, -1.0F, 0.0F, 0.08726646259971647F, 0.0F));
        PartDefinition bone_Wing1 = bone_Body.addOrReplaceChild("Wing1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.0F, -1.0F, 0.5F, 0.0F, 0.0F, -0.7417649320975901F));
        bone_Wing1.addOrReplaceChild("cube_Wing1_0",
                CubeListBuilder.create().texOffs(20, 2).addBox(0.0F, 0.0F, -0.5F, 1.0F, 0.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Wing2 = bone_Body.addOrReplaceChild("Wing2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.0F, -1.0F, 0.5F, 0.0F, 0.0F, 0.7417649320975901F));
        bone_Wing2.addOrReplaceChild("cube_Wing2_0",
                CubeListBuilder.create().texOffs(20, 3).addBox(-1.0F, 0.0F, -0.5F, 1.0F, 0.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Tail1 = bone_Body.addOrReplaceChild("Tail1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -1.0F, -2.0F, 0.0F, 0.0F, 0.0F));
        bone_Tail1.addOrReplaceChild("cube_Tail1_0",
                CubeListBuilder.create().texOffs(20, 0).addBox(-1.0F, 0.0F, -2.0F, 2.0F, 0.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Eyes = bone_Body.addOrReplaceChild("Eyes", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -4.0F, -0.5F, 0.0F, 0.0F, 0.0F));
        bone_Eyes.addOrReplaceChild("cube_Eyes_0",
                CubeListBuilder.create().texOffs(12, 16).addBox(-2.0F, -1.0F, -0.5F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.03F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Leg1 = bone_Root.addOrReplaceChild("Leg1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.5F, -3.0F, -0.5F, 0.0F, 0.1308996938995747F, 0.0F));
        bone_Leg1.addOrReplaceChild("cube_Leg1_0",
                CubeListBuilder.create().texOffs(20, 4).addBox(-0.5F, 0.8999999999999999F, 0.0F, 1.0F, 2.0F, 0.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Leg1.addOrReplaceChild("cube_Leg1_1",
                CubeListBuilder.create().texOffs(16, 14).addBox(-1.5F, 2.9F, 0.0F, 3.0F, 0.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone_Leg2 = bone_Root.addOrReplaceChild("Leg2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.5F, -3.0F, -0.5F, 0.0F, -0.1308996938995747F, 0.0F));
        bone_Leg2.addOrReplaceChild("cube_Leg2_0",
                CubeListBuilder.create().texOffs(20, 6).addBox(-0.5F, 0.8999999999999999F, 0.0F, 1.0F, 2.0F, 0.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone_Leg2.addOrReplaceChild("cube_Leg2_1",
                CubeListBuilder.create().texOffs(12, 18).addBox(-1.5F, 2.9F, 0.0F, 3.0F, 0.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 32, 32);
    }

    private static Key key(float time, float x, float y, float z, boolean catmullRom) {
        return new Key(time, x, y, z, catmullRom);
    }

    private static Track track(String bone, String channel, Key... keys) {
        return new Track(bone, channel, keys);
    }

    private static Map<String, Animation> buildAnimations() {
        Map<String, Animation> map = new HashMap<>();
        add_idle(map);
        add_walk(map);
        add_swim(map);
        add_jump(map);
        add_slide(map);
        add_land(map);
        add_roar(map);
        add_sleep(map);
        add_eat(map);
        add_attack(map);
        add_baby_idle(map);
        add_baby_walk(map);
        add_baby_run(map);
        add_baby_eat(map);
        add_baby_sleep(map);
        add_baby_slide(map);
        add_sit(map);
        add_baby_sit(map);
        add_dive(map);
        add_baby_swim(map);
        return Map.copyOf(map);
    }

    private static void add_idle(Map<String, Animation> map) {
        map.put("idle", new Animation(1.4583F, true, new Track[]{
                track("Body", "rotation", key(0.0F, 7.5F, 0.0F, 0.0F, true), key(0.7639F, 5.0F, 0.0F, 0.0F, true), key(1.4583F, 7.5F, 0.0F, 0.0F, true)),
                track("Tail1", "rotation", key(0.0F, -5.2615F, -14.8687F, 2.0031F, true), key(0.75F, -7.7614F, 14.8687F, -2.0032F, true), key(1.4583F, -5.2615F, -14.8687F, 2.0031F, true)),
                track("Tail1", "position", key(0.0F, 0.0F, 0.0F, 0.0F, false), key(1.4583F, 0.0F, 0.0F, 0.0F, false)),
                track("tail2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.4167F, 3.5F, 0.0F, 0.0F, true), key(0.7639F, 0.0F, 0.0F, 0.0F, true), key(1.1111F, -3.5F, 0.0F, 0.0F, true), key(1.4583F, 0.0F, 0.0F, 0.0F, true)),
                track("arm1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.4167F, -2.0F, 0.0F, 0.0F, true), key(1.1111F, 5.0F, 0.0F, 0.0F, true), key(1.4583F, 0.0F, 0.0F, 0.0F, true)),
                track("arm1", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.7639F, 0.0F, -0.5F, 0.0F, true), key(1.4583F, 0.0F, 0.0F, 0.0F, true)),
                track("arm2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.4167F, -2.0F, 0.0F, 0.0F, true), key(1.1111F, 5.0F, 0.0F, 0.0F, true), key(1.4583F, 0.0F, 0.0F, 0.0F, true)),
                track("arm2", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.7639F, 0.0F, -0.5F, 0.0F, true), key(1.4583F, 0.0F, 0.0F, 0.0F, true)),
                track("Neck", "rotation", key(0.0F, -7.5F, 0.0F, 0.0F, true), key(0.7639F, -0.0288F, 0.6551F, 0.1158F, true), key(1.4583F, -7.5F, 0.0F, 0.0F, true)),
                track("Head", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.4167F, -1.0F, 0.0F, 0.0F, true), key(0.7639F, 0.0F, 0.0F, 0.0F, true), key(1.1111F, 3.97F, 0.0F, 0.0F, true), key(1.4583F, 0.0F, 0.0F, 0.0F, true)),
                track("Eyes", "scale", key(0.6944F, 1.0F, 1.0F, 1.0F, true), key(0.7639F, 1.0F, 0.0F, 1.0F, true), key(0.9028F, 1.0F, 1.0F, 1.0F, true)),
                track("Jaw", "rotation", key(0.0F, 15.0F, 0.0F, 0.0F, true), key(0.625F, 1.0F, 0.0F, 0.0F, true), key(1.4583F, 15.0F, 0.0F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.7639F, 0.0F, 0.0F, 2.5F, true), key(1.4583F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.7639F, 0.0F, 0.0F, -5.0F, true), key(1.4583F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_walk(Map<String, Animation> map) {
        map.put("walk", new Animation(1.0F, true, new Track[]{
                track("Neck", "rotation", key(0.0F, 0.0F, -7.5F, -5.0F, true), key(0.25F, -2.5F, 10.0F, -12.5F, true), key(0.5F, 0.0F, 7.5F, 5.0F, true), key(0.75F, -4.9633F, -10.0433F, 12.1493F, true), key(1.0F, 0.0F, -7.5F, -5.0F, true)),
                track("Head", "rotation", key(0.0F, 0.0F, 7.5F, 5.0F, true), key(0.25F, 6.5826F, -15.5031F, 4.7728F, true), key(0.5F, 0.0F, -7.5F, -5.0F, true), key(0.75F, 8.694F, 13.0513F, -6.9976F, true), key(1.0F, 0.2674F, 7.1619F, 4.9969F, true)),
                track("Eyes", "scale", key(0.0F, 1.0F, 1.0F, 1.0F, true), key(0.0833F, 1.0F, 0.0222F, 1.0F, true), key(0.1667F, 1.0F, 0.7F, 1.0F, true), key(0.5F, 1.0F, 1.0F, 1.0F, true), key(0.75F, 1.0F, 0.7F, 1.0F, true), key(1.0F, 1.0F, 1.0F, 1.0F, true)),
                track("Tail1", "rotation", key(0.0F, 0.0F, 15.0F, 0.0F, true), key(0.25F, 0.0F, 0.0F, -17.5F, true), key(0.5F, 0.0F, -15.0F, 0.0F, true), key(0.75F, 0.0F, 0.0F, 19.69F, true), key(1.0F, 0.0F, 15.0F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 0.0F, 0.0F, -20.0F, true), key(0.5F, 0.0F, 0.0F, 0.0F, true), key(0.75F, -0.7747F, 0.6498F, -17.4011F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Leg1", "position", key(0.0F, 0.0F, 0.3F, -1.5F, false), key(0.5F, 0.0F, 0.3F, 1.5F, false), key(0.75F, 0.0F, 2.4F, 0.0F, false), key(1.0F, 0.0F, 0.3F, -1.5F, false)),
                track("Leg1", "rotation", key(0.0F, 0.0F, 8.0F, 0.0F, false), key(0.5F, 0.0F, 8.0F, 0.0F, false), key(0.75F, -10.0F, 8.0F, 0.0F, false), key(1.0F, 0.0F, 8.0F, 0.0F, false)),
                track("Leg2", "position", key(0.0F, 0.0F, 0.3F, 1.5F, false), key(0.25F, 0.0F, 2.4F, 0.0F, false), key(0.5F, 0.0F, 0.3F, -1.5F, false), key(1.0F, 0.0F, 0.3F, 1.5F, false)),
                track("Leg2", "rotation", key(0.0F, 0.0F, -8.0F, 0.0F, false), key(0.25F, -10.0F, -8.0F, 0.0F, false), key(0.5F, 0.0F, -8.0F, 0.0F, false), key(1.0F, 0.0F, -8.0F, 0.0F, false)),
                track("Body", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 0.0F, 7.5F, 7.5F, true), key(0.5F, 0.0F, 0.0F, 0.0F, true), key(0.75F, 0.0F, -5.0F, -7.5F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Body", "position", key(0.0F, 0.0F, 0.0F, 0.0F, false), key(0.3333F, 0.0F, 1.0F, 0.0F, false), key(0.5F, 0.0F, 0.0F, 0.0F, false), key(0.8333F, 0.0F, 1.0F, 0.0F, false), key(1.0F, 0.0F, 0.0F, 0.0F, false)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 0.0F, 0.0F, 15.0F, true), key(0.5F, 0.0F, 0.0F, 0.0F, true), key(0.75F, 0.0F, 0.0F, 18.89F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_swim(Map<String, Animation> map) {
        map.put("swim", new Animation(1.2658F, true, new Track[]{
                track("Root", "rotation", key(0.0F, 90.0F, 0.0F, 0.0F, true), key(0.1582F, 85.0F, 0.0F, 0.0F, true), key(0.3165F, 90.0F, 0.0F, 0.0F, true), key(0.4747F, 95.625F, 0.0F, 0.0F, true), key(0.6329F, 90.0F, 0.0F, 0.0F, true), key(0.7911F, 85.0F, 0.0F, 0.0F, true), key(0.9494F, 90.0F, 0.0F, 0.0F, true), key(1.1076F, 95.625F, 0.0F, 0.0F, true), key(1.2658F, 90.0F, 0.0F, 0.0F, true)),
                track("Root", "position", key(0.0F, 0.0F, -2.0F, 0.0F, true), key(0.3165F, 0.0F, 0.0F, -1.0F, true), key(0.6329F, 0.0F, -2.0F, -1.0F, true), key(0.9494F, 0.0F, 0.0F, 0.0F, true), key(1.2658F, 0.0F, -2.0F, 0.0F, true)),
                track("Neck", "rotation", key(0.0F, -5.0F, 0.0F, 0.0F, true), key(0.1582F, 7.5F, 0.0F, -2.121F, true), key(0.3165F, 5.0F, 0.0F, -3.0F, true), key(0.4747F, -5.0F, 0.0F, -2.121F, true), key(0.6329F, -5.0F, 0.0F, 0.0F, true), key(0.7911F, 5.0F, 0.0F, 2.121F, true), key(0.9494F, 5.0F, 0.0F, 3.0F, true), key(1.1076F, -5.0F, 0.0F, 2.121F, true), key(1.2658F, -5.0F, 0.0F, 0.0F, true)),
                track("Neck", "position", key(0.0F, 0.0F, 3.0F, 3.0F, true), key(0.3165F, 0.0F, 3.0F, 3.0F, true), key(0.6329F, 0.0F, 3.0F, 3.0F, true), key(0.9494F, 0.0F, 3.0F, 3.0F, true), key(1.2658F, 0.0F, 3.0F, 3.0F, true)),
                track("Head", "rotation", key(0.0F, -95.0F, 0.0F, 0.0F, true), key(0.3165F, -82.5F, 0.0F, 0.0F, true), key(0.6329F, -95.0F, 0.0F, 0.0F, true), key(0.9494F, -82.5F, 0.0F, 0.0F, true), key(1.2658F, -94.9708F, -0.2399F, -0.473F, true)),
                track("Head", "position", key(0.0F, 0.0F, -1.0F, 0.0F, false)),
                track("Tail1", "rotation", key(0.0F, -72.5F, 0.0F, -7.0F, true), key(0.3165F, -107.5F, 0.0F, 0.002F, true), key(0.6329F, -72.5F, 0.0F, 7.0F, true), key(0.9494F, -107.5F, 0.0F, -0.002F, true), key(1.2658F, -72.5F, 0.0F, -7.0F, true)),
                track("Tail1", "position", key(0.0F, 0.0F, 0.0F, -1.0F, false)),
                track("Wing1", "rotation", key(0.0F, 13.5787F, 11.1449F, 28.831F, true), key(0.3165F, -20.9409F, 8.421F, -1.5589F, true), key(0.6329F, 11.175F, 10.0702F, 25.9877F, true), key(0.9494F, -20.9409F, 8.421F, -1.5589F, true), key(1.2658F, 13.5787F, 11.145F, 28.831F, true)),
                track("Leg1", "rotation", key(0.0F, 184.5396F, -37.3628F, -74.1638F, true), key(0.3165F, 184.7592F, -51.7595F, -107.0846F, true), key(0.6329F, 184.5396F, -37.3628F, -74.1638F, true), key(0.9494F, 182.8392F, -51.2199F, -116.4177F, true), key(1.2658F, 184.5396F, -37.3628F, -74.1638F, true)),
                track("Leg1", "position", key(0.0F, 1.0F, -1.0F, 1.0F, false)),
                track("Leg2", "rotation", key(0.0F, 5.7314F, -52.5428F, 69.4461F, true), key(0.3165F, 6.3818F, -38.6979F, 114.3269F, true), key(0.6329F, 5.7314F, -52.5428F, 69.4461F, true), key(0.9494F, 6.3816F, -38.6979F, 114.3269F, true), key(1.2658F, 5.7314F, -52.5428F, 69.4461F, true)),
                track("Leg2", "position", key(0.0F, -1.0F, -1.0F, 0.0F, false)),
                track("Wing2", "rotation", key(0.0F, 15.4119F, -6.2007F, -20.9356F, true), key(0.3165F, -16.2408F, -6.6079F, 0.9438F, true), key(0.6329F, 15.6236F, -6.0643F, -19.8441F, true), key(0.9494F, -13.9042F, -5.6842F, 0.6936F, true), key(1.2658F, 15.6236F, -6.0643F, -19.8441F, true)),
                track("Body", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.3165F, 0.0F, 0.0F, 3.0F, true), key(0.6329F, 0.0F, 0.0F, 0.0F, true), key(0.9494F, 0.0F, 0.0F, -3.0F, true), key(1.2658F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_jump(Map<String, Animation> map) {
        map.put("jump", new Animation(1.0F, false, new Track[]{
                track("Root", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.5F, 103.3333F, 0.0F, 0.0F, true), key(1.0F, 90.0F, 0.0F, 0.0F, true)),
                track("Root", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 0.0F, 6.5F, 0.0F, true), key(1.0F, 0.0F, -5.0F, 0.0F, true)),
                track("Neck", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.2917F, 42.5F, 0.0F, 0.0F, true), key(0.75F, -10.3547F, 0.0F, 0.0F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Neck", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.5F, 0.0F, 1.0F, 4.0F, true), key(0.75F, 0.0F, 3.0F, 3.0F, true)),
                track("Head", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, -45.3125F, 0.0F, 0.0F, true), key(0.5F, -120.0F, 0.0F, 0.0F, true), key(0.7083F, -97.5F, 0.0F, 0.0F, true), key(1.0F, -90.0F, 0.0F, 0.0F, true)),
                track("Head", "position", key(0.0F, 0.0F, 0.0F, 0.0F, false), key(0.5F, 0.0F, 0.0F, -1.0F, false), key(0.7083F, 0.0F, 0.0F, -1.0F, false)),
                track("Tail1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, -125.0F, 0.0F, 0.0F, true), key(0.625F, -52.5F, 0.0F, 0.0F, true), key(1.0F, -90.0F, 0.0F, 0.0F, true)),
                track("Tail1", "position", key(0.0F, 0.0F, 0.0F, 0.0F, false), key(1.0F, 0.0F, 0.0F, -2.0F, false)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.5F, 8.0171F, 8.2114F, 41.7654F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Leg1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 14.7004F, -9.5429F, -25.9132F, true), key(0.5F, 49.1229F, 0.2112F, -31.6106F, true), key(0.75F, 105.5546F, 7.1546F, -24.0325F, true), key(1.0F, 85.0804F, -2.2678F, -24.9177F, true)),
                track("Leg2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 17.6091F, -9.3486F, 28.6358F, true), key(0.5F, 48.82F, -2.4677F, 31.9776F, true), key(0.75F, 108.2562F, -11.509F, 17.6166F, true), key(1.0F, 85.0804F, -2.2678F, 22.5823F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.5F, 7.6685F, -7.4249F, -46.8547F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_slide(Map<String, Animation> map) {
        map.put("slide", new Animation(0.6579F, true, new Track[]{
                track("Root", "rotation", key(0.0F, 90.0F, 0.0F, 0.0F, true)),
                track("Root", "position", key(0.0F, 0.0F, -5.0F, 0.0F, true), key(0.3289F, 0.0F, -5.0F, 1.0F, true), key(0.6579F, 0.0F, -5.0F, 0.0F, true)),
                track("Neck", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.3289F, -2.5F, 0.0F, 0.0F, true), key(0.6579F, 0.0F, 0.0F, 0.0F, true)),
                track("Neck", "position", key(0.0F, 0.0F, 3.0F, 3.0F, true), key(0.1645F, 0.0F, 2.0F, 3.0F, true), key(0.4934F, 0.0F, 3.0F, 3.0F, true), key(0.6579F, 0.0F, 3.0F, 3.0F, true)),
                track("Head", "rotation", key(0.0F, -90.0F, 0.0F, 0.0F, true), key(0.3289F, -85.0228F, 0.4024F, -0.238F, true), key(0.6579F, -90.0F, 0.0F, 0.0F, true)),
                track("Head", "position", key(0.0F, 0.0F, 0.0F, -1.0F, false)),
                track("Tail1", "rotation", key(0.0F, -135.0F, 0.0F, 0.0F, true), key(0.1645F, -142.5F, 0.0F, 0.0F, true), key(0.3289F, -135.0F, 0.0F, 0.0F, true), key(0.4934F, -126.5625F, 0.0F, 0.0F, true), key(0.6579F, -135.0F, 0.0F, 0.0F, true)),
                track("Tail1", "position", key(0.0F, 0.0F, 0.0F, -2.0F, false)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.2193F, 0.0F, 0.0F, 10.0F, true), key(0.4934F, 0.0F, 0.0F, -14.3359F, true), key(0.6579F, 0.0F, 0.0F, 0.0F, true)),
                track("Leg1", "rotation", key(0.0F, 85.0804F, -2.2678F, -24.9177F, true)),
                track("Leg2", "rotation", key(0.0F, 85.0804F, -2.2678F, 22.5823F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.2193F, 0.0F, 0.0F, -10.0F, true), key(0.4934F, 0.0F, 0.0F, 11.8359F, true), key(0.6579F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_land(Map<String, Animation> map) {
        map.put("land", new Animation(0.5515F, false, new Track[]{
                track("Root", "rotation", key(0.0F, 90.0F, 0.0F, 0.0F, true), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Root", "position", key(0.0F, 0.0F, -5.0F, 0.0F, true), key(0.2757F, 0.0F, 6.5F, 0.0F, true), key(0.4289F, 0.0F, 8.19F, 0.0F, true), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Neck", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.2757F, 40.0F, 0.0F, 0.0F, true), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Neck", "position", key(0.0F, 0.0F, 3.0F, 3.0F, true), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Head", "rotation", key(0.0F, -90.0F, 0.0F, 0.0F, true), key(0.2757F, -17.5F, 0.0F, 0.0F, true), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Head", "position", key(0.0F, 0.0F, 0.0F, -1.0F, false), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Tail1", "rotation", key(0.0F, -90.0F, 0.0F, 0.0F, true), key(0.1838F, -110.8333F, 0.0F, 0.0F, true), key(0.3676F, 7.7083F, 0.0F, 0.0F, true), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Tail1", "position", key(0.0F, 0.0F, 0.0F, -2.0F, false), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.1838F, -1.3902F, -4.2629F, -8.8891F, true), key(0.3676F, 33.163F, 15.4851F, 85.7179F, true), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing1", "position", key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Leg1", "rotation", key(0.0F, 85.0804F, -2.2678F, -24.9177F, true), key(0.4596F, -37.5586F, -5.1532F, 15.4756F, true), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Leg1", "position", key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Leg2", "rotation", key(0.0F, 85.0804F, -2.2678F, 22.5823F, true), key(0.4596F, -38.8838F, -2.6811F, -22.6165F, true), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Leg2", "position", key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Body", "rotation", key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Body", "position", key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.1838F, -1.3902F, 4.2629F, 8.8891F, true), key(0.3676F, 33.1627F, -15.485F, -85.7181F, true), key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing2", "position", key(0.5515F, 0.0F, 0.0F, 0.0F, true)),
                track("Arnes", "rotation", key(0.5515F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_roar(Map<String, Animation> map) {
        map.put("roar", new Animation(1.25F, false, new Track[]{
                track("Jaw", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 3.0F, 0.0F, 0.0F, true), key(0.2917F, 3.0F, 0.0F, 0.0F, true), key(0.3333F, 45.0F, 0.0F, 0.0F, true), key(0.375F, 48.2F, 0.0F, 0.0F, true), key(0.4167F, 45.0F, 0.0F, 0.0F, true), key(0.4583F, 48.2F, 0.0F, 0.0F, true), key(0.5F, 45.0F, 0.0F, 0.0F, true), key(0.5417F, 48.2F, 0.0F, 0.0F, true), key(0.5833F, 45.0F, 0.0F, 0.0F, true), key(0.625F, 48.2F, 0.0F, 0.0F, true), key(0.6667F, 45.0F, 0.0F, 0.0F, true), key(0.7083F, 48.2F, 0.0F, 0.0F, true), key(0.75F, 45.0F, 0.0F, 0.0F, true), key(0.7917F, 48.2F, 0.0F, 0.0F, true), key(0.8333F, 45.0F, 0.0F, 0.0F, true), key(0.875F, 48.2F, 0.0F, 0.0F, true), key(0.9167F, 45.0F, 0.0F, 0.0F, true), key(0.9583F, 48.2F, 0.0F, 0.0F, true), key(1.0F, 45.0F, 0.0F, 0.0F, true), key(1.0417F, 48.2F, 0.0F, 0.0F, true), key(1.1667F, 0.0F, 0.0F, 0.0F, true)),
                track("Body", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, -10.0F, 0.0F, 0.0F, true), key(0.5F, 5.5F, 0.0F, 0.0F, true), key(0.75F, 9.03F, 0.0F, 0.0F, true), key(1.0F, 2.5F, 0.0F, 0.0F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("Body", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 0.0F, 0.0F, 1.0F, true), key(0.3333F, 0.0F, 0.0F, -0.7F, true), key(0.625F, 0.0F, 0.0F, -1.49F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Tail1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 25.5F, 0.0F, 0.0F, true), key(0.5F, -17.5F, 0.0F, 0.0F, true), key(0.75F, -9.5F, 0.0F, 0.0F, true), key(0.9583F, -3.5F, 0.0F, 0.0F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("tail2", "rotation", key(0.0F, 2.5F, 0.0F, 0.0F, false), key(0.2917F, -5.0F, 0.0F, 0.0F, false), key(0.625F, 0.0F, 0.0F, 0.0F, false), key(0.9167F, 10.0F, 0.0F, 0.0F, false), key(1.25F, 0.0F, 0.0F, 0.0F, false)),
                track("arm1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.125F, 10.0F, 0.0F, 0.0F, true), key(0.25F, -6.25F, 0.0F, 0.0F, true), key(0.5F, 7.44F, 0.0F, 0.0F, true), key(0.75F, 22.31F, 0.0F, 0.0F, true), key(1.0F, 7.44F, 0.0F, 0.0F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("arm2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.125F, 10.0F, 0.0F, 0.0F, true), key(0.25F, -6.25F, 0.0F, 0.0F, true), key(0.5F, 7.44F, 0.0F, 0.0F, true), key(0.75F, 22.31F, 0.0F, 0.0F, true), key(1.0F, 7.44F, 0.0F, 0.0F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("Neck", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.2917F, -17.5F, 0.0F, 0.0F, true), key(0.625F, 0.7539F, 0.0F, 0.0F, true), key(1.0F, 30.0F, 0.0F, 0.0F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("Neck", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.125F, 0.0F, 0.0F, 0.6F, true), key(0.2917F, 0.0F, -0.6F, -0.3F, true), key(1.0F, 0.0F, -0.6F, -0.3F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("Head", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.125F, 20.0F, 0.0F, 0.0F, true), key(0.2917F, 27.5F, 0.0F, 0.0F, true), key(0.5F, -63.0F, 0.0F, 0.0F, true), key(0.6667F, -64.3648F, 0.88303F, 0.70829F, true), key(0.7917F, -42.8648F, 0.88303F, 0.70829F, true), key(1.0833F, -17.21365F, 0.44152F, 0.35414F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("crests3", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.125F, 80.07074F, 20.29348F, 63.21865F, true), key(0.2083F, 82.66999F, 26.91782F, 76.00631F, true), key(0.2917F, 86.0F, 23.0F, 90.0F, true), key(0.375F, 80.96247F, 25.97811F, 67.694F, true), key(0.4583F, 86.0F, 23.0F, 81.0F, true), key(0.5417F, 80.96247F, 25.97811F, 67.694F, true), key(0.625F, 86.0F, 23.0F, 81.0F, true), key(0.7083F, 80.96247F, 25.97811F, 67.694F, true), key(0.7917F, 86.0F, 23.0F, 81.0F, true), key(0.875F, 80.96247F, 25.97811F, 67.694F, true), key(0.9583F, 85.88595F, 22.13991F, 79.19476F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("crests3", "scale", key(0.0F, 0.04F, 0.04F, 0.04F, true), key(0.125F, 1.0F, 1.0F, 1.0F, true), key(0.2083F, 1.1F, 1.1F, 1.1F, true), key(0.2917F, 1.0F, 1.0F, 1.0F, true), key(0.375F, 1.1F, 1.1F, 1.1F, true), key(0.4583F, 1.0F, 1.0F, 1.0F, true), key(0.5417F, 1.1F, 1.1F, 1.1F, true), key(0.625F, 1.0F, 1.0F, 1.0F, true), key(0.7083F, 1.1F, 1.1F, 1.1F, true), key(0.7917F, 1.0F, 1.0F, 1.0F, true), key(0.875F, 1.1F, 1.1F, 1.1F, true), key(1.0833F, 1.0F, 1.0F, 1.0F, true), key(1.25F, 0.04F, 0.04F, 0.04F, true)),
                track("crests1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.125F, 80.07074F, -20.29348F, -63.21865F, true), key(0.2083F, 84.66999F, -26.91782F, -76.00631F, true), key(0.2917F, 86.0F, -23.0F, -90.0F, true), key(0.375F, 80.96247F, -25.97811F, -67.694F, true), key(0.4583F, 86.0F, -23.0F, -81.0F, true), key(0.5417F, 80.96247F, -25.97811F, -67.694F, true), key(0.625F, 86.0F, -23.0F, -81.0F, true), key(0.7083F, 80.96247F, -25.97811F, -67.694F, true), key(0.7917F, 86.0F, -23.0F, -81.0F, true), key(0.875F, 80.96247F, -25.97811F, -67.694F, true), key(0.9583F, 85.88595F, -22.13991F, -79.19476F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("crests1", "scale", key(0.0F, 0.04F, 0.04F, 0.04F, true), key(0.125F, 1.0F, 1.0F, 1.0F, true), key(0.2083F, 1.1F, 1.1F, 1.1F, true), key(0.2917F, 1.0F, 1.0F, 1.0F, true), key(0.375F, 1.1F, 1.1F, 1.1F, true), key(0.4583F, 1.0F, 1.0F, 1.0F, true), key(0.5417F, 1.1F, 1.1F, 1.1F, true), key(0.625F, 1.0F, 1.0F, 1.0F, true), key(0.7083F, 1.1F, 1.1F, 1.1F, true), key(0.7917F, 1.0F, 1.0F, 1.0F, true), key(0.875F, 1.1F, 1.1F, 1.1F, true), key(1.0833F, 1.0F, 1.0F, 1.0F, true), key(1.25F, 0.04F, 0.04F, 0.04F, true)),
                track("Eyes", "scale", key(0.0F, 1.0F, 1.0F, 1.0F, false), key(0.25F, 1.0F, 0.4F, 1.0F, false), key(0.3333F, 1.0F, 1.26F, 1.0F, false), key(0.375F, 1.0F, 1.0F, 1.0F, false), key(0.9167F, 1.0F, 0.5F, 1.0F, false), key(0.9583F, 1.0F, 0.0F, 1.0F, false), key(1.0417F, 1.0F, 1.0F, 1.0F, false)),
                track("crests2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, -192.5F, 0.0F, 0.0F, true), key(0.875F, -192.5F, 0.0F, 0.0F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("crest4", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, -192.5F, 0.0F, 0.0F, true), key(0.875F, -192.5F, 0.0F, 0.0F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_sleep(Map<String, Animation> map) {
        map.put("sleep", new Animation(2.2787F, true, new Track[]{
                track("Body", "rotation", key(0.0F, 7.5F, 0.0F, 0.0F, true), key(1.1936F, 5.0F, 0.0F, 0.0F, true), key(2.2786F, 7.5F, 0.0F, 0.0F, true)),
                track("Tail1", "rotation", key(0.0F, -5.2615F, -14.8687F, 2.0031F, true), key(1.1719F, -7.7614F, 14.8687F, -2.0032F, true), key(2.2786F, -5.2615F, -14.8687F, 2.0031F, true)),
                track("Tail1", "position", key(0.0F, 0.0F, 0.0F, 0.0F, false), key(2.2786F, 0.0F, 0.0F, 0.0F, false)),
                track("tail2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.651F, 3.5F, 0.0F, 0.0F, true), key(1.1936F, 0.0F, 0.0F, 0.0F, true), key(1.7361F, -3.5F, 0.0F, 0.0F, true), key(2.2786F, 0.0F, 0.0F, 0.0F, true)),
                track("arm1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.651F, -2.0F, 0.0F, 0.0F, true), key(1.7361F, 5.0F, 0.0F, 0.0F, true), key(2.2786F, 0.0F, 0.0F, 0.0F, true)),
                track("arm1", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(1.1936F, 0.0F, -0.5F, 0.0F, true), key(2.2786F, 0.0F, 0.0F, 0.0F, true)),
                track("arm2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.651F, -2.0F, 0.0F, 0.0F, true), key(1.7361F, 5.0F, 0.0F, 0.0F, true), key(2.2786F, 0.0F, 0.0F, 0.0F, true)),
                track("arm2", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(1.1936F, 0.0F, -0.5F, 0.0F, true), key(2.2786F, 0.0F, 0.0F, 0.0F, true)),
                track("Neck", "rotation", key(0.0F, -35.0F, 0.0F, 0.0F, true), key(1.1936F, -30.0F, 0.0F, 0.0F, true), key(2.2786F, -35.0F, 0.0F, 0.0F, true)),
                track("Head", "rotation", key(0.0F, 32.5F, 0.0F, 0.0F, true), key(0.651F, 33.8875F, -2.9755F, -1.2993F, true), key(1.1936F, 32.5F, 0.0F, 0.0F, true), key(1.7361F, 33.8875F, -2.9755F, -1.2993F, true), key(2.2786F, 32.5F, 0.0F, 0.0F, true)),
                track("Eyes", "scale", key(0.0F, 1.0F, 0.0F, 1.0F, true)),
                track("Jaw", "rotation", key(0.0F, 1.0F, 0.0F, 0.0F, true), key(0.9766F, 15.0F, 0.0F, 0.0F, true), key(2.2786F, 1.0F, 0.0F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(1.1936F, 0.0F, 0.0F, 2.5F, true), key(2.2786F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(1.1936F, 0.0F, 0.0F, -5.0F, true), key(2.2786F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_eat(Map<String, Animation> map) {
        map.put("eat", new Animation(1.5417F, false, new Track[]{
                track("Body", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.1667F, 2.5F, 0.0F, 0.0F, true), key(0.7083F, 5.0F, 0.0F, 0.0F, true), key(1.0F, 1.57F, 0.0F, 0.0F, true), key(1.5417F, 0.0F, 0.0F, 0.0F, true)),
                track("Body", "position", key(0.7917F, 0.0F, 0.0F, 0.0F, false), key(1.0F, 0.0F, 0.5F, 0.4F, false), key(1.5417F, 0.0F, 0.0F, 0.0F, false)),
                track("Tail1", "rotation", key(0.75F, 0.0F, 0.0F, 0.0F, true), key(1.1667F, 19.6255F, -4.0803F, 1.6342F, true), key(1.5417F, 0.0F, 0.0F, 0.0F, true)),
                track("tail2", "rotation", key(0.75F, 0.0F, 0.0F, 0.0F, true), key(1.1667F, -10.0F, 0.0F, 0.0F, true), key(1.5417F, 0.0F, 0.0F, 0.0F, true)),
                track("arm1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, -8.12F, 0.0F, 0.0F, true), key(0.5F, 0.0F, 0.0F, 0.0F, true), key(0.75F, 10.0F, 0.0F, 0.0F, true), key(1.0F, 27.5F, 0.0F, 0.0F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("arm2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, -8.12F, 0.0F, 0.0F, true), key(0.5F, 0.0F, 0.0F, 0.0F, true), key(0.75F, 10.0F, 0.0F, 0.0F, true), key(1.0F, 27.5F, 0.0F, 0.0F, true), key(1.25F, 0.0F, 0.0F, 0.0F, true)),
                track("Neck", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.2083F, 39.0F, 0.0F, -5.0F, true), key(0.3333F, 10.5F, 0.0F, 0.0F, true), key(0.4583F, 39.0F, 0.0F, 5.0F, true), key(0.6667F, 15.5F, 0.0F, 0.0F, true), key(0.9167F, -6.53125F, 0.0F, -0.3125F, true), key(1.125F, -17.5F, 0.0F, 0.0F, true), key(1.375F, -10.0F, 0.0F, 0.0F, true), key(1.5417F, 0.0F, 0.0F, 0.0F, true)),
                track("Neck", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 0.0F, -0.3F, 0.6F, true), key(0.375F, 0.0F, 0.7F, 0.6F, true), key(0.5F, 0.0F, -0.3F, 0.6F, true), key(0.7083F, 0.0F, 0.7F, 0.6F, true), key(0.9583F, 0.0F, -0.9F, 0.0F, true), key(1.1667F, 0.0F, 0.6F, -0.8F, true), key(1.4167F, 0.0F, -1.2F, -0.5F, true), key(1.5417F, 0.0F, 0.0F, 0.0F, true)),
                track("Head", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.125F, -6.25F, 0.0F, 0.0F, true), key(0.25F, 24.5F, 0.0F, 0.0F, true), key(0.375F, 2.0F, 0.0F, 0.0F, true), key(0.5F, 24.5F, 0.0F, 0.0F, true), key(0.6667F, 24.5F, 0.0F, 0.0F, true), key(0.8333F, -20.5F, 0.0F, 0.0F, true), key(0.9583F, -37.0F, 0.0F, 0.0F, true), key(1.125F, -34.0F, 0.0F, 0.0F, true), key(1.2917F, -36.5F, 0.0F, 0.0F, true), key(1.4167F, -20.92F, 0.0F, 0.0F, true), key(1.5417F, 0.0F, 0.0F, 0.0F, true)),
                track("Head", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Eyes", "scale", key(0.0F, 1.0F, 1.0F, 1.0F, true), key(0.1667F, 1.0F, 0.0F, 1.3F, true), key(0.3333F, 1.0F, 1.0F, 1.0F, true), key(0.5F, 1.0F, 0.0F, 1.3F, true), key(0.7083F, 1.0F, 1.0F, 1.0F, true), key(1.0F, 1.0F, 1.0F, 1.0F, true), key(1.1667F, 1.0F, 0.7F, 1.0F, true), key(1.2917F, 1.0F, 1.0F, 1.0F, true), key(1.4167F, 1.0F, 0.7F, 1.0F, true), key(1.5417F, 1.0F, 1.0F, 1.0F, true)),
                track("Jaw", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.125F, 45.0F, 0.0F, 0.0F, true), key(0.25F, 0.0F, 0.0F, 0.0F, true), key(0.375F, 45.0F, 0.0F, 0.0F, true), key(0.5F, 0.0F, 0.0F, 0.0F, false), key(0.7083F, 0.0F, 0.0F, 0.0F, false), key(0.875F, 5.0F, 0.0F, 0.0F, true), key(1.0F, 24.84F, 0.0F, 0.0F, true), key(1.125F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_attack(Map<String, Animation> map) {
        map.put("attack", new Animation(0.8562F, false, new Track[]{
                track("Neck", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.3425F, -22.5F, 0.0F, 0.0F, true), key(0.5137F, 54.84F, 0.0F, 0.0F, true), key(0.8562F, 0.0F, 0.0F, 0.0F, true)),
                track("Head", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.1712F, 22.5F, 0.0F, 0.0F, true), key(0.3425F, -38.44F, 0.0F, 0.0F, true), key(0.5137F, -37.5F, 0.0F, 0.0F, true), key(0.6849F, -33.2198F, 3.6577F, -1.3796F, true), key(0.8562F, 0.0F, 0.0F, 0.0F, true)),
                track("Jaw", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.3425F, 47.5F, 0.0F, 0.0F, true), key(0.4566F, 71.72F, 0.0F, 0.0F, true), key(0.5708F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.1712F, 0.0F, 20.0F, 26.7188F, true), key(0.3425F, 0.0F, -20.0F, 47.5F, true), key(0.4566F, 0.0F, 0.0F, 0.0F, true), key(0.8562F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.1712F, 0.0F, -20.0F, -22.5F, true), key(0.3425F, 0.0F, 17.5F, -40.0F, true), key(0.4566F, 0.0F, 0.0F, 0.0F, true), key(0.8562F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_baby_idle(Map<String, Animation> map) {
        map.put("baby_idle", new Animation(4.0F, true, new Track[]{
                track("Body", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.5F, 0.0F, 0.0F, -2.5F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true), key(1.5F, 0.0F, 0.0F, 2.5F, true), key(2.0F, 0.0F, 0.0F, 0.0F, true), key(2.5F, 0.0F, 0.0F, -2.5F, true), key(3.0F, 0.0F, 0.0F, 0.0F, true), key(3.5F, 0.0F, 0.0F, 2.5F, true), key(4.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 4.35F, true), key(0.75F, 0.0F, 0.0F, -5.31F, true), key(1.75F, 0.0F, 0.0F, 5.0F, true), key(2.0F, 0.0F, 0.0F, 4.35F, true), key(2.75F, 0.0F, 0.0F, -5.31F, true), key(3.75F, 0.0F, 0.0F, 5.0F, true), key(4.0F, 0.0F, 0.0F, 4.35F, true)),
                track("Tail1", "rotation", key(0.0F, 0.0F, 5.0F, 0.0F, true), key(1.0F, 0.0F, -5.0F, 0.0F, true), key(2.0F, 0.0F, 5.0F, 0.0F, true), key(3.0F, 0.0F, -5.0F, 0.0F, true), key(4.0F, 0.0F, 5.0F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, 4.35F, true), key(0.75F, 0.0F, 0.0F, -5.31F, true), key(1.75F, 0.0F, 0.0F, 5.0F, true), key(2.0F, 0.0F, 0.0F, 4.35F, true), key(2.75F, 0.0F, 0.0F, -5.31F, true), key(3.75F, 0.0F, 0.0F, 5.0F, true), key(4.0F, 0.0F, 0.0F, 4.35F, true)),
                track("Eyes", "scale", key(0.0F, 1.0F, 1.0F, 1.0F, false), key(0.0833F, 1.0F, 0.0F, 1.0F, false), key(0.25F, 1.0F, 1.0F, 1.0F, false))
        }));
    }

    private static void add_baby_walk(Map<String, Animation> map) {
        map.put("baby_walk", new Animation(1.0F, true, new Track[]{
                track("Body", "rotation", key(0.0F, 0.0F, 0.0F, 5.0F, true), key(0.125F, 5.0F, 0.0F, 3.4375F, true), key(0.375F, -0.8333F, 0.0F, -3.2986F, true), key(0.5F, 0.0F, 0.0F, -5.0F, true), key(0.625F, 5.0F, 0.0F, -3.4375F, true), key(0.875F, -0.8333F, 0.0F, 3.2986F, true), key(1.0F, 0.0F, 0.0F, 5.0F, true)),
                track("Body", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 0.0F, 0.2F, 0.0F, true), key(0.5F, 0.0F, 0.0F, 0.0F, true), key(0.75F, 0.0F, 0.2F, 0.0F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 0.0F, 0.0F, 12.5F, true), key(0.5F, 0.0F, 0.0F, 0.0F, true), key(0.75F, 0.0F, 0.0F, -12.5F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Leg1", "rotation", key(0.0F, 20.0F, 0.0F, 0.0F, true), key(0.3333F, -30.83F, 0.0F, 0.0F, true), key(0.5F, -25.0F, 0.0F, 0.0F, true), key(1.0F, 20.0F, 0.0F, 0.0F, true)),
                track("Leg1", "position", key(0.0F, 0.0F, 0.659F, 0.5F, false), key(0.0833F, 0.0F, 0.617F, 0.333F, false), key(0.1667F, 0.0F, 0.833F, 0.167F, false), key(0.25F, 0.0F, 1.05F, 0.0F, false), key(0.3333F, 0.0F, 0.6F, -0.167F, false), key(0.4167F, 0.0F, 0.15F, -0.333F, false), key(0.5F, 0.0F, -0.122F, -0.5F, false), key(0.5833F, 0.0F, 0.016F, -0.333F, false), key(0.6667F, 0.0F, 0.106F, -0.167F, false), key(0.75F, 0.0F, 0.147F, 0.0F, false), key(0.8333F, 0.0F, 0.313F, 0.167F, false), key(0.9167F, 0.0F, 0.514F, 0.333F, false), key(1.0F, 0.0F, 0.659F, 0.5F, false)),
                track("Tail1", "rotation", key(0.0F, -7.5F, -7.5F, 0.0F, true), key(0.25F, 7.5F, 0.0F, 0.0F, true), key(0.5F, -7.5F, 7.5F, 0.0F, true), key(0.75F, 7.5F, 0.0F, 0.0F, true), key(1.0F, -7.5F, -7.5F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.25F, 0.0F, 0.0F, 12.5F, true), key(0.5F, 0.0F, 0.0F, 0.0F, true), key(0.75F, 0.0F, 0.0F, -12.5F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Leg2", "rotation", key(0.0F, -25.0F, 0.0F, 0.0F, true), key(0.5F, 20.0F, 0.0F, 0.0F, true), key(0.8333F, -30.83F, 0.0F, 0.0F, true), key(1.0F, -25.0F, 0.0F, 0.0F, true)),
                track("Leg2", "position", key(0.0F, 0.0F, -0.122F, -0.5F, false), key(0.0833F, 0.0F, 0.016F, -0.333F, false), key(0.1667F, 0.0F, 0.106F, -0.167F, false), key(0.25F, 0.0F, 0.147F, 0.0F, false), key(0.3333F, 0.0F, 0.313F, 0.167F, false), key(0.4167F, 0.0F, 0.514F, 0.333F, false), key(0.5F, 0.0F, 0.659F, 0.5F, false), key(0.5833F, 0.0F, 0.617F, 0.333F, false), key(0.6667F, 0.0F, 0.833F, 0.167F, false), key(0.75F, 0.0F, 1.05F, 0.0F, false), key(0.8333F, 0.0F, 0.6F, -0.167F, false), key(0.9167F, 0.0F, 0.15F, -0.333F, false), key(1.0F, 0.0F, -0.122F, -0.5F, false))
        }));
    }

    private static void add_baby_run(Map<String, Animation> map) {
        map.put("baby_run", new Animation(0.5F, true, new Track[]{
                track("Root", "position", key(0.0F, 0.0F, 1.0F, 0.0F, true), key(0.0833F, 0.0F, 2.0F, 0.0F, true), key(0.4167F, 0.0F, 0.0F, 0.0F, true), key(0.5F, 0.0F, 1.0F, 0.0F, true)),
                track("Body", "rotation", key(0.0F, -5.0F, 0.0F, 0.0F, true), key(0.2917F, 15.0F, 0.0F, 0.0F, true), key(0.5F, -5.0F, 0.0F, 0.0F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 35.0F, true), key(0.125F, 25.0F, 0.0F, 17.5F, true), key(0.25F, 0.0F, 0.0F, 0.0F, true), key(0.375F, -26.5625F, 0.0F, 18.5937F, true), key(0.5F, 0.0F, 0.0F, 35.0F, true)),
                track("Leg1", "rotation", key(0.0F, 30.0F, 0.0F, 0.0F, true), key(0.3333F, -37.5F, 0.0F, 0.0F, true), key(0.5F, 30.0F, 0.0F, 0.0F, true)),
                track("Leg1", "position", key(0.0F, 0.0F, 0.761F, 0.0F, false), key(0.0417F, 0.0F, 0.682F, 0.0F, false), key(0.0833F, 0.0F, 0.528F, 0.0F, false), key(0.125F, 0.0F, 0.304F, 0.0F, false), key(0.1667F, 0.0F, 0.144F, 0.0F, false), key(0.2083F, 0.0F, 0.085F, 0.0F, false), key(0.25F, 0.0F, 0.0F, 0.0F, false), key(0.2917F, 0.0F, 0.0F, 0.0F, false), key(0.3333F, 0.0F, 0.0F, 0.0F, false), key(0.375F, 0.0F, 0.0F, 0.0F, false), key(0.4167F, 0.0F, 0.144F, 0.0F, false), key(0.4583F, 0.0F, 0.528F, 0.0F, false), key(0.5F, 0.0F, 0.761F, 0.0F, false)),
                track("Tail1", "rotation", key(0.0F, 15.0F, 0.0F, 0.0F, true), key(0.125F, -20.0F, 0.0F, 0.0F, true), key(0.375F, 23.33F, 0.0F, 0.0F, true), key(0.5F, 15.0F, 0.0F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, -35.0F, true), key(0.125F, 25.0F, 0.0F, -17.5F, true), key(0.25F, 0.0F, 0.0F, 0.0F, true), key(0.375F, -26.5625F, 0.0F, -18.5937F, true), key(0.5F, 0.0F, 0.0F, -35.0F, true)),
                track("Leg2", "rotation", key(0.0F, 30.0F, 0.0F, 0.0F, true), key(0.3333F, -37.5F, 0.0F, 0.0F, true), key(0.5F, 30.0F, 0.0F, 0.0F, true)),
                track("Leg2", "position", key(0.0F, 0.0F, 0.761F, 0.0F, false), key(0.0417F, 0.0F, 0.682F, 0.0F, false), key(0.0833F, 0.0F, 0.528F, 0.0F, false), key(0.125F, 0.0F, 0.304F, 0.0F, false), key(0.1667F, 0.0F, 0.144F, 0.0F, false), key(0.2083F, 0.0F, 0.085F, 0.0F, false), key(0.25F, 0.0F, 0.0F, 0.0F, false), key(0.2917F, 0.0F, 0.0F, 0.0F, false), key(0.3333F, 0.0F, 0.0F, 0.0F, false), key(0.375F, 0.0F, 0.0F, 0.0F, false), key(0.4167F, 0.0F, 0.144F, 0.0F, false), key(0.4583F, 0.0F, 0.528F, 0.0F, false), key(0.5F, 0.0F, 0.761F, 0.0F, false))
        }));
    }

    private static void add_baby_eat(Map<String, Animation> map) {
        map.put("baby_eat", new Animation(1.5F, true, new Track[]{
                track("Body", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.1667F, 5.08F, 0.0F, 0.0F, true), key(0.375F, 35.0F, 0.0F, 0.0F, true), key(0.5F, 31.87F, 0.0F, 0.0F, true), key(0.625F, 35.0F, 0.0F, 0.0F, true), key(0.75F, 31.87F, 0.0F, 0.0F, true), key(0.875F, 35.0F, 0.0F, 0.0F, true), key(1.0F, 31.87F, 0.0F, 0.0F, true), key(1.125F, 35.0F, 0.0F, 0.0F, true), key(1.3333F, 22.75F, 0.0F, 0.0F, true), key(1.5F, 0.0F, 0.0F, 0.0F, true)),
                track("Body", "position", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.375F, 0.0F, -1.0F, 0.0F, true), key(1.125F, 0.0F, -1.0F, 0.0F, true), key(1.5F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.5F, 0.0F, 0.0F, 35.0F, true), key(1.125F, 0.0F, 0.0F, 35.0F, true), key(1.5F, 0.0F, 0.0F, 0.0F, true)),
                track("Tail1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.2083F, -25.26F, 0.0F, 0.0F, true), key(0.375F, -20.0F, 0.0F, 0.0F, true), key(0.5F, -10.55F, 0.0F, 0.0F, true), key(0.625F, -21.32F, 0.0F, 0.0F, true), key(0.75F, -10.55F, 0.0F, 0.0F, true), key(0.875F, -21.32F, 0.0F, 0.0F, true), key(1.0F, -10.55F, 0.0F, 0.0F, true), key(1.125F, -20.0F, 0.0F, 0.0F, true), key(1.3333F, 6.39F, 0.0F, 0.0F, true), key(1.5F, 0.0F, 0.0F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.5F, 0.0F, 0.0F, -35.0F, true), key(1.125F, 0.0F, 0.0F, -35.0F, true), key(1.5F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_baby_sleep(Map<String, Animation> map) {
        map.put("baby_sleep", new Animation(4.0F, true, new Track[]{
                track("Body", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.5F, 0.0F, 0.0F, -2.5F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true), key(1.5F, 0.0F, 0.0F, 2.5F, true), key(2.0F, 0.0F, 0.0F, 0.0F, true), key(2.5F, 0.0F, 0.0F, -2.5F, true), key(3.0F, 0.0F, 0.0F, 0.0F, true), key(3.5F, 0.0F, 0.0F, 2.5F, true), key(4.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Body", "position", key(0.0F, 0.0F, -2.0F, 0.0F, false)),
                track("Wing2", "rotation", key(0.0F, 49.4652F, 44.7256F, 11.4619F, false)),
                track("Leg1", "position", key(0.0F, 1.0F, 0.0F, 0.0F, false)),
                track("Tail1", "rotation", key(0.0F, -7.5F, 5.0F, 0.0F, true), key(1.0F, -7.5F, -5.0F, 0.0F, true), key(2.0F, -7.5F, 5.0F, 0.0F, true), key(3.0F, -7.5F, -5.0F, 0.0F, true), key(4.0F, -7.5F, 5.0F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 49.4652F, -44.7256F, -11.4619F, false)),
                track("Leg2", "position", key(0.0F, -1.0F, 0.0F, 0.0F, false)),
                track("Eyes", "scale", key(0.0F, 1.0F, 0.0F, 1.0F, false))
        }));
    }

    private static void add_baby_slide(Map<String, Animation> map) {
        map.put("baby_slide", new Animation(0.7076F, true, new Track[]{
                track("Root", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, false), key(0.7F, 0.0F, 360.0F, 0.0F, false)),
                track("Root", "position", key(0.0F, 0.0F, -2.0F, 0.0F, false)),
                track("Tail1", "rotation", key(0.0F, 10.067F, -35.1402F, 3.4597F, false)),
                track("Tail1", "position", key(0.0F, 0.0F, -1.0F, 0.0F, false)),
                track("Leg1", "position", key(0.0F, 0.0F, 2.0F, 0.0F, false)),
                track("Leg2", "position", key(0.0F, 0.0F, 2.0F, 0.0F, false))
        }));
    }

    private static void add_sit(Map<String, Animation> map) {
        map.put("sit", new Animation(0.0F, true, new Track[]{
                track("Body", "position", key(0.0F, 0.0F, -1.0F, 0.0F, false)),
                track("Neck", "rotation", key(0.0F, 12.0F, 0.0F, 0.0F, false))
        }));
    }

    private static void add_baby_sit(Map<String, Animation> map) {
        map.put("baby_sit", new Animation(4.0F, true, new Track[]{
                track("Body", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.5F, 0.0F, 0.0F, -2.5F, true), key(1.0F, 0.0F, 0.0F, 0.0F, true), key(1.5F, 0.0F, 0.0F, 2.5F, true), key(2.0F, 0.0F, 0.0F, 0.0F, true), key(2.5F, 0.0F, 0.0F, -2.5F, true), key(3.0F, 0.0F, 0.0F, 0.0F, true), key(3.5F, 0.0F, 0.0F, 2.5F, true), key(4.0F, 0.0F, 0.0F, 0.0F, true)),
                track("Body", "position", key(0.0F, 0.0F, -2.0F, 0.0F, false)),
                track("Wing2", "rotation", key(0.0F, 49.4652F, 44.7256F, 11.4619F, false)),
                track("Leg1", "position", key(0.0F, 1.0F, 0.0F, 0.0F, false)),
                track("Tail1", "rotation", key(0.0F, -7.5F, 5.0F, 0.0F, true), key(1.0F, -7.5F, -5.0F, 0.0F, true), key(2.0F, -7.5F, 5.0F, 0.0F, true), key(3.0F, -7.5F, -5.0F, 0.0F, true), key(4.0F, -7.5F, 5.0F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 49.4652F, -44.7256F, -11.4619F, false)),
                track("Leg2", "position", key(0.0F, -1.0F, 0.0F, 0.0F, false)),
                track("Eyes", "scale", key(0.0F, 1.0F, 1.0F, 1.0F, false), key(0.0833F, 1.0F, 0.0F, 1.0F, false), key(0.25F, 1.0F, 1.0F, 1.0F, false))
        }));
    }

    private static void add_dive(Map<String, Animation> map) {
        map.put("dive", new Animation(0.6579F, true, new Track[]{
                track("Root", "position", key(0.0F, 0.0F, -5.0F, 0.0F, false)),
                track("Neck", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.3289F, -2.5F, 0.0F, 0.0F, true), key(0.6579F, 0.0F, 0.0F, 0.0F, true)),
                track("Neck", "position", key(0.0F, 0.0F, 3.0F, 3.0F, true), key(0.1645F, 0.0F, 2.0F, 3.0F, true), key(0.4934F, 0.0F, 3.0F, 3.0F, true), key(0.6579F, 0.0F, 3.0F, 3.0F, true)),
                track("Head", "rotation", key(0.0F, -90.0F, 0.0F, 0.0F, true), key(0.3289F, -85.0228F, 0.4024F, -0.238F, true), key(0.6579F, -90.0F, 0.0F, 0.0F, true)),
                track("Head", "position", key(0.0F, 0.0F, 0.0F, -1.0F, false)),
                track("Tail1", "rotation", key(0.0F, -135.0F, 0.0F, 0.0F, true), key(0.1645F, -142.5F, 0.0F, 0.0F, true), key(0.3289F, -135.0F, 0.0F, 0.0F, true), key(0.4934F, -126.5625F, 0.0F, 0.0F, true), key(0.6579F, -135.0F, 0.0F, 0.0F, true)),
                track("Tail1", "position", key(0.0F, 0.0F, 0.0F, -2.0F, false)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.2193F, 0.0F, 0.0F, 10.0F, true), key(0.4934F, 0.0F, 0.0F, -14.3359F, true), key(0.6579F, 0.0F, 0.0F, 0.0F, true)),
                track("Leg1", "rotation", key(0.0F, 85.0804F, -2.2678F, -24.9177F, true)),
                track("Leg2", "rotation", key(0.0F, 85.0804F, -2.2678F, 22.5823F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 0.0F, true), key(0.2193F, 0.0F, 0.0F, -10.0F, true), key(0.4934F, 0.0F, 0.0F, 11.8359F, true), key(0.6579F, 0.0F, 0.0F, 0.0F, true))
        }));
    }

    private static void add_baby_swim(Map<String, Animation> map) {
        map.put("baby_swim", new Animation(0.5F, true, new Track[]{
                track("Body", "rotation", key(0.0F, -5.0F, 0.0F, 0.0F, true), key(0.2917F, 15.0F, 0.0F, 0.0F, true), key(0.5F, -5.0F, 0.0F, 0.0F, true)),
                track("Wing2", "rotation", key(0.0F, 0.0F, 0.0F, 35.0F, true), key(0.125F, 25.0F, 0.0F, 17.5F, true), key(0.25F, 0.0F, 0.0F, 0.0F, true), key(0.375F, -26.5625F, 0.0F, 18.5937F, true), key(0.5F, 0.0F, 0.0F, 35.0F, true)),
                track("Leg1", "rotation", key(0.0F, 30.0F, 0.0F, 0.0F, true), key(0.3333F, -37.5F, 0.0F, 0.0F, true), key(0.5F, 30.0F, 0.0F, 0.0F, true)),
                track("Tail1", "rotation", key(0.0F, 15.0F, 0.0F, 0.0F, true), key(0.125F, -20.0F, 0.0F, 0.0F, true), key(0.375F, 23.33F, 0.0F, 0.0F, true), key(0.5F, 15.0F, 0.0F, 0.0F, true)),
                track("Wing1", "rotation", key(0.0F, 0.0F, 0.0F, -35.0F, true), key(0.125F, 25.0F, 0.0F, -17.5F, true), key(0.25F, 0.0F, 0.0F, 0.0F, true), key(0.375F, -26.5625F, 0.0F, -18.5937F, true), key(0.5F, 0.0F, 0.0F, -35.0F, true)),
                track("Leg2", "rotation", key(0.0F, 30.0F, 0.0F, 0.0F, true), key(0.3333F, -37.5F, 0.0F, 0.0F, true), key(0.5F, 30.0F, 0.0F, 0.0F, true))
        }));
    }

    @Override
    public void setupAnim(GranAlcaEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.renderBaby = entity.isBaby();
        float deltaSeconds = this.updateAnimationDelta(ageInTicks);
        this.alcaWet = entity.isInWater() ? 1.0F : Math.max(0.0F, this.alcaWet - deltaSeconds / 0.7F);
        ModelPart activeRoot = this.root();
        activeRoot.resetPose();
        activeRoot.y = 24.0F;
        Map<String, ModelPart> parts = this.renderBaby ? this.babyParts : this.adultParts;
        String mainAnimation;
        float mainTime = ageInTicks / 20.0F;

        if (entity.isSleeping()) {
            mainAnimation = this.renderBaby ? "baby_sleep" : "sleep";
        } else if (entity.isOrderedToSit()) {
            mainAnimation = this.renderBaby ? "baby_sit" : "sit";
        } else if (entity.isRoaring() && !this.renderBaby) {
            mainAnimation = "roar";
            mainTime = entity.getRoarAnimationSeconds(ageInTicks - entity.tickCount);
        } else if (entity.isDiving() && !this.renderBaby) {
            mainAnimation = "dive";
        } else if (entity.isWaterJumping() && !this.renderBaby) {
            mainAnimation = "jump";
            mainTime = entity.getJumpAnimationSeconds(ageInTicks - entity.tickCount);
        } else if (entity.isSliding()) {
            mainAnimation = this.renderBaby ? "baby_slide" : "slide";
        } else if (this.alcaWet > 0.0F) {
            mainAnimation = this.renderBaby ? "baby_swim" : "swim";
        } else if (entity.isLanding() && !this.renderBaby) {
            mainAnimation = "land";
            mainTime = entity.getLandAnimationSeconds(ageInTicks - entity.tickCount);
        } else if (this.renderBaby) {
            mainAnimation = limbSwingAmount > 0.6F ? "baby_run"
                    : limbSwingAmount > 0.05F ? "baby_walk" : "baby_idle";
        } else {
            mainAnimation = limbSwingAmount > 0.05F ? "walk" : "idle";
        }

        applyAnimation(mainAnimation, mainTime, parts);
        if (entity.isEating()) {
            applyAnimation(this.renderBaby ? "baby_eat" : "eat",
                    entity.getEatingAnimationSeconds(ageInTicks - entity.tickCount), parts);
        }
        if (!this.renderBaby && this.attackTime > 0.0F) {
            applyAnimation("attack", (1.0F - this.attackTime) * 0.8562F, parts);
        }

        ModelPart harness = this.adultParts.get("Arnes");
        if (harness != null) {
            harness.visible = entity.isChested() && !this.renderBaby;
        }
        this.applyProceduralAnimations(entity, deltaSeconds, netHeadYaw, headPitch, parts);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer consumer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        ModelPart harness = this.adultParts.get("Arnes");
        boolean visible = harness != null && harness.visible;
        if (harness != null) {
            harness.visible = false;
        }
        try {
            super.renderToBuffer(poseStack, consumer, packedLight, packedOverlay, red, green, blue, alpha);
        } finally {
            if (harness != null) {
                harness.visible = visible;
            }
        }
    }

    public void renderHarness(PoseStack poseStack, VertexConsumer consumer,
                              int packedLight, int packedOverlay) {
        ModelPart root = this.adultParts.get("Root");
        ModelPart body = this.adultParts.get("Body");
        ModelPart harness = this.adultParts.get("Arnes");
        if (root == null || body == null || harness == null || !harness.visible) {
            return;
        }
        poseStack.pushPose();
        this.adultRoot.translateAndRotate(poseStack);
        root.translateAndRotate(poseStack);
        body.translateAndRotate(poseStack);
        harness.render(poseStack, consumer, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private float updateAnimationDelta(float ageInTicks) {
        float deltaSeconds = 0.05F;
        if (!Float.isNaN(this.lastAnimationAge)) {
            deltaSeconds = Mth.clamp(Math.abs(ageInTicks - this.lastAnimationAge) / 20.0F, 0.0F, 0.1F);
        }
        this.lastAnimationAge = ageInTicks;
        return deltaSeconds;
    }

    private void applyProceduralAnimations(
            GranAlcaEntity entity,
            float deltaSeconds,
            float netHeadYaw,
            float headPitch,
            Map<String, ModelPart> parts
    ) {
        float bodyYaw = entity.yBodyRot;
        if (!this.proceduralStateInitialized) {
            this.gpPreviousYaw = bodyYaw;
            this.swimYaw = bodyYaw;
            this.swimYawC1 = bodyYaw;
            this.proceduralStateInitialized = true;
        }

        float yawDelta = Mth.wrapDegrees(bodyYaw - this.gpPreviousYaw);
        this.gpPreviousYaw = bodyYaw;
        if (Math.abs(yawDelta) > 90.0F) {
            yawDelta = 0.0F;
        }

        float oldL0 = this.gpL0;
        this.gpL0 = Mth.clamp(
                (this.gpL0 - yawDelta) * (float) Math.exp(-9.0D * deltaSeconds),
                -50.0F,
                50.0F
        );
        float step = yawDelta + this.gpL0 - oldL0;
        float oldL1 = this.gpL1;
        this.gpL1 = Mth.clamp(
                (this.gpL1 - step) * (float) Math.exp(-6.0D * deltaSeconds),
                -45.0F,
                45.0F
        );

        float verticalSpeed = (float) (entity.getDeltaMovement().y * 20.0D);
        double horizontalVelocity = Math.sqrt(
                entity.getDeltaMovement().x * entity.getDeltaMovement().x
                        + entity.getDeltaMovement().z * entity.getDeltaMovement().z
        );
        float groundSpeed = (float) (horizontalVelocity * 20.0D);
        float smoothing = Mth.clamp(deltaSeconds * 6.0F, 0.0F, 1.0F);
        this.alcaVerticalSpeed = Mth.lerp(smoothing, this.alcaVerticalSpeed, verticalSpeed);
        this.alcaGroundSpeed = Mth.lerp(smoothing, this.alcaGroundSpeed, groundSpeed);
        float excessVertical = this.alcaVerticalSpeed
                - Mth.clamp(this.alcaVerticalSpeed, -0.6F, 0.6F);
        float targetTilt = (float) (-Mth.atan2(excessVertical, Math.max(this.alcaGroundSpeed, 2.0F)))
                * Mth.RAD_TO_DEG;
        this.alcaTilt = Mth.lerp(
                Mth.clamp(deltaSeconds * 4.0F, 0.0F, 1.0F),
                this.alcaTilt,
                Mth.clamp(targetTilt, -18.0F, 18.0F)
        );

        float swimToBody = Mth.wrapDegrees(bodyYaw - this.swimYaw);
        this.swimYaw += swimToBody * 3.0F * deltaSeconds;
        float swimError = Mth.clamp(Mth.wrapDegrees(bodyYaw - this.swimYaw), -45.0F, 45.0F);
        float swimToTail = Mth.wrapDegrees(this.swimYaw - this.swimYawC1);
        this.swimYawC1 += swimToTail * 8.0F * deltaSeconds;
        float swimTailError = Mth.clamp(
                Mth.wrapDegrees(this.swimYaw - this.swimYawC1),
                -45.0F,
                45.0F
        );

        if (entity.isSleeping()) {
            return;
        }

        ModelPart root = parts.get("Root");
        ModelPart tail = parts.get("Tail1");
        ModelPart neck = parts.get("Neck");
        ModelPart head = parts.get("Head");
        boolean physicsActive = this.renderBaby || this.alcaWet <= 0.0F
                || entity.isDiving() || entity.isWaterJumping() || entity.isSliding();
        if (physicsActive) {
            if (root != null) {
                root.yRot += this.gpL0 * Mth.DEG_TO_RAD;
            }
            if (tail != null) {
                tail.yRot += this.gpL1 * Mth.DEG_TO_RAD;
            }
            if (!this.renderBaby && neck != null) {
                neck.yRot -= this.gpL0 * 0.7F * Mth.DEG_TO_RAD;
            }
        }

        if (!this.renderBaby && this.alcaWet > 0.0F && !entity.isDiving()
                && !entity.isWaterJumping() && !entity.isSliding()) {
            if (root != null) {
                root.yRot -= swimError * Mth.DEG_TO_RAD;
                root.xRot += this.alcaTilt * Mth.DEG_TO_RAD;
            }
            if (neck != null) {
                neck.zRot -= 0.5F * swimError * Mth.DEG_TO_RAD;
            }
            if (head != null) {
                head.zRot -= 0.3F * swimError * Mth.DEG_TO_RAD;
            }
            if (tail != null) {
                tail.zRot += 0.8F * swimTailError * Mth.DEG_TO_RAD;
            }
        }

        if (this.alcaWet <= 0.0F && !entity.isDiving()
                && !entity.isWaterJumping() && !entity.isSliding()) {
            if (neck != null) {
                neck.yRot += Mth.clamp(netHeadYaw, -45.0F, 45.0F) * 0.35F * Mth.DEG_TO_RAD;
            }
            if (head != null) {
                head.yRot += Mth.clamp(netHeadYaw, -45.0F, 45.0F) * 0.65F * Mth.DEG_TO_RAD;
                head.xRot += Mth.clamp(headPitch, -45.0F, 45.0F) * Mth.DEG_TO_RAD;
            }
        }
    }

    private static void applyAnimation(String name, float time, Map<String, ModelPart> parts) {
        Animation animation = ANIMATIONS.get(name);
        if (animation == null) {
            return;
        }
        float t = time;
        if (animation.length > 0.0F) {
            if (animation.loop) {
                t %= animation.length;
                if (t < 0.0F) {
                    t += animation.length;
                }
            } else {
                t = Mth.clamp(t, 0.0F, animation.length);
            }
        } else {
            t = 0.0F;
        }

        for (Track track : animation.tracks) {
            ModelPart part = parts.get(track.bone);
            if (part == null) {
                continue;
            }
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
                    part.z -= value[2];
                }
                case "scale" -> {
                    part.xScale *= value[0];
                    part.yScale *= value[1];
                    part.zScale *= value[2];
                }
                default -> {
                }
            }
        }
    }

    private static float[] sample(Key[] keys, float time, float length, boolean loop) {
        if (keys.length == 1) {
            return keys[0].vector();
        }
        int right = 0;
        while (right < keys.length && keys[right].time < time) {
            right++;
        }

        Key a;
        Key b;
        Key p0;
        Key p3;
        float leftTime;
        float rightTime;
        float p0Time;
        float p3Time;

        if (right == 0) {
            if (!loop || length <= 0.0F) {
                return keys[0].vector();
            }
            a = keys[keys.length - 1];
            b = keys[0];
            leftTime = a.time - length;
            rightTime = b.time;
            p0 = keys.length > 2 ? keys[keys.length - 2] : a;
            p0Time = p0.time - length;
            p3 = keys.length > 1 ? keys[1] : b;
            p3Time = p3.time + length;
        } else if (right >= keys.length) {
            if (!loop || length <= 0.0F) {
                return keys[keys.length - 1].vector();
            }
            a = keys[keys.length - 1];
            b = keys[0];
            leftTime = a.time;
            rightTime = b.time + length;
            p0 = keys.length > 1 ? keys[keys.length - 2] : a;
            p0Time = p0.time;
            p3 = keys.length > 1 ? keys[1] : b;
            p3Time = p3.time + length;
        } else {
            a = keys[right - 1];
            b = keys[right];
            leftTime = a.time;
            rightTime = b.time;
            p0 = right > 1 ? keys[right - 2] : (loop && length > 0.0F ? keys[keys.length - 1] : a);
            p0Time = right > 1 ? p0.time : (loop && length > 0.0F ? p0.time - length : leftTime);
            p3 = right + 1 < keys.length ? keys[right + 1] : (loop && length > 0.0F ? keys[0] : b);
            p3Time = right + 1 < keys.length ? p3.time : (loop && length > 0.0F ? p3.time + length : rightTime);
        }

        float span = Math.max(1.0E-5F, rightTime - leftTime);
        float u = Mth.clamp((time - leftTime) / span, 0.0F, 1.0F);
        float u2 = u * u;
        float u3 = u2 * u;
        float[] av = a.vector();
        float[] bv = b.vector();
        float[] p0v = p0.vector();
        float[] p3v = p3.vector();
        float[] out = new float[3];
        if (!a.catmullRom) {
            for (int i = 0; i < 3; i++) {
                out[i] = av[i] + (bv[i] - av[i]) * u;
            }
            return out;
        }
        for (int i = 0; i < 3; i++) {
            float m0 = (bv[i] - p0v[i]) * span / Math.max(1.0E-5F, rightTime - p0Time);
            float m1 = (p3v[i] - av[i]) * span / Math.max(1.0E-5F, p3Time - leftTime);
            out[i] = (2.0F * u3 - 3.0F * u2 + 1.0F) * av[i]
                    + (u3 - 2.0F * u2 + u) * m0
                    + (-2.0F * u3 + 3.0F * u2) * bv[i]
                    + (u3 - u2) * m1;
        }
        return out;
    }

    @Override
    public ModelPart root() {
        return this.renderBaby ? this.babyRoot : this.adultRoot;
    }
}
