package com.example.relicmod.registry;

import com.example.relicmod.RelicMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 고블린 종류별 목소리와 주문 소리 (실제 소리 파일은 assets/relicmod/sounds, 연결은 sounds.json) */
public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, RelicMod.MODID);

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name,
                () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(RelicMod.MODID, name)));
    }

    public static final RegistryObject<SoundEvent> GOBLIN_AMBIENT = reg("goblin.ambient");
    public static final RegistryObject<SoundEvent> GOBLIN_HURT = reg("goblin.hurt");
    public static final RegistryObject<SoundEvent> GOBLIN_DEATH = reg("goblin.death");
    public static final RegistryObject<SoundEvent> GOBLIN_ATTACK = reg("goblin.attack");

    public static final RegistryObject<SoundEvent> ROGUE_AMBIENT = reg("rogue.ambient");
    public static final RegistryObject<SoundEvent> ROGUE_HURT = reg("rogue.hurt");
    public static final RegistryObject<SoundEvent> ROGUE_DEATH = reg("rogue.death");
    public static final RegistryObject<SoundEvent> ROGUE_ATTACK = reg("rogue.attack");

    public static final RegistryObject<SoundEvent> BRUTE_AMBIENT = reg("brute.ambient");
    public static final RegistryObject<SoundEvent> BRUTE_HURT = reg("brute.hurt");
    public static final RegistryObject<SoundEvent> BRUTE_DEATH = reg("brute.death");
    public static final RegistryObject<SoundEvent> BRUTE_ATTACK = reg("brute.attack");
    public static final RegistryObject<SoundEvent> BRUTE_ROAR = reg("brute.roar");

    public static final RegistryObject<SoundEvent> SHAMAN_AMBIENT = reg("shaman.ambient");
    public static final RegistryObject<SoundEvent> SHAMAN_HURT = reg("shaman.hurt");
    public static final RegistryObject<SoundEvent> SHAMAN_DEATH = reg("shaman.death");
    public static final RegistryObject<SoundEvent> SHAMAN_CAST = reg("shaman.cast");                 // 주문이 발동하는 순간
    public static final RegistryObject<SoundEvent> SHAMAN_CHARGE = reg("shaman.charge");             // 기 모으기: 투지(1.5초)
    public static final RegistryObject<SoundEvent> SHAMAN_CHARGE_QUICK = reg("shaman.charge_quick"); // 기 모으기: 저주/방어(1.1초)
    public static final RegistryObject<SoundEvent> SHAMAN_CHARGE_LONG = reg("shaman.charge_long");   // 기 모으기: 속박(2초)
}
