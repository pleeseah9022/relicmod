package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.entity.*;
import com.example.relicmod.registry.ModEntities;
import com.example.relicmod.registry.ModItems;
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
        event.registerLayerDefinition(BoulderModel.LAYER, BoulderModel::createLayer);
        event.registerLayerDefinition(WeaponModel.LAYER, WeaponModel::createLayer);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GOBLIN.get(),
                ctx -> new GoblinRenderer<Goblin>(ctx, GoblinModel.LAYER, "goblin", 0.8f, 0.35f));
        event.registerEntityRenderer(ModEntities.GOBLIN_SPEAR_THROWER.get(),
                ctx -> new GoblinRenderer<GoblinSpearThrower>(ctx, GoblinModel.LAYER, "goblin_spear_thrower", 0.8f, 0.35f));
        event.registerEntityRenderer(ModEntities.GOBLIN_ROGUE.get(),
                ctx -> new GoblinRenderer<GoblinRogue>(ctx, GoblinModel.LAYER, "goblin_rogue", 0.8f, 0.3f));
        event.registerEntityRenderer(ModEntities.GOBLIN_BRUTE.get(), GoblinBruteRenderer::new);

        event.registerEntityRenderer(ModEntities.GOBLIN_SPEAR.get(),
                ctx -> new ThrownWeaponRenderer<GoblinSpear>(ctx, ModItems.GOBLIN_SPEAR, 1.8F));
        event.registerEntityRenderer(ModEntities.GOBLIN_THROWN_DAGGER.get(),
                ctx -> new ThrownWeaponRenderer<GoblinThrownDagger>(ctx, ModItems.GOBLIN_DAGGER, 1.3F));
        event.registerEntityRenderer(ModEntities.THROWN_BOULDER.get(), ThrownBoulderRenderer::new);
    }
}
