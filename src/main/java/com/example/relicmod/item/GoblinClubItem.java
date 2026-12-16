package com.example.relicmod.item;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * 일반 고블린의 방망이: 특별한 기술 없이 맞은 상대를 크게 밀쳐내는 묵직한 한 방.
 * (땅 내려치기/바위 던지기는 오크의 기술이라 오크 건틀릿 아이템이 가져갔어요)
 */
public class GoblinClubItem extends GoblinWeaponItem {

    public GoblinClubItem(Properties props) {
        super(props, 6.0D, 1.0D, 1, 1);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, e -> e.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        target.knockback(0.7D, attacker.getX() - target.getX(), attacker.getZ() - target.getZ());
        return true;
    }
}
