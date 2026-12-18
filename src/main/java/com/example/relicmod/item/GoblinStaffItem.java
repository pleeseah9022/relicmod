package com.example.relicmod.item;

import com.example.relicmod.combat.Binding;
import com.example.relicmod.combat.Summoning;
import com.example.relicmod.entity.AbstractGoblin;
import com.example.relicmod.entity.CurseBolt;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 고블린 주술사의 지팡이: 주술사의 주문을 플레이어도 그대로 써요.
 *  우클릭(짧게)        : 저주 구체 (구속/나약함/실명 중 하나)
 *  웅크리고 우클릭      : 투지 주문 - 나와 아군(길들인 동물, 소환 고블린)에게 속도+힘 (쿨타임 15초)
 *  우클릭 길게(2초)     : 속박 - 조준한 곳 주변의 적을 덩굴로 묶어 3초간 꼼짝 못 하게 (쿨타임 20초)
 * 주문마다 쿨타임이 달라서 화면 아이템 쿨타임 대신 액션바 안내로 알려줘요.
 */
public class GoblinStaffItem extends GoblinWeaponItem {
    private static final String KEY_CURSE = "relicmod_staff_curse_at";
    private static final String KEY_RALLY = "relicmod_staff_rally_at";
    private static final String KEY_BIND = "relicmod_staff_bind_at";

    public GoblinStaffItem(Properties props) {
        super(props, 4.0D, 1.2D, 3, 1);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, e -> e.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        return true;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW; // 길게 누르면 기를 모으는 자세
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        if (player.isShiftKeyDown()) { // 웅크리고 우클릭: 투지 주문
            if (level instanceof ServerLevel server) {
                long now = level.getGameTime();
                CompoundTag data = player.getPersistentData();
                if (!ready(player, data, KEY_RALLY, now)) {
                    return InteractionResultHolder.fail(stack);
                }
                rally(server, player);
                data.putLong(KEY_RALLY, now + 300L);
                stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                player.getCooldowns().addCooldown(this, 10);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        player.startUsingItem(hand); // 짧게 놓으면 저주 구체, 길게 누르면 속박
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player) || !(level instanceof ServerLevel server)) return;
        int charge = this.getUseDuration(stack) - timeLeft;
        long now = level.getGameTime();
        CompoundTag data = player.getPersistentData();
        InteractionHand hand = player.getUsedItemHand();

        if (charge >= 40) { // 속박
            if (!ready(player, data, KEY_BIND, now)) return;
            Vec3 center = aimPoint(server, player);
            int bound = Binding.bindArea(server, center, 3.0D,
                    e -> e != player && !(e instanceof ArmorStand)
                            && !(e instanceof TamableAnimal pet && pet.isOwnedBy(player))
                            && !(e instanceof AbstractGoblin g && g.isAllied()), 60);
            if (bound == 0) {
                player.displayClientMessage(Component.translatable("item.relicmod.goblin_staff.nobind"), true);
                return;
            }
            server.playSound(null, player.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK,
                    SoundSource.PLAYERS, 1.0F, 0.8F);
            data.putLong(KEY_BIND, now + 400L);
            stack.hurtAndBreak(3, player, p -> p.broadcastBreakEvent(hand));
        } else { // 저주 구체
            if (!ready(player, data, KEY_CURSE, now)) return;
            CurseBolt bolt = new CurseBolt(server, player);
            bolt.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.1F, 1.0F);
            server.addFreshEntity(bolt);
            server.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL,
                    SoundSource.PLAYERS, 1.0F, 1.2F);
            data.putLong(KEY_CURSE, now + 40L);
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        player.getCooldowns().addCooldown(this, 8); // 연타 방지용 짧은 잠금
    }

    /** 조준한 곳: 겨눈 몹이 있으면 그 몹, 아니면 바라보는 블록 위치 (최대 18칸) */
    private static Vec3 aimPoint(ServerLevel level, Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(18.0D));
        HitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 limit = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, player, eye, limit,
                player.getBoundingBox().expandTowards(limit.subtract(eye)).inflate(1.0D),
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e != player);
        return hit != null ? hit.getLocation() : limit;
    }

    /** 쿨타임이 안 지났으면 남은 시간을 액션바로 알려주고 false */
    private static boolean ready(Player player, CompoundTag data, String key, long now) {
        long readyAt = data.getLong(key);
        if (now >= readyAt) return true;
        player.displayClientMessage(Component.translatable("item.relicmod.goblin_staff.cooldown",
                String.format("%.1f", (readyAt - now) / 20.0D)), true);
        return false;
    }

    private static void rally(ServerLevel level, Player player) {
        buff(player);
        AABB box = player.getBoundingBox().inflate(12.0D);
        for (TamableAnimal pet : level.getEntitiesOfClass(TamableAnimal.class, box, t -> t.isOwnedBy(player))) {
            buff(pet);
            Summoning.beam(level, player.position(), pet.position());
        }
        for (AbstractGoblin goblin : level.getEntitiesOfClass(AbstractGoblin.class, box,
                g -> g.isAlive() && player.getUUID().equals(g.getOwnerId()))) {
            buff(goblin);
            goblin.heal(3.0F);
            Summoning.beam(level, player.position(), goblin.position());
        }
        level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1.0D, player.getZ(),
                20, 0.5D, 0.6D, 0.5D, 0.1D);
        level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_CAST_SPELL,
                SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static void buff(LivingEntity entity) {
        entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 240, 0));
        entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 240, 0));
    }
}
