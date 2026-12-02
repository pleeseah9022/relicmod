package com.example.relicmod.combat;

import com.example.relicmod.entity.Goblin;
import com.example.relicmod.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** 고블린 소환과 '연결선' 효과: 주술사와 플레이어 지팡이가 함께 써요 */
public final class Summoning {
    private Summoning() {
    }

    /**
     * center 주변에 고블린을 최대 count마리 소환해요.
     * owner가 null이면 적대 고블린, 아니면 그 플레이어를 돕는 아군이에요.
     * @return 실제로 소환된 수
     */
    public static int summonGoblins(ServerLevel level, Vec3 center, int count, @Nullable UUID owner,
                                    @Nullable LivingEntity target, int lifespan) {
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            for (int attempt = 0; attempt < 8; attempt++) {
                double angle = level.getRandom().nextDouble() * Math.PI * 2.0D;
                double radius = 1.5D + level.getRandom().nextDouble() * 1.5D;
                double x = center.x + Math.cos(angle) * radius;
                double z = center.z + Math.sin(angle) * radius;

                Goblin goblin = ModEntities.GOBLIN.get().create(level);
                if (goblin == null) break;
                goblin.moveTo(x, center.y, z, level.getRandom().nextFloat() * 360.0F, 0.0F);
                if (!level.noCollision(goblin)) {
                    goblin.discard();
                    continue;
                }
                goblin.finalizeSpawn(level, level.getCurrentDifficultyAt(goblin.blockPosition()),
                        MobSpawnType.MOB_SUMMONED, null, null);
                goblin.makeSummoned(owner, lifespan);
                if (target != null) {
                    goblin.setTarget(target);
                }
                level.addFreshEntity(goblin);
                level.sendParticles(ParticleTypes.WITCH, x, center.y + 0.5D, z, 14, 0.3D, 0.5D, 0.3D, 0.05D);
                level.sendParticles(ParticleTypes.POOF, x, center.y + 0.1D, z, 6, 0.2D, 0.1D, 0.2D, 0.02D);
                spawned++;
                break;
            }
        }
        return spawned;
    }

    /** 두 지점 사이에 마력의 연결선(파티클)을 그려요 */
    public static void beam(ServerLevel level, Vec3 from, Vec3 to) {
        for (int i = 0; i <= 8; i++) {
            double t = i / 8.0D;
            level.sendParticles(ParticleTypes.WITCH,
                    from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t + 1.0D, from.z + (to.z - from.z) * t,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }
}
