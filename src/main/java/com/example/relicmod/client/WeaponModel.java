package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 몬스터가 손에 드는 3D 무기 모델 (긴 창 / 단검 / 큰 방망이).
 * 좌표는 '손잡이 = 원점, 날 끝 = 위(-y)' 기준이에요. 단위는 픽셀(1/16칸).
 */
public class WeaponModel extends Model {
    public enum Type { SPEAR, DAGGER, CLUB, STAFF }

    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(RelicMod.MODID, "weapons"), "main");
    public static final ResourceLocation TEXTURE =
            new ResourceLocation(RelicMod.MODID, "textures/entity/weapons.png");

    private final ModelPart root;
    private final ModelPart spear;
    private final ModelPart dagger;
    private final ModelPart club;
    private final ModelPart staff;

    public WeaponModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
        this.spear = root.getChild("spear");
        this.dagger = root.getChild("dagger");
        this.club = root.getChild("club");
        this.staff = root.getChild("staff");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // 긴 창: 길이 약 42px (고블린 키보다 길어요)
        PartDefinition spear = root.addOrReplaceChild("spear", CubeListBuilder.create(), PartPose.ZERO);
        spear.addOrReplaceChild("shaft", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-0.5F, -22.0F, -0.5F, 1.0F, 30.0F, 1.0F), PartPose.ZERO);
        spear.addOrReplaceChild("band", CubeListBuilder.create().texOffs(24, 0)
                .addBox(-1.0F, -23.0F, -1.0F, 2.0F, 1.0F, 2.0F), PartPose.ZERO);
        spear.addOrReplaceChild("head", CubeListBuilder.create().texOffs(8, 0)
                .addBox(-1.5F, -28.0F, -0.5F, 3.0F, 6.0F, 1.0F), PartPose.ZERO);
        spear.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(18, 0)
                .addBox(-0.5F, -31.0F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.ZERO);

        // 단검: 손잡이 + 날밑 + 날 + 끝
        PartDefinition dagger = root.addOrReplaceChild("dagger", CubeListBuilder.create(), PartPose.ZERO);
        dagger.addOrReplaceChild("grip", CubeListBuilder.create().texOffs(48, 0)
                .addBox(-0.5F, -1.0F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.ZERO);
        dagger.addOrReplaceChild("guard", CubeListBuilder.create().texOffs(52, 0)
                .addBox(-2.0F, -2.0F, -1.0F, 4.0F, 1.0F, 2.0F), PartPose.ZERO);
        dagger.addOrReplaceChild("blade", CubeListBuilder.create().texOffs(48, 8)
                .addBox(-1.0F, -11.0F, -0.5F, 2.0F, 9.0F, 1.0F), PartPose.ZERO);
        dagger.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(56, 8)
                .addBox(-0.5F, -13.0F, -0.5F, 1.0F, 2.0F, 1.0F), PartPose.ZERO);

        // 큰 방망이: 굵은 머리 + 쇠못 4개 (오크 체격에 맞게 큼직하게)
        PartDefinition club = root.addOrReplaceChild("club", CubeListBuilder.create(), PartPose.ZERO);
        club.addOrReplaceChild("handle", CubeListBuilder.create().texOffs(32, 0)
                .addBox(-1.5F, -2.0F, -1.5F, 3.0F, 10.0F, 3.0F), PartPose.ZERO);
        club.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 36)
                .addBox(-3.0F, -12.0F, -3.0F, 6.0F, 10.0F, 6.0F), PartPose.ZERO);
        club.addOrReplaceChild("stud_l", CubeListBuilder.create().texOffs(32, 20)
                .addBox(-4.0F, -9.0F, -1.0F, 1.0F, 2.0F, 2.0F), PartPose.ZERO);
        club.addOrReplaceChild("stud_r", CubeListBuilder.create().texOffs(32, 20)
                .addBox(3.0F, -9.0F, -1.0F, 1.0F, 2.0F, 2.0F), PartPose.ZERO);
        club.addOrReplaceChild("stud_f", CubeListBuilder.create().texOffs(32, 20)
                .addBox(-1.0F, -9.0F, -4.0F, 2.0F, 2.0F, 1.0F), PartPose.ZERO);
        club.addOrReplaceChild("stud_b", CubeListBuilder.create().texOffs(32, 20)
                .addBox(-1.0F, -9.0F, 3.0F, 2.0F, 2.0F, 1.0F), PartPose.ZERO);

        // 주술사 지팡이: 긴 자루 + 뼈 갈래 + 빛나는 보라 수정
        PartDefinition staff = root.addOrReplaceChild("staff", CubeListBuilder.create(), PartPose.ZERO);
        staff.addOrReplaceChild("shaft", CubeListBuilder.create().texOffs(44, 20)
                .addBox(-0.5F, -24.0F, -0.5F, 1.0F, 30.0F, 1.0F), PartPose.ZERO);
        staff.addOrReplaceChild("band", CubeListBuilder.create().texOffs(56, 28)
                .addBox(-1.0F, -20.0F, -1.0F, 2.0F, 1.0F, 2.0F), PartPose.ZERO);
        staff.addOrReplaceChild("prong_l", CubeListBuilder.create().texOffs(52, 28)
                .addBox(-2.5F, -27.0F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.ZERO);
        staff.addOrReplaceChild("prong_r", CubeListBuilder.create().texOffs(52, 28)
                .addBox(1.5F, -27.0F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.ZERO);
        staff.addOrReplaceChild("crystal", CubeListBuilder.create().texOffs(52, 20)
                .addBox(-1.5F, -29.0F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    /** 들고 있는 아이템이 우리 무기라면 해당 종류, 아니면 null */
    public static Type typeOf(ItemStack stack) {
        Item item = stack.getItem();
        if (item == ModItems.GOBLIN_SPEAR.get()) return Type.SPEAR;
        if (item == ModItems.GOBLIN_DAGGER.get()) return Type.DAGGER;
        if (item == ModItems.GOBLIN_CLUB.get()) return Type.CLUB;
        if (item == ModItems.GOBLIN_STAFF.get()) return Type.STAFF;
        return null;
    }

    public void renderWeapon(Type type, PoseStack poseStack, VertexConsumer buffer, int light, int overlay) {
        this.spear.visible = type == Type.SPEAR;
        this.dagger.visible = type == Type.DAGGER;
        this.club.visible = type == Type.CLUB;
        this.staff.visible = type == Type.STAFF;
        this.root.render(poseStack, buffer, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
