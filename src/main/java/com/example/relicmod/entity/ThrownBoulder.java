package com.example.relicmod.entity;

import com.example.relicmod.ShakeState;
import com.example.relicmod.registry.ModEntities;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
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
            craterAt(server, result.getLocation());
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

    /** 바위가 떨어진 자리에만 구덩이가 파여요 (땅 내려치기는 지형을 부수지 않아요) */
    private void craterAt(ServerLevel server, Vec3 center) {
        Entity owner = this.getOwner();
        boolean byMob = owner instanceof AbstractGoblin;
        if (byMob && !server.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;   // 몹 griefing 규칙을 따라요
        BlockPos origin = BlockPos.containing(center);
        int destroyed = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 1; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (destroyed >= 36) return;
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d > 2.3D || (d > 1.6D && this.random.nextFloat() < 0.5F)) continue;   // 가장자리는 울퉁불퉁하게
                    BlockPos pos = origin.offset(dx, dy, dz);
                    BlockState state = server.getBlockState(pos);
                    if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()) continue;
                    float hardness = state.getDestroySpeed(server, pos);
                    if (hardness < 0.0F || hardness > 6.0F) continue;                       // 기반암/흑요석 같은 건 그대로
                    if (owner instanceof Player p && !server.mayInteract(p, pos)) continue; // 보호 구역 존중
                    server.destroyBlock(pos, !byMob, owner);                                // 오크가 던지면 아이템은 안 떨어져요
                    destroyed++;
                }
            }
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
