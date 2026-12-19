package com.example.relicmod.effect;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.joml.Vector3f;

/** 속박: 사슬에 묶여 걷지도 뛰지도 못해요 (공격은 할 수 있어요). 점프는 BindingEvents에서 막아요 */
public class BindingEffect extends MobEffect {
    public BindingEffect() {
        super(MobEffectCategory.HARMFUL, 0x4F7A2B);
        // 이동 속도를 완전히 0으로 (달리기 보너스가 붙어도 0에 곱해져서 0)
        this.addAttributeModifier(Attributes.MOVEMENT_SPEED, "7f6b1d3a-5c1e-4b7e-9a52-3d2f6c8e1a90",
                -1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.addAttributeModifier(Attributes.FLYING_SPEED, "b21c8e47-0d5a-4f63-8c19-6a7e2d9f4b35",
                -1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 4 == 0;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level() instanceof ServerLevel level) {   // 발목을 감은 덩굴/잎사귀
            double w = entity.getBbWidth() * 0.4D;   // 몸을 감은 쇠사슬에서 반짝이는 먼지
            level.sendParticles(new DustParticleOptions(new Vector3f(0.62F, 0.64F, 0.70F), 0.9F),
                    entity.getX(), entity.getY() + entity.getBbHeight() * 0.5D, entity.getZ(),
                    2, w, entity.getBbHeight() * 0.4D, w, 0.0D);
        }
    }
}
