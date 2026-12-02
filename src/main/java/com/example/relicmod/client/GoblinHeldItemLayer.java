package com.example.relicmod.client;

import com.example.relicmod.entity.AbstractGoblin;
import com.example.relicmod.entity.GoblinBrute;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 고블린이 손에 든 물건을 그려요.
 *  - 우리 무기(창/단검/방망이)는 전용 3D 모델로, 상황별 자세와 동작을 직접 계산해서 그려요
 *  - 그 밖의 아이템은 바닐라 방식으로 그려요
 *
 * 자세는 '기울기 tilt'로 정해요: 0 = 위, π/2 = 정면(수평), π = 아래, 음수 = 뒤로 젖힘.
 * 팔의 회전은 빼고 계산하므로 팔 모션과 상관없이 무기가 원하는 각도를 유지해요.
 */
public class GoblinHeldItemLayer<T extends AbstractGoblin> extends RenderLayer<T, GoblinModel<T>> {
    private static final float PI = (float) Math.PI;

    private final ItemInHandRenderer itemRenderer;
    private final WeaponModel weapons;

    public GoblinHeldItemLayer(RenderLayerParent<T, GoblinModel<T>> parent,
                               ItemInHandRenderer itemRenderer, WeaponModel weapons) {
        super(parent);
        this.itemRenderer = itemRenderer;
        this.weapons = weapons;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T entity,
                       float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        ItemStack stack = entity.getMainHandItem();
        if (stack.isEmpty()) return;

        WeaponModel.Type type = WeaponModel.typeOf(stack);
        if (type == null) {
            renderVanilla(poseStack, buffer, packedLight, entity, stack);
            return;
        }

        float p = entity.getAttackAnim(partialTicks);          // 휘두르는 진행도 0~1 (안 휘두르면 0)
        boolean aggressive = entity.isAggressive();
        boolean thrown = entity.isThrowSwing();

        float tilt;
        float thrust = 0.0F;                                    // 날 방향으로 쭉 내미는 거리(px)

        switch (type) {
            case SPEAR -> {
                if (p > 0.0F && thrown) {
                    if (p > 0.5F) return;                       // 던진 뒤에는 손에서 사라짐
                    float q = p / 0.5F;
                    tilt = Mth.lerp(q * q, -0.9F, 1.4F);        // 어깨 뒤로 젖혔다가 앞으로 휙
                } else if (p > 0.0F) {
                    tilt = 1.5F;                                 // 찌르기: 정면으로 쭉
                    thrust = Mth.sin(p * PI) * 12.0F;
                } else if (aggressive) {
                    tilt = 1.0F + Mth.sin(ageInTicks * 0.3F) * 0.04F; // 적을 겨눈 자세
                } else {
                    tilt = 0.3F;                                 // 세워서 들고 다님
                }
            }
            case DAGGER -> {
                if (p > 0.0F) {
                    float ease = p * p * (3.0F - 2.0F * p);
                    tilt = Mth.lerp(ease, 0.4F, 2.2F);          // 위에서 아래로 베기
                    thrust = Mth.sin(p * PI) * 4.0F;
                } else if (aggressive) {
                    tilt = 1.3F + Mth.sin(ageInTicks * 0.8F) * 0.1F;  // 쉴 새 없이 까딱
                } else {
                    tilt = 1.9F;                                 // 낮게 늘어뜨림
                }
            }
            case STAFF -> {
                int cast = entity.getCastType();
                if (cast == 1) {
                    tilt = -0.2F;                                // 투지: 높이 치켜듦
                } else if (cast == 2) {
                    tilt = 1.2F;                                 // 저주: 상대를 겨눔
                } else if (cast == 3) {
                    tilt = 1.7F;                                 // 소환: 앞쪽 땅을 향해
                } else if (cast == 4) {
                    tilt = 1.0F;                                 // 방어: 앞으로 쭉
                } else if (p > 0.0F) {
                    float ease = p * p * (3.0F - 2.0F * p);
                    tilt = Mth.lerp(ease, 0.2F, 2.0F);           // 후려치기
                } else if (aggressive) {
                    tilt = 0.5F;
                } else {
                    tilt = 0.12F;                                // 세워서 짚고 다님
                }
            }
            default -> { // CLUB
                if (entity instanceof GoblinBrute brute && brute.getBoulderStage() != 0) return; // 바위를 들 땐 방망이 내려놓음
                if (entity.isWindingUp()) {
                    tilt = -0.1F;                                // 머리 위로 번쩍
                } else if (entity.isPickingUp()) {
                    tilt = 2.4F;
                } else if (p > 0.0F) {
                    float ease = p * p * (3.0F - 2.0F * p);
                    tilt = Mth.lerp(ease, -0.5F, 2.3F);         // 내리찍기
                } else if (aggressive) {
                    tilt = 0.5F;
                } else {
                    tilt = 2.2F;                                 // 앞쪽 비스듬히 낮게 (팔과 겹치지 않게)
                }
            }
        }

        GoblinModel<T> model = this.getParentModel();
        boolean heavy = model.isHeavy();

        poseStack.pushPose();
        model.translateToHand(HumanoidArm.RIGHT, poseStack);
        // 손 위치 (팔 기준점에서 손까지)
        poseStack.translate((heavy ? -1.0F : -0.5F) / 16.0F, (heavy ? 10.0F : 8.0F) / 16.0F, 0.0F);
        poseStack.mulPose(Axis.XP.rotation(tilt - model.getRightArm().xRot));
        // 쥐는 위치: 방망이는 손이 머리가 아닌 손잡이 아래쪽을 잡도록 무기를 위로 밀어요
        float grip = type == WeaponModel.Type.CLUB ? 5.0F : 0.0F;
        poseStack.translate(0.0F, (-thrust - grip) / 16.0F, 0.0F);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(WeaponModel.TEXTURE));
        this.weapons.renderWeapon(type, poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    /** 훔친 아이템 등 우리 무기가 아닌 것은 바닐라 방식으로 */
    private void renderVanilla(PoseStack poseStack, MultiBufferSource buffer, int light, T entity, ItemStack stack) {
        poseStack.pushPose();
        this.getParentModel().translateToHand(HumanoidArm.RIGHT, poseStack);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate(1.0F / 16.0F, 0.125F, -0.625F);
        this.itemRenderer.renderItem(entity, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                false, poseStack, buffer, light);
        poseStack.popPose();
    }
}
