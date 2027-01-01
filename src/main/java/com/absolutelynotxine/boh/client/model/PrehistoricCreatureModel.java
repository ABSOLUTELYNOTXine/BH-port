package com.absolutelynotxine.boh.client.model;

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
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Mob;
import com.absolutelynotxine.boh.entity.DodoEntity;
import com.absolutelynotxine.boh.entity.AnurognathusEntity;
import com.absolutelynotxine.boh.entity.ThylacineEntity;
import com.absolutelynotxine.boh.entity.BaluarEntity;
import com.absolutelynotxine.boh.entity.GallimimusEntity;
import com.absolutelynotxine.boh.entity.HutaraptorEntity;
import com.absolutelynotxine.boh.entity.GranAlcaEntity;
import com.absolutelynotxine.boh.entity.MaipEntity;
import com.absolutelynotxine.boh.entity.LambeosaurusEntity;
import com.absolutelynotxine.boh.entity.PostosuchusEntity;
import com.absolutelynotxine.boh.entity.AraEntity;
import com.absolutelynotxine.boh.entity.MicroraptorEntity;
import com.absolutelynotxine.boh.entity.StenonichusEntity;
import com.absolutelynotxine.boh.entity.DiplocaulusEntity;
import com.absolutelynotxine.boh.entity.SabertoothSalmonEntity;

public final class PrehistoricCreatureModel<T extends Mob> extends HierarchicalModel<T> {
    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart neck;
    private final ModelPart tail;
    private final ModelPart leftFront;
    private final ModelPart rightFront;
    private final ModelPart leftBack;
    private final ModelPart rightBack;
    private final ModelPart leftWing;
    private final ModelPart rightWing;
    private final ModelPart shell;
    private final String species;
    private final boolean flying;
    private final boolean aquatic;

    public PrehistoricCreatureModel(ModelPart root, String species) {
        this.root = root;
        this.root.y = 24.0F;
        this.species = species;
        this.body = root.getChild("body");
        this.head = root.getChild("head");
        this.neck = root.getChild("neck");
        this.tail = root.getChild("tail");
        this.leftFront = root.getChild("left_front");
        this.rightFront = root.getChild("right_front");
        this.leftBack = root.getChild("left_back");
        this.rightBack = root.getChild("right_back");
        this.leftWing = root.getChild("left_wing");
        this.rightWing = root.getChild("right_wing");
        this.shell = root.getChild("shell");
        this.flying = isFlying(species);
        this.aquatic = isAquatic(species);
        this.leftWing.visible = this.flying || this.aquatic || species.equals("microraptor") || species.equals("baluar") || species.equals("hutaraptor") || species.equals("huehuecanauhtlus") || species.equals("gran_alca");
        this.rightWing.visible = this.leftWing.visible;
        this.leftFront.visible = (!this.aquatic || species.equals("diplocaulus")) && !species.equals("archelon");
        this.rightFront.visible = this.leftFront.visible;
        this.leftBack.visible = this.leftFront.visible;
        this.rightBack.visible = this.leftFront.visible;
    }

    public static ModelLayerLocation layerLocation(String species) {
        return new ModelLayerLocation(
                ResourceLocation.fromNamespaceAndPath("boh", "prehistoric_" + species),
                "main"
        );
    }

