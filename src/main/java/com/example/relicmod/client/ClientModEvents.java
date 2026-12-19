package com.example.relicmod.client;

import com.example.relicmod.RelicMod;
import com.example.relicmod.entity.*;
import com.example.relicmod.registry.ModEntities;
import com.example.relicmod.registry.ModItems;
import com.example.relicmod.item.GoblinStaffItem;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RelicMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModEvents {

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        // 지팡이 모델이 기술(모드)에 따라 바뀌어요: 0 = 빨강(저주), 0.5 = 노랑(투지), 1 = 보라(속박)
        event.enqueueWork(() -> ItemProperties.register(ModItems.GOBLIN_STAFF.get(), new ResourceLocation(RelicMod.MODID, "mode"),
                (stack, level, entity, seed) -> GoblinStaffItem.getMode(stack) * 0.5F));
    }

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
