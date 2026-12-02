package com.example.relicmod.entity;

import com.example.relicmod.registry.ModEntities;
import com.example.relicmod.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** 저주 구체: 느리게 곧게 날아가 맞으면 약한 피해 + 구속/나약함/실명 중 하나의 저주 */
public class CurseBolt extends ThrowableItemProjectile {

    public CurseBolt(EntityType<? extends CurseBolt> type, Level level) {
        super(type, level);
    }

    public CurseBolt(Level level, LivingEntity owner) {
        super(ModEntities.CURSE_BOLT.get(), owner, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.CURSE_ORB.get();
    }

    @Override
    protected float getGravity() {
        return 0.0F; // 중력 없이 곧게
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.level().addParticle(ParticleTypes.WITCH, this.getX(), this.getY(), this.getZ(), 0.0D, 0.0D, 0.0D);
        } else if (this.tickCount > 100) {
            this.discard();
        }
    }

    private boolean isFriendly(Entity other) {
        Entity owner = this.getOwner();
        if (owner instanceof AbstractGoblin) {
            return other instanceof AbstractGoblin;
        }
        if (other == owner) return true;
        // 플레이어가 쏜 구체는 그 플레이어의 아군 고블린을 맞히지 않아요
        return owner != null && other instanceof AbstractGoblin g
                && g.getOwnerId() != null && g.getOwnerId().equals(owner.getUUID());
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return !isFriendly(target) && super.canHitEntity(target);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (result.getEntity() instanceof LivingEntity living) {
            living.hurt(this.level().damageSources().indirectMagic(this, this.getOwner()), 3.0F);
            switch (this.random.nextInt(3)) {
                case 0 -> living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1)); // 구속
                case 1 -> living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0));          // 나약함
                default -> living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));         // 실명
            }
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY(), this.getZ(),
                    20, 0.3D, 0.3D, 0.3D, 0.1D);
            server.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.HOSTILE, 0.8F, 1.4F);
            this.discard();
        }
    }
}
