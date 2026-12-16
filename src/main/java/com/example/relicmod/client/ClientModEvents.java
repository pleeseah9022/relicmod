package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.entity.*;
import com.example.relicmod.registry.ModEntities;
import com.example.relicmod.registry.ModItems;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RelicMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModEvents {

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(BoulderModel.LAYER, BoulderModel::createLayer);   // 날아가는 바위
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GOBLIN.get(),
                ctx -> new GoblinGeoRenderer<Goblin>(ctx, "goblin", 0.9F, 0.4F));
        event.registerEntityRenderer(ModEntities.GOBLIN_SPEAR_THROWER.get(),
                ctx -> new GoblinGeoRenderer<GoblinSpearThrower>(ctx, "goblin_spear_thrower", 0.9F, 0.4F));
        event.registerEntityRenderer(ModEntities.GOBLIN_ROGUE.get(),
                ctx -> new GoblinGeoRenderer<GoblinRogue>(ctx, "goblin_rogue", 0.9F, 0.35F));
        event.registerEntityRenderer(ModEntities.GOBLIN_SHAMAN.get(),
                ctx -> new GoblinGeoRenderer<GoblinShaman>(ctx, "goblin_shaman", 0.95F, 0.4F));
        event.registerEntityRenderer(ModEntities.GOBLIN_BRUTE.get(),
                ctx -> new GoblinGeoRenderer<GoblinBrute>(ctx, "goblin_brute", 1.7F, 0.9F));   // 오크는 훨씬 크게

        event.registerEntityRenderer(ModEntities.GOBLIN_SPEAR.get(),
                ctx -> new ThrownWeaponRenderer<GoblinSpear>(ctx, ModItems.GOBLIN_SPEAR, 1.8F));
        event.registerEntityRenderer(ModEntities.THROWN_BOULDER.get(), ThrownBoulderRenderer::new);
        event.registerEntityRenderer(ModEntities.CURSE_BOLT.get(),
                ctx -> new ThrownItemRenderer<CurseBolt>(ctx, 1.3F, true));
    }
}
