package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.ShakeState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 오크 고블린이 땅을 내려치면 가까운 플레이어의 화면이 흔들려요 */
@Mod.EventBusSubscriber(modid = RelicMod.MODID, value = Dist.CLIENT)
public class CameraShakeHandler {

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (ShakeState.ticksLeft <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) return;

        double dist = player.position().distanceTo(ShakeState.origin);
        float intensity = (float) Math.max(0.0, 1.0 - dist / 18.0)
                * ((float) ShakeState.ticksLeft / (float) ShakeState.duration);
        if (intensity <= 0.0F) return;

        float time = mc.level.getGameTime() + (float) event.getPartialTick();
        event.setPitch(event.getPitch() + Mth.sin(time * 2.7F) * intensity * 3.0F);
        event.setYaw(event.getYaw() + Mth.cos(time * 3.1F) * intensity * 2.0F);
        event.setRoll(event.getRoll() + Mth.sin(time * 3.7F) * intensity * 3.0F);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && ShakeState.ticksLeft > 0) {
            ShakeState.ticksLeft--;
        }
    }
}
