package com.example.relicmod.registry;

import com.example.relicmod.RelicMod;
import com.example.relicmod.effect.BindingEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, RelicMod.MODID);

    /** 속박: 주술사의 지팡이 주문 */
    public static final RegistryObject<MobEffect> BINDING = EFFECTS.register("binding", BindingEffect::new);
}
