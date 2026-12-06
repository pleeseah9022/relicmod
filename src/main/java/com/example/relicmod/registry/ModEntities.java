package com.example.relicmod.registry;

import com.example.relicmod.RelicMod;
import com.example.relicmod.entity.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, RelicMod.MODID);

    public static final RegistryObject<EntityType<Goblin>> GOBLIN =
            ENTITIES.register("goblin", () ->
                    EntityType.Builder.of(Goblin::new, MobCategory.MONSTER)
                            .sized(0.5f, 1.25f).clientTrackingRange(8).build("goblin"));

    public static final RegistryObject<EntityType<GoblinSpearThrower>> GOBLIN_SPEAR_THROWER =
            ENTITIES.register("goblin_spear_thrower", () ->
                    EntityType.Builder.of(GoblinSpearThrower::new, MobCategory.MONSTER)
                            .sized(0.5f, 1.25f).clientTrackingRange(8).build("goblin_spear_thrower"));

    public static final RegistryObject<EntityType<GoblinRogue>> GOBLIN_ROGUE =
            ENTITIES.register("goblin_rogue", () ->
                    EntityType.Builder.of(GoblinRogue::new, MobCategory.MONSTER)
                            .sized(0.5f, 1.25f).clientTrackingRange(8).build("goblin_rogue"));

    public static final RegistryObject<EntityType<GoblinBrute>> GOBLIN_BRUTE =
            ENTITIES.register("goblin_brute", () ->
                    EntityType.Builder.of(GoblinBrute::new, MobCategory.MONSTER)
                            .sized(0.9f, 1.95f).clientTrackingRange(8).build("goblin_brute"));

    public static final RegistryObject<EntityType<GoblinGeo>> GOBLIN_GEO =
            ENTITIES.register("goblin_geo", () ->
                    EntityType.Builder.of(GoblinGeo::new, MobCategory.MONSTER)
                            .sized(0.5f, 1.25f).clientTrackingRange(8).build("goblin_geo"));

    public static final RegistryObject<EntityType<GoblinShaman>> GOBLIN_SHAMAN =
            ENTITIES.register("goblin_shaman", () ->
                    EntityType.Builder.of(GoblinShaman::new, MobCategory.MONSTER)
                            .sized(0.5f, 1.25f).clientTrackingRange(8).build("goblin_shaman"));

    public static final RegistryObject<EntityType<CurseBolt>> CURSE_BOLT =
            ENTITIES.register("curse_bolt", () ->
                    EntityType.Builder.<CurseBolt>of(CurseBolt::new, MobCategory.MISC)
                            .sized(0.3f, 0.3f).clientTrackingRange(4).updateInterval(5)
                            .build("curse_bolt"));

    public static final RegistryObject<EntityType<ThrownBoulder>> THROWN_BOULDER =
            ENTITIES.register("thrown_boulder", () ->
                    EntityType.Builder.<ThrownBoulder>of(ThrownBoulder::new, MobCategory.MISC)
                            .sized(0.9f, 0.9f).clientTrackingRange(6).updateInterval(5)
                            .build("thrown_boulder"));

    public static final RegistryObject<EntityType<GoblinSpear>> GOBLIN_SPEAR =
            ENTITIES.register("goblin_spear", () ->
                    EntityType.Builder.<GoblinSpear>of(GoblinSpear::new, MobCategory.MISC)
                            .sized(0.5f, 0.5f).clientTrackingRange(4).updateInterval(20)
                            .build("goblin_spear"));
}
