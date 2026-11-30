package com.example.relicmod.entity;

import com.example.relicmod.ShakeState;
import com.example.relicmod.registry.ModEntities;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;

/** 큰 바위: 어디든 부딪히면 부서지며 주변에 범위 피해. 오크가 던지면 고블린은 안 맞고, 플레이어가 던지면 던진 본인만 안 맞아요 */
public class ThrownBoulder extends ThrowableProjectile {

    public ThrownBoulder(EntityType<? extends ThrownBoulder> type, Level level) {
        super(type, level);
    }

    public ThrownBoulder(Level level, LivingEntity owner) {
        super(ModEntities.THROWN_BOULDER.get(), owner, level);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected float getGravity() {
        return 0.05F; // 무거워서 포물선이 크게 휘어요
    }

    /** 맞히지 않는 대상 */
    private boolean isFriendly(Entity other) {
        Entity owner = this.getOwner();
        if (owner instanceof AbstractGoblin) {
            return other instanceof AbstractGoblin;
        }
        return other == owner;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return !isFriendly(target) && super.canHitEntity(target);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        Level level = this.level();
        if (level instanceof ServerLevel server) {
            AABB box = this.getBoundingBox().inflate(2.2D);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, e -> !isFriendly(e))) {
                if (victim.distanceTo(this) > 2.6F) continue;
                victim.hurt(level.damageSources().thrown(this, this.getOwner()), 8.0F);
            }
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                    this.getX(), this.getY(), this.getZ(), 40, 0.5D, 0.4D, 0.5D, 0.15D);
            server.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(), this.getZ(),
                    10, 0.4D, 0.3D, 0.4D, 0.02D);
            server.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 1.5F, 0.6F);
            server.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.8F, 0.8F);
            level.broadcastEntityEvent(this, (byte) 121); // 클라이언트: 작은 화면 흔들림
            this.discard();
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 121) {
            ShakeState.start(this.position(), 8);
        } else {
            super.handleEntityEvent(id);
        }
    }
}