    public static LayerDefinition createLayer(String species) {
        Form form = form(species);
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-form.bodyWidth / 2.0F, -form.bodyHeight / 2.0F,
                                -form.bodyLength / 2.0F, form.bodyWidth, form.bodyHeight, form.bodyLength),
                PartPose.offset(0.0F, -12.0F, 0.0F));

        root.addOrReplaceChild("neck",
                CubeListBuilder.create().texOffs(0, 32)
                        .addBox(-2.0F, -form.neckLength / 2.0F, -2.0F,
                                4.0F, form.neckLength, 4.0F),
                PartPose.offset(0.0F, -12.0F, -form.bodyLength / 2.0F + 1.0F));

        CubeListBuilder head = CubeListBuilder.create().texOffs(48, 0)
                .addBox(-form.headWidth / 2.0F, -form.headHeight / 2.0F, -form.headLength / 2.0F,
                        form.headWidth, form.headHeight, form.headLength);
        if (form.beakLength > 0.0F) {
            head.texOffs(88, 32).addBox(-2.0F, -1.0F, -form.headLength / 2.0F - form.beakLength,
                    4.0F, 3.0F, form.beakLength);
        }
        root.addOrReplaceChild("head", head,
                PartPose.offset(0.0F, -13.0F, -form.bodyLength / 2.0F - form.neckLength + 2.0F));

        root.addOrReplaceChild("tail",
                CubeListBuilder.create().texOffs(40, 32)
                        .addBox(-2.0F, -2.0F, 0.0F, 4.0F, 4.0F, form.tailLength)
                        .texOffs(72, 32)
                        .addBox(-form.tailFinWidth() / 2.0F, -1.0F, form.tailLength - 2.0F,
                                form.tailFinWidth(), 2.0F, 4.0F),
                PartPose.offset(0.0F, -10.0F, form.bodyLength / 2.0F - 1.0F));

        addLimb(root, "left_front", 0, 32, -form.bodyWidth * 0.31F, -7.0F,
                -form.bodyLength * 0.29F, form.legWidth(), form.frontLegLength());
        addLimb(root, "right_front", 0, 32, form.bodyWidth * 0.31F, -7.0F,
                -form.bodyLength * 0.29F, form.legWidth(), form.frontLegLength());
        addLimb(root, "left_back", 16, 32, -form.bodyWidth * 0.31F, -7.0F,
                form.bodyLength * 0.29F, form.legWidth(), form.backLegLength());
        addLimb(root, "right_back", 16, 32, form.bodyWidth * 0.31F, -7.0F,
                form.bodyLength * 0.29F, form.legWidth(), form.backLegLength());

        root.addOrReplaceChild("left_wing",
                CubeListBuilder.create().texOffs(88, 0)
                        .addBox(-form.wingSpan, -1.0F, -form.bodyLength / 2.0F,
                                form.wingSpan, 2.0F, form.bodyLength),
                PartPose.offset(-form.bodyWidth / 2.0F + 1.0F, -12.0F, -1.0F));
        root.addOrReplaceChild("right_wing",
                CubeListBuilder.create().texOffs(88, 0)
                        .addBox(0.0F, -1.0F, -form.bodyLength / 2.0F,
                                form.wingSpan, 2.0F, form.bodyLength),
                PartPose.offset(form.bodyWidth / 2.0F - 1.0F, -12.0F, -1.0F));

        if (form.shellWidth > 0.0F) {
            root.addOrReplaceChild("shell",
                    CubeListBuilder.create().texOffs(0, 48)
                            .addBox(-form.shellWidth / 2.0F, -form.shellHeight, -form.shellLength / 2.0F,
                                    form.shellWidth, form.shellHeight, form.shellLength)
                            .texOffs(48, 48)
                            .addBox(-form.shellWidth / 2.0F + 1.0F, -form.shellHeight - 2.0F,
                                    -form.shellLength / 2.0F + 1.0F,
                                    form.shellWidth - 2.0F, 2.0F, form.shellLength - 2.0F),
                    PartPose.offset(0.0F, -14.0F, 1.0F));
        } else {
            root.addOrReplaceChild("shell", CubeListBuilder.create(),
                    PartPose.offset(0.0F, -14.0F, 1.0F));
        }

        if (species.equals("crab")) {
            addClaw(root, "left_claw", -1.0F);
            addClaw(root, "right_claw", 1.0F);
            for (int i = 0; i < 4; i++) {
                float z = -5.0F + i * 3.0F;
                addLimb(root, "extra_leg_" + i, 16, 48,
                        i % 2 == 0 ? -form.bodyWidth * 0.55F : form.bodyWidth * 0.55F,
                        -5.0F, z, 2.0F, 6.0F);
            }
        }

        if (species.equals("diplocaulus")) {
            root.addOrReplaceChild("left_lobe",
                    CubeListBuilder.create().texOffs(80, 48)
                            .addBox(-7.0F, -2.0F, -2.0F, 7.0F, 4.0F, 5.0F),
                    PartPose.offset(-form.headWidth / 2.0F, -13.0F, -form.bodyLength / 2.0F - 2.0F));
            root.addOrReplaceChild("right_lobe",
                    CubeListBuilder.create().texOffs(80, 48)
                            .addBox(0.0F, -2.0F, -2.0F, 7.0F, 4.0F, 5.0F),
                    PartPose.offset(form.headWidth / 2.0F, -13.0F, -form.bodyLength / 2.0F - 2.0F));
        }

        if (species.equals("sabertooth_salmon")) {
            root.getChild("head").addOrReplaceChild("left_tooth",
                    CubeListBuilder.create().texOffs(112, 32)
                            .addBox(-0.5F, 0.0F, -1.0F, 1.0F, 5.0F, 1.0F),
                    PartPose.offset(-2.0F, 1.0F, -1.0F));
            root.getChild("head").addOrReplaceChild("right_tooth",
                    CubeListBuilder.create().texOffs(112, 32)
                            .addBox(-0.5F, 0.0F, -1.0F, 1.0F, 5.0F, 1.0F),
                    PartPose.offset(2.0F, 1.0F, -1.0F));
        }

        if (species.equals("lambeosaurus") || species.equals("huehuecanauhtlus")) {
            root.getChild("head").addOrReplaceChild("crest",
                    CubeListBuilder.create().texOffs(104, 48)
                            .addBox(-2.0F, -5.0F, -1.0F, 4.0F, 5.0F, 4.0F),
                    PartPose.offset(0.0F, -form.headHeight / 2.0F, 0.0F));
        }

        return LayerDefinition.create(mesh, 128, 64);
    }

    private static void addLimb(PartDefinition root, String name, int u, int v,
                                float x, float y, float z, float width, float length) {
        root.addOrReplaceChild(name,
                CubeListBuilder.create().texOffs(u, v)
                        .addBox(-width / 2.0F, 0.0F, -width / 2.0F, width, length, width),
                PartPose.offset(x, y, z));
    }

    private static void addClaw(PartDefinition root, String name, float side) {
        root.addOrReplaceChild(name,
                CubeListBuilder.create().texOffs(104, 40)
                        .addBox(-2.0F, -1.0F, -3.0F, 4.0F, 3.0F, 5.0F)
                        .addBox(-1.0F, 0.0F, -7.0F, 2.0F, 2.0F, 4.0F),
                PartPose.offset(side * 7.0F, -9.0F, -6.0F));
    }

    private static boolean isFlying(String species) {
        return species.equals("anurognathus") || species.equals("ara")
                || species.equals("ichtyornis");
    }

    private static boolean isAquatic(String species) {
        return species.equals("archelon") || species.equals("dunkleosteus") || species.equals("diplocaulus")
                || species.equals("pleciosaurus")
                || species.equals("sabertooth_salmon") || species.equals("sacabambaspis")
                || species.equals("slovenicus") || species.equals("thoracopterus");
    }

    private static Form form(String species) {
        return switch (species) {
            case "dodo" -> new Form(8, 8, 10, 6, 6, 6, 3, 7, 5, 9, 6, 0, 0, 6);
            case "baluar" -> new Form(12, 8, 16, 7, 5, 7, 3, 13, 9, 5, 0, 0, 0, 0);
            case "crab" -> new Form(13, 5, 13, 7, 5, 5, 2, 5, 8, 2, 10, 9, 10, 0);
            case "gallimimus" -> new Form(10, 10, 15, 5, 6, 8, 3, 14, 12, 3, 0, 0, 0, 0);
            case "gran_alca" -> new Form(10, 10, 12, 6, 6, 7, 3, 10, 9, 5, 0, 0, 0, 5);
            case "lambeosaurus" -> new Form(17, 12, 23, 8, 8, 8, 5, 18, 14, 5, 0, 0, 0, 0);
            case "maip" -> new Form(14, 12, 19, 8, 8, 9, 5, 16, 13, 4, 0, 0, 0, 0);
            case "majungasaurus" -> new Form(15, 12, 20, 9, 8, 10, 5, 17, 14, 4, 0, 0, 0, 0);
            case "microraptor" -> new Form(8, 7, 12, 5, 5, 7, 3, 10, 9, 5, 0, 0, 0, 0);
            case "pebasiconcha" -> new Form(9, 7, 10, 5, 5, 5, 3, 4, 6, 2, 10, 8, 9, 0);
            case "postosuchus" -> new Form(14, 11, 18, 8, 7, 9, 4, 17, 14, 5, 0, 0, 0, 0);
            case "hutaraptor" -> new Form(11, 10, 16, 7, 7, 8, 4, 15, 12, 3, 0, 0, 0, 0);
            case "stenonichus" -> new Form(10, 9, 15, 6, 6, 7, 3, 14, 11, 3, 0, 0, 0, 0);
            case "thylacine" -> new Form(11, 8, 15, 7, 6, 8, 3, 13, 10, 4, 0, 0, 0, 0);
            case "anurognathus" -> new Form(8, 8, 9, 7, 7, 7, 4, 8, 6, 11, 0, 0, 0, 2);
            case "ara" -> new Form(7, 8, 9, 5, 6, 6, 3, 7, 7, 11, 0, 0, 0, 5);
            case "huehuecanauhtlus" -> new Form(13, 10, 15, 7, 7, 9, 4, 10, 9, 20, 0, 0, 0, 5);
            case "ichtyornis" -> new Form(8, 8, 10, 5, 5, 8, 3, 8, 7, 12, 0, 0, 0, 5);
            case "archelon" -> new Form(19, 7, 20, 8, 6, 7, 3, 5, 6, 10, 13, 7, 17, 0);
            case "dunkleosteus" -> new Form(16, 11, 19, 10, 8, 9, 2, 4, 5, 8, 0, 0, 0, 0);
            case "diplocaulus" -> new Form(10, 7, 15, 13, 5, 6, 3, 12, 9, 8, 0, 0, 0, 0);
            case "pleciosaurus" -> new Form(12, 9, 17, 6, 6, 7, 23, 5, 7, 7, 0, 0, 0, 0);
            case "sabertooth_salmon" -> new Form(11, 9, 17, 7, 7, 8, 2, 5, 7, 7, 0, 0, 0, 0);
            case "sacabambaspis" -> new Form(10, 8, 12, 9, 7, 6, 2, 5, 6, 6, 0, 0, 0, 0);
            case "slovenicus" -> new Form(7, 6, 18, 5, 5, 5, 2, 7, 5, 7, 0, 0, 0, 0);
            case "thoracopterus" -> new Form(7, 6, 10, 5, 5, 5, 2, 5, 6, 13, 0, 0, 0, 0);
            default -> new Form(9, 8, 12, 6, 6, 7, 3, 10, 8, 7, 0, 0, 0, 0);
        };
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        float walk = Mth.cos(limbSwing * 0.6662F) * 1.3F * limbSwingAmount;
        this.leftFront.xRot = walk;
        this.rightFront.xRot = -walk;
        this.leftBack.xRot = -walk;
        this.rightBack.xRot = walk;
        this.head.xRot = headPitch * Mth.DEG_TO_RAD;
        this.head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        this.neck.xRot = this.species.equals("pleciosaurus") ? -0.12F + headPitch * Mth.DEG_TO_RAD * 0.25F : 0.0F;
        this.tail.yRot = Mth.sin(ageInTicks * 0.11F) * 0.12F + walk * 0.08F;

        if (entity instanceof StenonichusEntity stenonichus) {
            if (stenonichus.isSleeping()) {
                this.body.xRot = 0.18F;
                this.neck.xRot = 0.24F;
                this.head.xRot = 0.28F;
                this.leftFront.xRot = 0.72F;
                this.rightFront.xRot = 0.72F;
                this.leftBack.xRot = 0.66F;
                this.rightBack.xRot = 0.66F;
                this.tail.yRot = 0.0F;
            } else if (stenonichus.isRoaring()) {
                this.body.xRot = -0.08F;
                this.neck.xRot = -0.28F;
                this.head.xRot = -0.55F + Mth.sin(ageInTicks * 1.4F) * 0.08F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.5F) * 0.14F;
            }
            if (stenonichus.isStorming()) {
                this.head.zRot = Mth.sin(ageInTicks * 0.7F) * 0.06F;
            }
        }

        if (entity instanceof DiplocaulusEntity diplocaulus && diplocaulus.isResting()) {
            this.body.xRot = 0.16F;
            this.neck.xRot = 0.22F;
            this.head.xRot = 0.26F;
            this.leftFront.xRot = 0.25F;
            this.rightFront.xRot = 0.25F;
            this.leftBack.xRot = 0.35F;
            this.rightBack.xRot = 0.35F;
            this.tail.yRot = 0.0F;
        }

        if (entity instanceof SabertoothSalmonEntity salmon) {
            if (salmon.isCharged()) {
                this.body.xRot = -0.16F;
                this.neck.xRot = -0.12F;
                this.head.xRot = -0.24F;
                this.tail.yRot = Mth.sin(ageInTicks * 1.2F) * 0.22F;
            } else if (salmon.isChasing()) {
                this.body.xRot = -0.08F;
                this.head.xRot = -0.12F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.9F) * 0.16F;
            }
        }
        boolean baluarGliding = this.species.equals("baluar")
                && entity.getVehicle() instanceof net.minecraft.world.entity.player.Player rider
                && rider.getDeltaMovement().y < -0.2D;

        if (entity instanceof BaluarEntity baluar) {
            if (baluar.isNapping()) {
                this.body.xRot = 0.16F;
                this.head.xRot = 0.42F;
                this.neck.xRot = 0.28F;
                this.tail.yRot = 0.0F;
                this.leftWing.zRot = -0.12F;
                this.rightWing.zRot = 0.12F;
            } else if (baluar.isHiding()) {
                this.body.xRot = 0.12F;
                this.head.xRot = 0.25F;
                this.neck.xRot = 0.18F;
                this.leftWing.zRot = -0.18F;
                this.rightWing.zRot = 0.18F;
            }
        }
        boolean hutaraptorGliding = entity instanceof HutaraptorEntity hutaraptor && hutaraptor.isGliding();
        boolean granAlcaGliding = entity instanceof GranAlcaEntity granAlca && granAlca.isGliding();
        if (this.flying || baluarGliding || hutaraptorGliding || granAlcaGliding) {
            float flapRate = hutaraptorGliding ? 0.52F : granAlcaGliding ? 0.48F : 0.72F;
            float flap = Mth.cos(ageInTicks * flapRate) * 0.55F;
            this.leftWing.zRot = 0.12F + flap;
            this.rightWing.zRot = -0.12F - flap;
        } else if (this.aquatic) {
            float swim = Mth.cos(ageInTicks * 0.42F) * 0.24F;
            this.leftWing.xRot = swim;
            this.rightWing.xRot = -swim;
            this.leftWing.zRot = 0.18F;
            this.rightWing.zRot = -0.18F;
            this.tail.yRot += Mth.cos(ageInTicks * 0.42F) * 0.18F;
        }
        if (entity instanceof com.absolutelynotxine.boh.entity.PebasiconchaEntity pebasiconcha) {
            boolean shelled = pebasiconcha.isShelled();
            this.shell.visible = true;
            this.body.visible = !shelled;
            this.neck.visible = !shelled;
            this.tail.visible = !shelled;
            this.leftFront.visible = !shelled;
            this.rightFront.visible = !shelled;
            this.leftBack.visible = !shelled;
            this.rightBack.visible = !shelled;
            this.head.visible = !shelled || pebasiconcha.isPeeking();
        } else {
            this.shell.visible = this.species.equals("pebasiconcha") || this.species.equals("archelon");
        }
        this.body.xRot = this.aquatic
                ? Mth.clamp((float) -entity.getDeltaMovement().y * 0.6F, -0.22F, 0.22F)
                : 0.0F;
        if (entity instanceof AnurognathusEntity anuro && anuro.isEating()) {
            this.body.xRot = 0.08F;
            this.neck.xRot = 0.16F;
            this.head.xRot = 0.28F + Mth.sin(ageInTicks * 0.6F) * 0.12F;
            this.tail.yRot = Mth.sin(ageInTicks * 0.2F) * 0.04F;
        }

        if (entity instanceof MicroraptorEntity microraptor) {
            if (microraptor.isSleeping()) {
                this.body.xRot = 0.16F;
                this.neck.xRot = 0.2F;
                this.head.xRot = 0.3F;
                this.leftFront.xRot = 0.55F;
                this.rightFront.xRot = 0.55F;
                this.leftBack.xRot = 0.62F;
                this.rightBack.xRot = 0.62F;
                this.leftWing.zRot = -0.08F;
                this.rightWing.zRot = 0.08F;
                this.tail.yRot = 0.0F;
            } else if (microraptor.isAttached()) {
                this.body.xRot = 0.02F;
                this.neck.xRot = -0.06F;
                this.head.xRot = 0.04F;
                this.leftFront.xRot = 0.18F;
                this.rightFront.xRot = 0.18F;
                this.leftBack.xRot = 0.14F;
                this.rightBack.xRot = 0.14F;
                this.leftWing.zRot = -0.06F;
                this.rightWing.zRot = 0.06F;
                this.tail.yRot = 0.0F;
            } else if (microraptor.isEating()) {
                float eat = Mth.sin(ageInTicks * 0.78F);
                this.body.xRot = 0.05F;
                this.neck.xRot = 0.18F + eat * 0.12F;
                this.head.xRot = 0.34F - eat * 0.24F;
                this.leftWing.zRot = -0.04F;
                this.rightWing.zRot = 0.04F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.25F) * 0.04F;
            } else if (microraptor.isRoaring()) {
                this.body.xRot = -0.04F;
                this.neck.xRot = -0.16F;
                this.head.xRot = -0.48F + Mth.sin(ageInTicks * 1.3F) * 0.08F;
                this.leftWing.zRot = -0.12F;
                this.rightWing.zRot = 0.12F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.5F) * 0.12F;
            } else if (microraptor.isClimbing()) {
                float climb = Mth.sin(ageInTicks * 0.72F) * 0.18F;
                this.body.xRot = -0.08F;
                this.neck.xRot = 0.16F;
                this.head.xRot = -0.04F;
                this.leftFront.xRot = -0.62F + climb;
                this.rightFront.xRot = -0.62F - climb;
                this.leftBack.xRot = 0.38F - climb;
                this.rightBack.xRot = 0.38F + climb;
                this.leftWing.zRot = -0.08F;
                this.rightWing.zRot = 0.08F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.45F) * 0.08F;
            } else if (microraptor.isGliding()) {
                float glide = Mth.sin(ageInTicks * 1.8F) * 0.08F;
                this.body.xRot = -0.12F;
                this.neck.xRot = 0.1F;
                this.head.xRot = -0.02F;
                this.leftWing.zRot = -0.42F - glide;
                this.rightWing.zRot = 0.42F + glide;
                this.leftWing.xRot = -0.18F;
                this.rightWing.xRot = 0.18F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.6F) * 0.1F;
            }
        }


        if (entity instanceof ThylacineEntity thylacine) {
            int action = thylacine.getActionState();
            this.body.yRot = 0.0F;
            if (action == 1) {
                this.body.xRot = -0.08F;
                this.neck.xRot = -0.22F;
                this.head.xRot = -0.35F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.5F) * 0.08F;
            } else if (action == 3) {
                this.body.xRot = -0.04F;
                this.leftFront.xRot = -0.9F;
                this.rightFront.xRot = 0.25F;
                this.head.xRot = -0.12F;
                this.tail.yRot = 0.0F;
            } else if (action == 4) {
                this.body.yRot = Mth.sin(ageInTicks * 0.8F) * 0.75F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.8F) * 0.35F;
            } else if (action == 5) {
                this.body.xRot = Mth.sin(ageInTicks * 0.45F) * 0.65F;
                this.head.xRot = -this.body.xRot * 0.7F;
                this.tail.xRot = -0.3F;
            } else if (action == 6) {
                this.head.yRot = Mth.sin(ageInTicks * 1.7F) * 0.18F;
                this.body.zRot = Mth.sin(ageInTicks * 1.1F) * 0.08F;
            }
        }

        if (entity instanceof DodoEntity dodo && dodo.isSleeping()) {
            this.body.xRot = 0.18F;
            this.head.xRot = 0.35F;
            this.neck.xRot = 0.12F;
            this.tail.yRot = 0.0F;
            this.leftFront.xRot = 0.9F;
            this.rightFront.xRot = -0.9F;
            this.leftBack.xRot = 0.85F;
            this.rightBack.xRot = -0.85F;
        }
        if (entity instanceof GranAlcaEntity granAlca && granAlca.isSleeping()) {
            this.body.xRot = 0.14F;
            this.head.xRot = 0.3F;
            this.neck.xRot = 0.12F;
            this.tail.yRot = 0.0F;
            this.leftFront.xRot = 0.8F;
            this.rightFront.xRot = -0.8F;
            this.leftBack.xRot = 0.75F;
            this.rightBack.xRot = -0.75F;
            this.leftWing.zRot = -0.08F;
            this.rightWing.zRot = 0.08F;
        }
        if (entity instanceof GranAlcaEntity granAlca && granAlca.isEating()) {
            float eatingCycle = Mth.sin(ageInTicks * 0.62F);
            this.body.xRot = 0.08F + Mth.sin(ageInTicks * 0.31F) * 0.06F;
            this.neck.xRot = 0.28F + eatingCycle * 0.24F;
            this.head.xRot = 0.35F - eatingCycle * 0.30F;
            this.tail.yRot = Mth.sin(ageInTicks * 0.45F) * 0.06F;
        }

        if (entity instanceof MaipEntity maip) {
            if (maip.isKnockedOut()) {
                this.body.xRot = 0.28F;
                this.neck.xRot = 0.42F;
                this.head.xRot = 0.35F;
                this.leftFront.xRot = 0.92F;
                this.rightFront.xRot = 0.92F;
                this.leftBack.xRot = 0.72F;
                this.rightBack.xRot = 0.72F;
                this.tail.yRot = 0.0F;
            } else if (maip.isRiderHit()) {
                this.body.xRot = -0.16F;
                this.neck.xRot = 0.2F;
                this.head.xRot = 0.34F;
                this.tail.yRot = Mth.sin(ageInTicks * 1.4F) * 0.08F;
            } else if (maip.isWakingUp()) {
                float wake = Mth.sin(ageInTicks * 0.16F);
                this.body.xRot = 0.18F - wake * 0.05F;
                this.neck.xRot = 0.38F - wake * 0.08F;
                this.head.xRot = 0.3F - wake * 0.1F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.2F) * 0.04F;
            } else if (maip.isRoaring()) {
                this.body.xRot = -0.08F;
                this.neck.xRot = -0.42F + Mth.sin(ageInTicks * 1.3F) * 0.08F;
                this.head.xRot = -0.72F + Mth.sin(ageInTicks * 1.6F) * 0.12F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.65F) * 0.18F;
            }
        }

        if (entity instanceof PostosuchusEntity postosuchus) {
            if (postosuchus.isSleeping()) {
                this.body.xRot = 0.2F;
                this.neck.xRot = 0.34F;
                this.head.xRot = 0.24F;
                this.leftFront.xRot = 0.82F;
                this.rightFront.xRot = 0.82F;
                this.leftBack.xRot = 0.74F;
                this.rightBack.xRot = 0.74F;
                this.tail.yRot = 0.0F;
            } else if (postosuchus.isRoaring()) {
                this.body.xRot = -0.1F;
                this.neck.xRot = -0.35F;
                this.head.xRot = -0.58F + Mth.sin(ageInTicks * 1.35F) * 0.08F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.55F) * 0.12F;
            } else if (postosuchus.isShaking()) {
                float shake = Mth.sin(ageInTicks * 4.1F);
                this.body.zRot = shake * 0.14F;
                this.neck.zRot = -shake * 0.18F;
                this.head.zRot = -shake * 0.22F;
                this.tail.zRot = shake * 0.16F;
            } else if (postosuchus.isRunningOnWater()) {
                this.body.xRot = -0.1F;
                this.neck.xRot = 0.1F;
                this.leftFront.xRot = -0.45F + Mth.sin(ageInTicks * 1.8F) * 0.18F;
                this.rightFront.xRot = 0.45F - Mth.sin(ageInTicks * 1.8F) * 0.18F;
                this.leftBack.xRot = 0.45F - Mth.sin(ageInTicks * 1.8F) * 0.18F;
                this.rightBack.xRot = -0.45F + Mth.sin(ageInTicks * 1.8F) * 0.18F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.7F) * 0.16F;
            }
        }

        if (entity instanceof LambeosaurusEntity lambeosaurus && lambeosaurus.isRiderHit()) {
            this.body.xRot = -0.12F;
            this.neck.xRot = 0.18F;
            this.head.xRot = 0.26F;
            this.tail.yRot = Mth.sin(ageInTicks * 1.2F) * 0.07F;
        }

        if (entity instanceof LambeosaurusEntity lambeosaurus) {
            if (lambeosaurus.isSleeping()) {
                this.body.xRot = 0.16F;
                this.head.xRot = 0.36F;
                this.neck.xRot = 0.2F;
                this.leftFront.xRot = 0.72F;
                this.rightFront.xRot = 0.72F;
                this.leftBack.xRot = 0.68F;
                this.rightBack.xRot = 0.68F;
                this.tail.yRot = 0.0F;
            } else if (lambeosaurus.isEating()) {
                float graze = Mth.sin(ageInTicks * 0.65F);
                this.body.xRot = 0.12F;
                this.neck.xRot = 0.32F + graze * 0.18F;
                this.head.xRot = 0.45F - graze * 0.35F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.25F) * 0.04F;
            } else if (lambeosaurus.isShaking()) {
                float shake = Mth.sin(ageInTicks * 3.8F);
                this.body.zRot = shake * 0.16F;
                this.neck.zRot = -shake * 0.2F;
                this.head.zRot = -shake * 0.24F;
                this.tail.zRot = shake * 0.18F;
            } else if (lambeosaurus.isRoaring()) {
                this.body.xRot = -0.08F;
                this.neck.xRot = -0.3F;
                this.head.xRot = -0.52F + Mth.sin(ageInTicks * 1.2F) * 0.08F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.5F) * 0.12F;
            }
        }

        if (entity instanceof AraEntity ara) {
            if (ara.isSleeping()) {
                this.body.xRot = 0.12F;
                this.head.xRot = 0.28F;
                this.neck.xRot = 0.12F;
                this.leftWing.zRot = -0.14F;
                this.rightWing.zRot = 0.14F;
                this.leftWing.xRot = 0.12F;
                this.rightWing.xRot = -0.12F;
                this.tail.yRot = 0.0F;
            } else if (ara.isAttached()) {
                this.body.xRot = 0.0F;
                this.head.xRot = -0.08F;
                this.leftWing.zRot = -0.12F;
                this.rightWing.zRot = 0.12F;
                this.leftWing.xRot = 0.0F;
                this.rightWing.xRot = 0.0F;
                this.tail.yRot = 0.0F;
            } else if (ara.isAirMode()) {
                float flap = Mth.sin(ageInTicks * 1.9F) * 0.48F;
                this.body.xRot = -0.12F;
                this.neck.xRot = 0.08F;
                this.head.xRot = 0.02F;
                this.leftWing.zRot = -0.2F - flap;
                this.rightWing.zRot = 0.2F + flap;
                this.leftWing.xRot = 0.1F + flap * 0.12F;
                this.rightWing.xRot = -0.1F - flap * 0.12F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.55F) * 0.08F;
            } else {
                this.body.xRot = 0.0F;
                this.neck.xRot = -0.04F;
                this.head.xRot = 0.0F;
                this.leftWing.zRot = -0.06F;
                this.rightWing.zRot = 0.06F;
                this.leftWing.xRot = 0.0F;
                this.rightWing.xRot = 0.0F;
                this.tail.yRot = Mth.sin(ageInTicks * 0.3F) * 0.04F;
            }
        }

        if (entity instanceof GallimimusEntity gallimimus && gallimimus.getBurrowPhase() != 0) {
            int phase = gallimimus.getBurrowPhase();
            this.tail.yRot = 0.0F;
            if (phase == 1) {
                this.body.xRot = 0.18F;
                this.neck.xRot = 0.9F;
                this.head.xRot = 0.75F;
                this.leftFront.xRot = 0.55F;
                this.rightFront.xRot = 0.55F;
            } else if (phase == 2) {
                this.root.y = 28.0F;
                this.body.xRot = 0.08F;
                this.neck.xRot = 1.2F;
                this.head.xRot = 0.95F;
                this.leftFront.xRot = 0.0F;
                this.rightFront.xRot = 0.0F;
                this.leftBack.xRot = 0.0F;
                this.rightBack.xRot = 0.0F;
            } else if (phase == 3) {
                this.root.y = 26.0F;
                this.body.xRot = 0.12F;
                this.neck.xRot = 0.25F;
                this.head.xRot = 0.1F;
                this.leftFront.xRot = 0.45F;
                this.rightFront.xRot = 0.45F;
            }
        }
    }

    public ModelPart getHeadPart() {
        return this.head;
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    private record Form(
            float bodyWidth, float bodyHeight, float bodyLength,
            float headWidth, float headHeight, float headLength,
            float neckLength, float tailLength, float legLength,
            float wingSpan, float shellWidth, float shellHeight, float shellLength,
            float beakLength
    ) {
        private float frontLegLength() {
            return this.legLength;
        }

        private float backLegLength() {
            return this.legLength * 1.2F;
        }

        private float legWidth() {
            return Math.max(2.0F, this.bodyWidth * 0.22F);
        }

        private float tailFinWidth() {
            return Math.max(3.0F, this.bodyWidth * 0.45F);
        }
    }
}
