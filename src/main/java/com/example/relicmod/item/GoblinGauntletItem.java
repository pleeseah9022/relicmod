package com.example.relicmod.item;

import com.example.relicmod.combat.Shockwave;
import com.example.relicmod.entity.AbstractGoblin;
import com.example.relicmod.entity.ThrownBoulder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * 오크 고블린의 건틀릿: 묵직한 주먹 한 방.
 *  우클릭: 땅 내려치기 → 3초 안에 다시 우클릭: 땅에서 바위를 뽑아 던지기 (오크와 같은 연계)
 */
public class GoblinGauntletItem extends GoblinWeaponItem {
    private static final String KEY_COMBO_UNTIL = "relicmod_boulder_until";
    private static final String KEY_READY_AT = "relicmod_slam_ready_at";

    public GoblinGauntletItem(Properties props) {
        super(props, 7.0D, 1.0D, 3, 1);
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
        boolean combo = now < data.getLong(KEY_COMBO_UNTIL);
        boolean ready = now >= data.getLong(KEY_READY_AT);

        if (!combo && !ready) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("item.relicmod.goblin_gauntlet.cooldown"), true);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (level instanceof ServerLevel server) {
            if (combo) {
                throwBoulder(server, player);
                data.putLong(KEY_COMBO_UNTIL, 0L);
                data.putLong(KEY_READY_AT, now + 100L);
                player.getCooldowns().addCooldown(this, 100);
            } else {
                // 내려치기: 플레이어를 제외한 모든 대상에게 피해 (고블린 포함)
                Shockwave.slam(server, player, 6.0F, e -> e != player && !(e instanceof Player));
                data.putLong(KEY_COMBO_UNTIL, now + 60L);   // 3초 안에 바위 던지기 가능
                data.putLong(KEY_READY_AT, now + 160L);     // 다음 내려치기는 8초 뒤
                // 이 3초 동안은 쿨타임 표시를 띄우지 않아요 (바닐라는 쿨타임 중인 아이템의 클릭을 막기 때문)
                player.displayClientMessage(Component.translatable("item.relicmod.goblin_gauntlet.combo"), true);
            }
            stack.hurtAndBreak(combo ? 3 : 2, player, p -> p.broadcastBreakEvent(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** 3초 안에 두 번째 우클릭을 안 했다면, 그 순간부터 남은 쿨타임을 표시로 보여줘요 */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof Player player)) return;
        CompoundTag data = player.getPersistentData();
        long comboUntil = data.getLong(KEY_COMBO_UNTIL);
        long now = level.getGameTime();
        if (comboUntil != 0L && now >= comboUntil) {
            data.putLong(KEY_COMBO_UNTIL, 0L);
            long remaining = data.getLong(KEY_READY_AT) - now;
            if (remaining > 0L) {
                player.getCooldowns().addCooldown(this, (int) remaining);
            }
        }
    }

    private static void throwBoulder(ServerLevel level, Player player) {
        ThrownBoulder boulder = new ThrownBoulder(level, player);
        Vec3 look = player.getLookAngle();
        boulder.setPos(player.getX() + look.x * 0.8D, player.getEyeY() + 0.1D + look.y * 0.8D,
                player.getZ() + look.z * 0.8D);
        boulder.shoot(look.x, look.y + 0.05D, look.z, 1.3F, 1.0F);
        level.addFreshEntity(boulder);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                player.getX() + look.x, player.getY() + 0.2D, player.getZ() + look.z,
                14, 0.4D, 0.1D, 0.4D, 0.1D);
        level.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW,
                SoundSource.PLAYERS, 1.2F, 0.4F);
    }
}
