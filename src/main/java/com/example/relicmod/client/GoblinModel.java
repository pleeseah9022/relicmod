package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.entity.AbstractGoblin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** 고블린(작은 체형)과 오크(덩치 큰 체형) 모델 + 구부정하고 날렵한 애니메이션 */
public class GoblinModel<T extends AbstractGoblin> extends EntityModel<T> implements ArmedModel {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(RelicMod.MODID, "goblin"), "main");
    public static final ModelLayerLocation ORC_LAYER =
            new ModelLayerLocation(new ResourceLocation(RelicMod.MODID, "orc"), "main");
    public static final ModelLayerLocation THROWER_LAYER =
            new ModelLayerLocation(new ResourceLocation(RelicMod.MODID, "goblin_thrower"), "main");
    public static final ModelLayerLocation ROGUE_LAYER =
            new ModelLayerLocation(new ResourceLocation(RelicMod.MODID, "goblin_rogue"), "main");
    public static final ModelLayerLocation SHAMAN_LAYER =
            new ModelLayerLocation(new ResourceLocation(RelicMod.MODID, "goblin_shaman"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart rightEar;
    private final ModelPart leftEar;
    private final ModelPart bandTail;   // 머리띠 꼬리 (투창)
    private final ModelPart scarfTail;  // 목도리 꼬리 (단검)
    private final ModelPart skirt;      // 로브 자락 (주술사)
    private final ModelPart loin;       // 허리천

    private final boolean heavy;
    private final float baseLean;
    private final float legSpeed;
    private final float legAmp;

    private final float headBaseY, headBaseZ, armBaseY, armBaseZ;
    private final float rightEarBase, leftEarBase;

    public GoblinModel(ModelPart root, boolean heavy) {
        this.root = root;
        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
        this.rightEar = this.head.getChild("right_ear");
        this.leftEar = this.head.getChild("left_ear");
        this.bandTail = this.head.hasChild("band_tail") ? this.head.getChild("band_tail") : null;
        this.scarfTail = this.body.hasChild("scarf_tail") ? this.body.getChild("scarf_tail") : null;
        this.skirt = this.body.hasChild("skirt") ? this.body.getChild("skirt") : null;
        this.loin = this.body.hasChild("loin") ? this.body.getChild("loin") : null;

        this.heavy = heavy;
        this.baseLean = heavy ? 0.15F : 0.35F;      // 몸을 앞으로 숙이는 정도
        this.legSpeed = heavy ? 0.55F : 0.85F;      // 고블린은 종종걸음, 오크는 쿵쿵
        this.legAmp = heavy ? 1.2F : 1.6F;

        this.headBaseY = this.head.y;
        this.headBaseZ = this.head.z;
        this.armBaseY = this.rightArm.y;
        this.armBaseZ = this.rightArm.z;
        this.rightEarBase = this.rightEar.zRot;
        this.leftEarBase = this.leftEar.zRot;
    }

    /** 고블린: 큰 머리, 뾰족한 귀, 긴 매부리코, 긴 팔 (몸통 기준점은 엉덩이) */
    public static LayerDefinition createBodyLayer() {
        return createVariantLayer("goblin");
    }

    /** 고블린 기본 체형 + 종류별 장식 (variant: goblin / thrower / rogue / shaman) */
    public static LayerDefinition createVariantLayer(String variant) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F),
                PartPose.offset(0.0F, 8.5F, -1.0F));
        head.addOrReplaceChild("right_ear",
                CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -1.5F, -0.5F, 4.0F, 3.0F, 1.0F),
                PartPose.offsetAndRotation(-4.0F, -4.0F, 0.0F, 0.0F, 0.0F, 0.5F));
        head.addOrReplaceChild("left_ear",
                CubeListBuilder.create().texOffs(44, 0).addBox(0.0F, -1.5F, -0.5F, 4.0F, 3.0F, 1.0F),
                PartPose.offsetAndRotation(4.0F, -4.0F, 0.0F, 0.0F, 0.0F, -0.5F));
        head.addOrReplaceChild("nose",
                CubeListBuilder.create().texOffs(32, 8).addBox(-1.0F, -4.0F, -6.0F, 2.0F, 3.0F, 2.0F),
                PartPose.ZERO);

        // 몸통: 기준점을 엉덩이(y=17)로 두고 위로 9칸 → 앞으로 숙이는 자세를 만들 수 있어요
        root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(16, 16).addBox(-3.5F, -9.0F, -2.0F, 7.0F, 9.0F, 4.0F),
                PartPose.offset(0.0F, 17.0F, 0.0F));
        root.addOrReplaceChild("right_arm",
                CubeListBuilder.create().texOffs(40, 16).addBox(-2.0F, -1.0F, -1.5F, 3.0F, 9.0F, 3.0F),
                PartPose.offset(-4.5F, 9.5F, 0.0F));
        root.addOrReplaceChild("left_arm",
                CubeListBuilder.create().texOffs(40, 32).addBox(-1.0F, -1.0F, -1.5F, 3.0F, 9.0F, 3.0F),
                PartPose.offset(4.5F, 9.5F, 0.0F));
        root.addOrReplaceChild("right_leg",
                CubeListBuilder.create().texOffs(0, 16).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 7.0F, 3.0F),
                PartPose.offset(-2.0F, 17.0F, 0.0F));
        root.addOrReplaceChild("left_leg",
                CubeListBuilder.create().texOffs(0, 32).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 7.0F, 3.0F),
                PartPose.offset(2.0F, 17.0F, 0.0F));

        decorate(root, variant);
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** 오크: 넓은 어깨와 굵은 팔, 작은 머리, 엄니, 어깨 갑옷 */
    /** 종류별 장식 큐브. 텍스처의 x 64 이상 영역(128x128)을 사용해요 */
    private static void decorate(PartDefinition root, String variant) {
        PartDefinition head = root.getChild("head");
        PartDefinition body = root.getChild("body");

        // 공통: 왼쪽 귀 끝에 매달린 귀걸이
        head.getChild("left_ear").addOrReplaceChild("ear_ring", CubeListBuilder.create().texOffs(64, 20)
                .addBox(2.5F, 1.5F, -0.5F, 1.0F, 2.0F, 1.0F), PartPose.ZERO);

        if (!variant.equals("shaman")) { // 허리천 (몸이 걸을 때 흔들려요)
            body.addOrReplaceChild("loin", CubeListBuilder.create().texOffs(64, 12)
                    .addBox(-3.0F, 0.0F, 0.0F, 6.0F, 6.0F, 1.0F), PartPose.offset(0.0F, 0.0F, -2.5F));
        }

        switch (variant) {
            case "goblin" -> { // 뼈 목걸이 + 이빨 펜던트
                body.addOrReplaceChild("necklace", CubeListBuilder.create().texOffs(64, 0)
                        .addBox(-3.5F, -9.5F, -2.5F, 7.0F, 1.0F, 5.0F), PartPose.ZERO);
                body.addOrReplaceChild("pendant", CubeListBuilder.create().texOffs(64, 8)
                        .addBox(-1.0F, -8.5F, -3.0F, 2.0F, 2.0F, 1.0F), PartPose.ZERO);
            }
            case "thrower" -> { // 등의 화살통(창통) + 휘날리는 머리띠 매듭
                body.addOrReplaceChild("quiver", CubeListBuilder.create().texOffs(64, 24)
                        .addBox(-1.5F, -9.0F, 2.0F, 3.0F, 8.0F, 3.0F), PartPose.rotation(0.15F, 0.0F, 0.0F));
                head.addOrReplaceChild("knot", CubeListBuilder.create().texOffs(80, 24)
                        .addBox(-1.0F, -4.0F, 4.0F, 2.0F, 2.0F, 1.0F), PartPose.ZERO);
                head.addOrReplaceChild("band_tail", CubeListBuilder.create().texOffs(88, 24)
                        .addBox(-0.5F, 0.0F, 0.0F, 1.0F, 4.0F, 1.0F), PartPose.offset(0.0F, -3.0F, 4.5F));
            }
            case "rogue" -> { // 목도리 + 휘날리는 목도리 꼬리 + 허리 주머니
                head.addOrReplaceChild("scarf", CubeListBuilder.create().texOffs(64, 36)
                        .addBox(-4.5F, -1.5F, -3.5F, 9.0F, 2.0F, 7.0F), PartPose.ZERO);
                body.addOrReplaceChild("scarf_tail", CubeListBuilder.create().texOffs(100, 36)
                        .addBox(-1.0F, 0.0F, 0.0F, 2.0F, 9.0F, 1.0F), PartPose.offset(0.0F, -8.0F, 2.0F));
                body.addOrReplaceChild("pouch_l", CubeListBuilder.create().texOffs(64, 48)
                        .addBox(3.0F, -3.0F, -1.0F, 2.0F, 3.0F, 2.0F), PartPose.ZERO);
                body.addOrReplaceChild("pouch_r", CubeListBuilder.create().texOffs(64, 48)
                        .addBox(-5.0F, -3.0F, -1.0F, 2.0F, 3.0F, 2.0F), PartPose.ZERO);
            }
            case "shaman" -> { // 가면 뿔 + 구슬 목걸이/해골 부적 + 흔들리는 로브 자락
                head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(108, 0)
                        .addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(2.0F, -8.0F, 0.0F, 0.0F, 0.0F, -0.35F));
                head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(108, 0)
                        .addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(-2.0F, -8.0F, 0.0F, 0.0F, 0.0F, 0.35F));
                body.addOrReplaceChild("beads", CubeListBuilder.create().texOffs(64, 0)
                        .addBox(-3.5F, -9.5F, -2.5F, 7.0F, 1.0F, 5.0F), PartPose.ZERO);
                body.addOrReplaceChild("charm", CubeListBuilder.create().texOffs(96, 56)
                        .addBox(-1.0F, -8.5F, -3.0F, 2.0F, 2.0F, 1.0F), PartPose.ZERO);
                body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(64, 56)
                        .addBox(-4.0F, 0.0F, -3.0F, 8.0F, 7.0F, 6.0F), PartPose.ZERO);
            }
            default -> { }
        }
    }

    /** 오크 장식: 털 목깃, 허리 해골, 어깨 가시 */
    private static void decorateOrc(PartDefinition root) {
        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(64, 0)
                .addBox(-6.0F, -10.0F, -3.5F, 12.0F, 2.0F, 7.0F), PartPose.ZERO);
        body.addOrReplaceChild("belt_skull", CubeListBuilder.create().texOffs(64, 12)
                .addBox(-1.5F, -2.0F, -3.5F, 3.0F, 3.0F, 1.0F), PartPose.ZERO);

        PartDefinition rp = root.getChild("right_arm").getChild("right_pauldron");
        rp.addOrReplaceChild("spike_r1", CubeListBuilder.create().texOffs(64, 20)
                .addBox(-2.5F, -6.0F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.ZERO);
        rp.addOrReplaceChild("spike_r2", CubeListBuilder.create().texOffs(64, 20)
                .addBox(-0.5F, -6.0F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.ZERO);
        PartDefinition lp = root.getChild("left_arm").getChild("left_pauldron");
        lp.addOrReplaceChild("spike_l1", CubeListBuilder.create().texOffs(64, 20)
                .addBox(-0.5F, -6.0F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.ZERO);
        lp.addOrReplaceChild("spike_l2", CubeListBuilder.create().texOffs(64, 20)
                .addBox(1.5F, -6.0F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.ZERO);
    }

    public static LayerDefinition createOrcLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F),
                PartPose.offset(0.0F, 8.0F, -2.0F));
        head.addOrReplaceChild("right_tusk",
                CubeListBuilder.create().texOffs(32, 0).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 2.0F, 1.0F),
                PartPose.offset(-2.5F, -1.5F, -4.3F));
        head.addOrReplaceChild("left_tusk",
                CubeListBuilder.create().texOffs(32, 0).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 2.0F, 1.0F),
                PartPose.offset(2.5F, -1.5F, -4.3F));
        head.addOrReplaceChild("right_ear",
                CubeListBuilder.create().texOffs(40, 0).addBox(-3.0F, -1.5F, -0.5F, 3.0F, 3.0F, 1.0F),
                PartPose.offsetAndRotation(-4.0F, -4.0F, 0.0F, 0.0F, 0.0F, 0.3F));
        head.addOrReplaceChild("left_ear",
                CubeListBuilder.create().texOffs(48, 0).addBox(0.0F, -1.5F, -0.5F, 3.0F, 3.0F, 1.0F),
                PartPose.offsetAndRotation(4.0F, -4.0F, 0.0F, 0.0F, 0.0F, -0.3F));

        root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(16, 16).addBox(-5.0F, -9.0F, -3.0F, 10.0F, 9.0F, 6.0F),
                PartPose.offset(0.0F, 16.0F, 0.0F));

        PartDefinition rightArm = root.addOrReplaceChild("right_arm",
                CubeListBuilder.create().texOffs(48, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
                PartPose.offset(-6.0F, 9.0F, 0.0F));
        rightArm.addOrReplaceChild("right_pauldron",
                CubeListBuilder.create().texOffs(20, 40).addBox(-3.5F, -3.0F, -2.5F, 5.0F, 2.0F, 5.0F),
                PartPose.ZERO);
        PartDefinition leftArm = root.addOrReplaceChild("left_arm",
                CubeListBuilder.create().texOffs(48, 32).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
                PartPose.offset(6.0F, 9.0F, 0.0F));
        leftArm.addOrReplaceChild("left_pauldron",
                CubeListBuilder.create().texOffs(20, 40).addBox(-1.5F, -3.0F, -2.5F, 5.0F, 2.0F, 5.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("right_leg",
                CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 8.0F, 4.0F),
                PartPose.offset(-3.0F, 16.0F, 0.0F));
        root.addOrReplaceChild("left_leg",
                CubeListBuilder.create().texOffs(0, 32).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 8.0F, 4.0F),
                PartPose.offset(3.0F, 16.0F, 0.0F));

        decorateOrc(root);
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        final float pi = (float) Math.PI;
        final int style = entity.getArmStyle();
        final boolean aggressive = entity.isAggressive();

        // ---- 자세: 구부정하게 숙인 몸 (공격 중이거나 웅크리는 종류는 더 숙임) ----
        float lean = this.baseLean + (aggressive ? 0.12F : 0.0F) + (style == 2 ? 0.2F : 0.0F)
                + (entity.isPickingUp() ? 0.75F : 0.0F)   // 돌 줍느라 허리를 깊이 숙임
                + Mth.sin(ageInTicks * 0.1F) * 0.02F;          // 숨쉬기
        float dy = 9.0F - 9.0F * Mth.cos(lean);                 // 숙이면 어깨가 내려가고
        float dz = -9.0F * Mth.sin(lean);                       // 앞으로 나와요
        this.body.xRot = lean;
        this.head.y = this.headBaseY + dy;
        this.head.z = this.headBaseZ + dz;
        this.rightArm.y = this.armBaseY + dy;
        this.rightArm.z = this.armBaseZ + dz;
        this.leftArm.y = this.armBaseY + dy;
        this.leftArm.z = this.armBaseZ + dz;

        // ---- 머리: 숙인 만큼 시선을 올리고, 가만히 있을 땐 두리번 ----
        float idleLook = aggressive ? 0.0F : Mth.sin(ageInTicks * 0.07F) * 0.1F;
        this.head.yRot = netHeadYaw * (pi / 180F) + idleLook;
        this.head.xRot = headPitch * (pi / 180F) - lean * 0.7F;

        // ---- 귀: 평소엔 씰룩, 싸울 때는 뒤로 눕힘 ----
        float twitch = Mth.sin(ageInTicks * 0.15F) * 0.08F;
        float pinned = aggressive ? 0.4F : 0.0F;
        this.rightEar.zRot = this.rightEarBase - pinned + twitch;
        this.leftEar.zRot = this.leftEarBase + pinned - twitch;

        // ---- 다리: 종종걸음 + 통통 튀는 몸 + 좌우로 뒤뚱 ----
        float swing = limbSwing * this.legSpeed;
        this.rightLeg.xRot = Mth.cos(swing) * this.legAmp * limbSwingAmount;
        this.leftLeg.xRot = Mth.cos(swing + pi) * this.legAmp * limbSwingAmount;
        this.root.y = -Mth.abs(Mth.cos(swing)) * (this.heavy ? 0.8F : 1.8F) * limbSwingAmount;
        this.root.zRot = Mth.sin(swing) * (this.heavy ? 0.03F : 0.08F) * limbSwingAmount;

        // ---- 팔 ----
        float armPump = this.heavy ? 1.0F : 1.5F;
        float rightPump = Mth.cos(swing + pi) * armPump * limbSwingAmount;
        float leftPump = Mth.cos(swing) * armPump * limbSwingAmount;
        float sway = Mth.cos(ageInTicks * 0.09F) * 0.05F;

        if (entity.isPickingUp()) {
            // 허리를 숙이고 두 팔을 앞쪽 바닥으로 뻗어 돌을 줍는 자세
            this.rightArm.xRot = -0.5F;
            this.leftArm.xRot = -0.5F;
            this.rightArm.zRot = 0.2F;
            this.leftArm.zRot = -0.2F;
        } else if (entity.isWindingUp()) {
            // 오크 내려치기 예고: 두 팔을 머리 위로 번쩍
            this.rightArm.xRot = -2.9F + Mth.cos(ageInTicks * 1.2F) * 0.06F;
            this.leftArm.xRot = -2.9F - Mth.cos(ageInTicks * 1.2F) * 0.06F;
            this.rightArm.zRot = 0.15F;
            this.leftArm.zRot = -0.15F;
        } else if (style == 4) {
            int cast = entity.getCastType();
            if (cast == 2) {            // 저주: 지팡이를 앞으로 겨눔
                this.rightArm.xRot = -1.5F;
                this.leftArm.xRot = -0.4F;
                this.rightArm.zRot = 0.1F;
                this.leftArm.zRot = -0.3F;
            } else if (cast == 4) {     // 방어: 두 팔로 밀어냄
                this.rightArm.xRot = -1.3F;
                this.leftArm.xRot = -1.3F;
                this.rightArm.zRot = 0.4F;
                this.leftArm.zRot = -0.4F;
            } else if (aggressive) {    // 대기: 지팡이를 짚고 다른 손은 흔듦
                this.rightArm.xRot = -0.5F + Mth.sin(ageInTicks * 0.3F) * 0.05F;
                this.leftArm.xRot = -0.8F + Mth.sin(ageInTicks * 0.5F) * 0.15F;
                this.rightArm.zRot = 0.1F;
                this.leftArm.zRot = -0.3F;
            } else {
                this.rightArm.xRot = rightPump * 0.5F - 0.1F;
                this.leftArm.xRot = leftPump;
                this.rightArm.zRot = 0.05F + sway;
                this.leftArm.zRot = -0.05F - sway;
            }
        } else if (style == 1) {
            // 투창: 던질 준비로 오른팔을 위로 젖히고, 왼팔은 균형을 잡아요
            this.rightArm.xRot = aggressive ? -2.0F + Mth.sin(ageInTicks * 0.3F) * 0.05F : rightPump;
            this.leftArm.xRot = aggressive ? -0.9F : leftPump;
            this.rightArm.zRot = 0.1F;
            this.leftArm.zRot = aggressive ? -0.35F : -0.05F - sway;
        } else if (style == 2) {
            // 단검: 몸을 낮추고 칼 든 팔은 앞으로, 다른 팔은 옆으로 벌려 균형
            this.rightArm.xRot = aggressive ? -1.1F + Mth.sin(ageInTicks * 0.8F) * 0.12F : rightPump;
            this.leftArm.xRot = aggressive ? -0.4F : leftPump;
            this.rightArm.zRot = 0.1F;
            this.leftArm.zRot = aggressive ? -0.6F : -0.05F - sway;
        } else if (style == 3) {
            // 방망이: 어깨에 걸치듯 들고 느긋하게 걷는 팔
            this.rightArm.xRot = (aggressive ? -0.9F : -0.2F) + rightPump * 0.3F;
            this.leftArm.xRot = leftPump;
            this.rightArm.zRot = aggressive ? 0.1F : 0.25F;
            this.leftArm.zRot = -0.1F - sway;
        } else if (aggressive) {
            // 기본 고블린: 굳은 팔 대신, 구부린 팔을 번갈아 휘적휘적
            this.rightArm.xRot = -0.9F + rightPump * 0.5F + Mth.sin(ageInTicks * 0.7F) * 0.15F;
            this.leftArm.xRot = -0.9F + leftPump * 0.5F - Mth.sin(ageInTicks * 0.7F) * 0.15F;
            this.rightArm.zRot = 0.3F;
            this.leftArm.zRot = -0.3F;
        } else {
            this.rightArm.xRot = rightPump;
            this.leftArm.xRot = leftPump;
            this.rightArm.zRot = 0.05F + sway;
            this.leftArm.zRot = -0.05F - sway;
        }

        // ---- 피격 반응: 맞으면 몸을 뒤로 젖히고 팔을 퍼덕임 ----
        float flinch = entity.hurtTime > 0 ? entity.hurtTime / 10.0F : 0.0F;
        if (flinch > 0.0F) {
            this.body.xRot -= flinch * 0.45F;
            this.head.xRot -= flinch * 0.35F;
            this.rightArm.zRot += flinch * 0.5F;
            this.leftArm.zRot -= flinch * 0.5F;
        }

        // ---- 한가할 땐 머리를 갸웃거리는 버릇 ----
        float fidget = Mth.sin(ageInTicks * 0.031F) * Mth.sin(ageInTicks * 0.017F);
        this.head.zRot = aggressive ? 0.0F : fidget * 0.18F;

        // ---- 장식이 걸음/숨결에 맞춰 흔들림 (관성으로 뒤로 쏠림) ----
        float wind = limbSwingAmount;
        if (this.bandTail != null) {
            this.bandTail.xRot = 0.3F + wind * 0.7F + Mth.sin(ageInTicks * 0.15F) * 0.15F;
            this.bandTail.zRot = Mth.sin(ageInTicks * 0.1F) * 0.12F;
        }
        if (this.scarfTail != null) {
            this.scarfTail.xRot = 0.15F + wind * 0.9F + Mth.sin(ageInTicks * 0.2F) * 0.1F;
        }
        if (this.skirt != null) {
            this.skirt.xRot = Mth.cos(swing) * 0.25F * wind + Mth.sin(ageInTicks * 0.1F) * 0.03F;
        }
        if (this.loin != null) {
            this.loin.xRot = Mth.abs(Mth.cos(swing)) * 0.3F * wind + Mth.sin(ageInTicks * 0.1F) * 0.03F;
        }

        // 공격 동작: 종류와 행동(던지기/찌르기/내리찍기)에 따라 달라요
        if (this.attackTime > 0.0F) {
            float s = Mth.sin(this.attackTime * pi);
            float ease = this.attackTime * this.attackTime * (3.0F - 2.0F * this.attackTime);
            if (style == 1) {
                if (entity.isThrowSwing()) {
                    this.rightArm.xRot += s * 2.2F;            // 젖힌 팔을 앞으로 힘껏 휘두름
                } else {
                    this.rightArm.xRot -= s * 0.4F;            // 찌르기: 팔은 앞으로 곧게
                }
            } else if (style == 2) {
                this.rightArm.xRot -= s * 1.0F;            // 베기
                this.leftArm.xRot += s * 0.8F;             // 반대 팔은 균형을 잡으며 뒤로
            } else if (style == 3) {
                this.rightArm.xRot = Mth.lerp(ease, -2.6F, 0.3F);  // 두 팔로 방망이를 내리찍음
                this.leftArm.xRot = Mth.lerp(ease, -2.6F, 0.2F);
            } else {
                this.rightArm.xRot -= s * 1.2F;
            }
        }
    }

    // 손에 든 아이템이 팔 위치에 그려지도록
    @Override
    public void translateToHand(HumanoidArm arm, PoseStack poseStack) {
        this.root.translateAndRotate(poseStack); // 통통 튀는 몸의 움직임도 따라가도록
        (arm == HumanoidArm.RIGHT ? this.rightArm : this.leftArm).translateAndRotate(poseStack);
    }

    public ModelPart getRightArm() {
        return this.rightArm;
    }

    public boolean isHeavy() {
        return this.heavy;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
