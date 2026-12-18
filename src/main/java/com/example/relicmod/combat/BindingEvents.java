package com.example.relicmod.combat;

import com.example.relicmod.RelicMod;
import com.example.relicmod.registry.ModEffects;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 속박 중에는 점프도 못 해요 (이동 속도는 효과의 속성 수정으로 0이 돼요) */
@Mod.EventBusSubscriber(modid = RelicMod.MODID)
public class BindingEvents {
    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity().hasEffect(ModEffects.BINDING.get())) {
            Vec3 v = event.getEntity().getDeltaMovement();
            event.getEntity().setDeltaMovement(v.x, Math.min(0.0D, v.y), v.z);
        }
    }
}
