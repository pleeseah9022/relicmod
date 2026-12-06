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
        event.registerLayerDefinition(GoblinModel.LAYER, GoblinModel::createBodyLayer);
        event.registerLayerDefinition(GoblinModel.ORC_LAYER, GoblinModel::createOrcLayer);
        event.registerLayerDefinition(GoblinModel.THROWER_LAYER, () -> GoblinModel.createVariantLayer("thrower"));
        event.registerLayerDefinition(GoblinModel.ROGUE_LAYER, () -> GoblinModel.createVariantLayer("rogue"));
        event.registerLayerDefinition(GoblinModel.SHAMAN_LAYER, () -> GoblinModel.createVariantLayer("shaman"));
        event.registerLayerDefinition(BoulderModel.LAYER, BoulderModel::createLayer);
        event.registerLayerDefinition(WeaponModel.LAYER, WeaponModel::createLayer);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GOBLIN.get(),
                ctx -> new GoblinRenderer<Goblin>(ctx, GoblinModel.LAYER, "goblin", 0.8f, 0.35f));
        event.registerEntityRenderer(ModEntities.GOBLIN_SPEAR_THROWER.get(),
                ctx -> new GoblinRenderer<GoblinSpearThrower>(ctx, GoblinModel.THROWER_LAYER, "goblin_spear_thrower", 0.8f, 0.35f));
        event.registerEntityRenderer(ModEntities.GOBLIN_ROGUE.get(),
                ctx -> new GoblinRenderer<GoblinRogue>(ctx, GoblinModel.ROGUE_LAYER, "goblin_rogue", 0.8f, 0.3f));
        event.registerEntityRenderer(ModEntities.GOBLIN_BRUTE.get(), GoblinBruteRenderer::new);
        event.registerEntityRenderer(ModEntities.GOBLIN_GEO.get(), GoblinGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.GOBLIN_SHAMAN.get(),
                ctx -> new GoblinRenderer<GoblinShaman>(ctx, GoblinModel.SHAMAN_LAYER, "goblin_shaman", 0.85f, 0.35f));

        event.registerEntityRenderer(ModEntities.GOBLIN_SPEAR.get(),
                ctx -> new ThrownWeaponRenderer<GoblinSpear>(ctx, ModItems.GOBLIN_SPEAR, 1.8F));
        event.registerEntityRenderer(ModEntities.THROWN_BOULDER.get(), ThrownBoulderRenderer::new);
        event.registerEntityRenderer(ModEntities.CURSE_BOLT.get(),
                ctx -> new ThrownItemRenderer<CurseBolt>(ctx, 1.3F, true));
    }
}
