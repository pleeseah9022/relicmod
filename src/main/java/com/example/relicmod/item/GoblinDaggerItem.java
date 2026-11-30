package com.example.relicmod.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 단검 고블린의 단검: 매우 빠른 공격 속도 + 대쉬 '치고 빠지기'
 *  우클릭: 앞으로 대쉬하며 경로 위의 적을 벤다 → 1.5초 안에 다시 우클릭: 뒤로 대쉬해서 빠진다
 */
public class GoblinDaggerItem extends GoblinWeaponItem {
    private static final String KEY_BACK_UNTIL = "relicmod_dash_back_until";
    private static final String KEY_READY_AT = "relicmod_dash_ready_at";

    public GoblinDaggerItem(Properties props) {
        super(props, 3.5D, 2.4D, 3, 1);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, e -> e.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        long now = level.getGameTime();
        CompoundTag data = player.getPersistentData();
        boolean back = now < data.getLong(KEY_BACK_UNTIL);
        boolean ready = now >= data.getLong(KEY_READY_AT);

        if (!back && !ready) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("item.relicmod.goblin_dagger.cooldown"), true);
            }
            return InteractionResultHolder.fail(stack);
        }

        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0D, look.z);
        flat = flat.lengthSqr() < 1.0E-4D ? Vec3.ZERO : flat.normalize();

        if (back) {
            // 뒤로 대쉬: 바라보는 반대 방향으로 쭉
            player.setDeltaMovement(-flat.x * 0.95D, 0.22D, -flat.z * 0.95D);
            data.putLong(KEY_BACK_UNTIL, 0L);
            data.putLong(KEY_READY_AT, now + 40L);
            player.getCooldowns().addCooldown(this, 40);
        } else {
            // 앞으로 대쉬: 바라보는 방향으로 쭉
            player.setDeltaMovement(flat.x * 1.05D, 0.2D, flat.z * 1.05D);
            data.putLong(KEY_BACK_UNTIL, now + 30L);   // 1.5초 안에 빠질 수 있어요
            data.putLong(KEY_READY_AT, now + 60L);     // 안 빠지면 3초 뒤 다시
        }
        player.hasImpulse = true;

        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1D, player.getZ(),
                    8, 0.3D, 0.05D, 0.3D, 0.02D);
            server.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, 0.9F, back ? 1.7F : 1.3F);
            if (!back) {
                strike(server, player, flat, stack, hand);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** 대쉬 방향 앞쪽 약 4칸 안의 대상을 벤다 */
    private static void strike(ServerLevel level, Player player, Vec3 dir, ItemStack stack, InteractionHand hand) {
        if (dir == Vec3.ZERO) return;
        AABB box = player.getBoundingBox().expandTowards(dir.scale(4.0D)).inflate(0.6D, 0.3D, 0.6D);
        boolean hitAny = false;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e.isAlive())) {
            victim.hurt(level.damageSources().playerAttack(player), 4.5F);
            victim.push(dir.x * 0.3D, 0.2D, dir.z * 0.3D);
            victim.hurtMarked = true;
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY(0.6D), victim.getZ(),
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
            hitAny = true;
        }
        if (hitAny) {
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
    }
}
