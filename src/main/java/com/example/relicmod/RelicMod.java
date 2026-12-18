package com.example.relicmod;

import com.example.relicmod.network.ModNetwork;
import com.example.relicmod.registry.ModCreativeTabs;
import com.example.relicmod.registry.ModEffects;
import com.example.relicmod.registry.ModEntities;
import com.example.relicmod.registry.ModItems;
import com.example.relicmod.registry.ModSounds;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(RelicMod.MODID)
public class RelicMod {
    public static final String MODID = "relicmod";

    public RelicMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModNetwork.register();
        ModSounds.SOUNDS.register(bus);
        ModItems.ITEMS.register(bus);
        ModEffects.EFFECTS.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModCreativeTabs.TABS.register(bus);
    }
}
