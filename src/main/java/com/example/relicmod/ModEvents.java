package com.example.relicmod;

import com.example.relicmod.entity.*;
import com.example.relicmod.registry.ModEntities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RelicMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModEvents {

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.GOBLIN.get(), Goblin.createAttributes().build());
        event.put(ModEntities.GOBLIN_SPEAR_THROWER.get(), GoblinSpearThrower.createAttributes().build());
        event.put(ModEntities.GOBLIN_ROGUE.get(), GoblinRogue.createAttributes().build());
        event.put(ModEntities.GOBLIN_BRUTE.get(), GoblinBrute.createAttributes().build());
        event.put(ModEntities.GOBLIN_SHAMAN.get(), GoblinShaman.createAttributes().build());
        event.put(ModEntities.GOBLIN_GEO.get(), Goblin.createAttributes().build());
    }

    @SubscribeEvent
    public static void onSpawnPlacement(SpawnPlacementRegisterEvent event) {
        registerSpawn(event, ModEntities.GOBLIN.get());
        registerSpawn(event, ModEntities.GOBLIN_SPEAR_THROWER.get());
        registerSpawn(event, ModEntities.GOBLIN_ROGUE.get());
        registerSpawn(event, ModEntities.GOBLIN_BRUTE.get());
        registerSpawn(event, ModEntities.GOBLIN_SHAMAN.get());
    }

    private static <T extends Monster> void registerSpawn(SpawnPlacementRegisterEvent event, EntityType<T> type) {
        event.register(type,
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules,
                SpawnPlacementRegisterEvent.Operation.AND);
    }
}
