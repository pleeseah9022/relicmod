package com.example.relicmod.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;

/** 고블린 무기 투사체의 공통 부모: 고블린이 던진 건 다른 고블린을 맞히지 않아요 */
public abstract class AbstractGoblinProjectile extends AbstractArrow {

    protected AbstractGoblinProjectile(EntityType<? extends AbstractGoblinProjectile> type, Level level) {
        super(type, level);
    }

    protected AbstractGoblinProjectile(EntityType<? extends AbstractGoblinProjectile> type,
                                       LivingEntity owner, Level level) {
        super(type, owner, level);
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (this.getOwner() instanceof AbstractGoblin && target instanceof AbstractGoblin) {
            return false;
        }
        return super.canHitEntity(target);
    }
}
