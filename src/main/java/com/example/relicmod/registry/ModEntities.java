package com.example.relicmod.registry;

import com.example.relicmod.RelicMod;
import com.example.relicmod.entity.Goblin;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES, RelicMod.MODID);

    public static final RegistryObject<EntityType<Goblin>> GOBLIN =
            ENTITIES.register("goblin", () ->
                    EntityType.Builder.of(Goblin::new, MobCategory.MONSTER)
                            .sized(0.5f, 1.25f)
                            .clientTrackingRange(8)
                            .build("goblin"));
}
