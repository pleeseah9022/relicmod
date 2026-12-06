package com.example.relicmod.registry;

import com.example.relicmod.RelicMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RelicMod.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.relicmod"))
                    .icon(() -> ModItems.GUARDIAN_HEART.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(ModItems.GUARDIAN_HEART.get());
                        output.accept(ModItems.GOBLIN_SPEAR.get());
                        output.accept(ModItems.GOBLIN_DAGGER.get());
                        output.accept(ModItems.GOBLIN_CLUB.get());
                        output.accept(ModItems.GOBLIN_STAFF.get());
                        output.accept(ModItems.GOBLIN_SPAWN_EGG.get());
                        output.accept(ModItems.GOBLIN_SPEAR_THROWER_SPAWN_EGG.get());
                        output.accept(ModItems.GOBLIN_ROGUE_SPAWN_EGG.get());
                        output.accept(ModItems.GOBLIN_BRUTE_SPAWN_EGG.get());
                        output.accept(ModItems.GOBLIN_GEO_SPAWN_EGG.get());
                        output.accept(ModItems.GOBLIN_SHAMAN_SPAWN_EGG.get());
                    })
                    .build());
}
