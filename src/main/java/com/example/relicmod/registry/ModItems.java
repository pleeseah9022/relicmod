package com.example.relicmod.registry;

import com.example.relicmod.RelicMod;
import com.example.relicmod.item.GoblinClubItem;
import com.example.relicmod.item.GoblinGauntletItem;
import com.example.relicmod.item.GoblinDaggerItem;
import com.example.relicmod.item.GoblinSpearItem;
import com.example.relicmod.item.GoblinStaffItem;
import com.example.relicmod.item.GuardianHeartItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, RelicMod.MODID);

    public static final RegistryObject<Item> GUARDIAN_HEART = ITEMS.register("guardian_heart",
            () -> new GuardianHeartItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    // 고블린 무기: 몬스터가 쓰는 능력을 플레이어도 똑같이 쓸 수 있어요
    public static final RegistryObject<Item> GOBLIN_SPEAR = ITEMS.register("goblin_spear",
            () -> new GoblinSpearItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> GOBLIN_DAGGER = ITEMS.register("goblin_dagger",
            () -> new GoblinDaggerItem(new Item.Properties().durability(200)));
    public static final RegistryObject<Item> GOBLIN_CLUB = ITEMS.register("goblin_club",
            () -> new GoblinClubItem(new Item.Properties().durability(250)));

    public static final RegistryObject<Item> GOBLIN_GAUNTLET = ITEMS.register("goblin_gauntlet",
            () -> new GoblinGauntletItem(new Item.Properties().durability(250)));

    public static final RegistryObject<Item> GOBLIN_STAFF = ITEMS.register("goblin_staff",
            () -> new GoblinStaffItem(new Item.Properties().durability(250)));
    // 저주 구체 투사체의 모습으로만 쓰는 아이템 (창작 탭에는 안 나와요)
    public static final RegistryObject<Item> CURSE_ORB = ITEMS.register("curse_orb",
            () -> new Item(new Item.Properties()));

    // 스폰 알
    public static final RegistryObject<Item> GOBLIN_SPAWN_EGG = ITEMS.register("goblin_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GOBLIN, 0x4C8C2B, 0x7A4A21, new Item.Properties()));
    public static final RegistryObject<Item> GOBLIN_SPEAR_THROWER_SPAWN_EGG = ITEMS.register("goblin_spear_thrower_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GOBLIN_SPEAR_THROWER, 0x9AAE3A, 0xB8281E, new Item.Properties()));
    public static final RegistryObject<Item> GOBLIN_ROGUE_SPAWN_EGG = ITEMS.register("goblin_rogue_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GOBLIN_ROGUE, 0x3F5A3A, 0x1E1E24, new Item.Properties()));
    public static final RegistryObject<Item> GOBLIN_BRUTE_SPAWN_EGG = ITEMS.register("goblin_brute_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GOBLIN_BRUTE, 0x587846, 0x4A4C54, new Item.Properties()));
    public static final RegistryObject<Item> GOBLIN_SHAMAN_SPAWN_EGG = ITEMS.register("goblin_shaman_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GOBLIN_SHAMAN, 0x5A3A8C, 0x66FFCC, new Item.Properties()));
}
