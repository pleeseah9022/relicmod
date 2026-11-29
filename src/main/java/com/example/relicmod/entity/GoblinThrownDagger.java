package com.example.relicmod.entity;

import com.example.relicmod.registry.ModEntities;
import com.example.relicmod.registry.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 단검 고블린이 던지는 단검 */
public class GoblinThrownDagger extends AbstractGoblinProjectile {

    public GoblinThrownDagger(EntityType<? extends GoblinThrownDagger> type, Level level) {
        super(type, level);
    }

    public GoblinThrownDagger(Level level, LivingEntity owner) {
        super(ModEntities.GOBLIN_THROWN_DAGGER.get(), owner, level);
        this.setBaseDamage(1.8D);
        this.pickup = AbstractArrow.Pickup.DISALLOWED;
    }

    @Override
    protected ItemStack getPickupItem() {
        return new ItemStack(ModItems.GOBLIN_DAGGER.get());
    }
}
