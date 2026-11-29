package com.example.relicmod.entity;

import com.example.relicmod.registry.ModEntities;
import com.example.relicmod.registry.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 투창 고블린이 던지는 창 (플레이어가 주울 수 없어요) */
public class GoblinSpear extends AbstractArrow {

    public GoblinSpear(EntityType<? extends GoblinSpear> type, Level level) {
        super(type, level);
    }

    public GoblinSpear(Level level, LivingEntity owner) {
        super(ModEntities.GOBLIN_SPEAR.get(), owner, level);
        this.setBaseDamage(2.5D);
        this.pickup = AbstractArrow.Pickup.DISALLOWED;
    }

    @Override
    protected ItemStack getPickupItem() {
        return new ItemStack(ModItems.GOBLIN_SPEAR.get());
    }
}
