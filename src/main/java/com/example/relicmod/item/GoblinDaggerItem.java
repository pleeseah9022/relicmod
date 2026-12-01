package com.example.relicmod.item;

import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.phys.Vec3;

/**
 * 단검 고블린의 단검: 매우 빠른 공격 속도 + 자유로운 대쉬.
 *  우클릭: 누르고 있는 방향키 방향으로 대쉬 (앞/뒤/옆/대각선, 입력이 없으면 바라보는 방향)
 *  대쉬는 공격이 아니라 이동 기술이에요. 접근하든 피하든 마음대로 써요.
 */
public class GoblinDaggerItem extends GoblinWeaponItem {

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
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        // 바라보는 방향을 기준으로, 누르고 있는 이동키 방향을 계산해요
        Vec3 look = player.getLookAngle();
        Vec3 forward = new Vec3(look.x, 0.0D, look.z);
        forward = forward.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 0.0D, 1.0D) : forward.normalize();
        Vec3 left = new Vec3(forward.z, 0.0D, -forward.x);

        double f = player.zza; // 앞(+)/뒤(-)
        double l = player.xxa; // 왼쪽(+)/오른쪽(-)
        Vec3 dir = (Math.abs(f) < 0.01D && Math.abs(l) < 0.01D)
                ? forward
                : forward.scale(f).add(left.scale(l));
        dir = dir.lengthSqr() < 1.0E-4D ? forward : dir.normalize();

        player.setDeltaMovement(dir.x * 1.05D, 0.2D, dir.z * 1.05D);
        player.hasImpulse = true;

        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1D, player.getZ(),
                    8, 0.3D, 0.05D, 0.3D, 0.02D);
            server.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, 0.9F, 1.4F);
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        player.getCooldowns().addCooldown(this, 24); // 1.2초
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
