package com.example.relicmod.item;

import com.example.relicmod.combat.Binding;
import com.example.relicmod.combat.Summoning;
import com.example.relicmod.entity.AbstractGoblin;
import com.example.relicmod.entity.CurseBolt;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;

/**
 * 고블린 주술사의 지팡이: 주술사의 주문 3개를 플레이어도 그대로 써요.
 *  쉬프트 + 우클릭 : 기술 바꾸기 (수정 색이 바뀌어요)
 *  우클릭         : 지금 기술 사용
 *    빨강 = 저주  : 저주 구체 (피해 + 구속/나약함/실명 중 하나) - 쿨타임 2초
 *    노랑 = 투지  : 나와 아군(길들인 동물, 소환 고블린)에게 속도+힘 - 쿨타임 15초
 *    보라 = 속박  : 조준한 곳 주변의 적을 사슬로 묶어 3초간 꼼짝 못 하게 - 쿨타임 20초
 * 지팡이를 들고 있으면 겨누는 대상/범위가 기술 색깔의 링으로 표시돼요.
 */
public class GoblinStaffItem extends GoblinWeaponItem {
    public static final int MODE_CURSE = 0;   // 빨강
    public static final int MODE_RALLY = 1;   // 노랑
    public static final int MODE_BIND = 2;    // 보라
    private static final String MODE_TAG = "relic_mode";
    private static final String KEY_CURSE = "relicmod_staff_curse_at";
    private static final String KEY_RALLY = "relicmod_staff_rally_at";
    private static final String KEY_BIND = "relicmod_staff_bind_at";

    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.95F, 0.15F, 0.15F), 1.2F);
    private static final DustParticleOptions YELLOW = new DustParticleOptions(new Vector3f(0.98F, 0.80F, 0.15F), 1.2F);
    private static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.62F, 0.30F, 0.92F), 1.2F);

    private record Aim(Vec3 point, @Nullable LivingEntity entity) {
    }

    public GoblinStaffItem(Properties props) {
        super(props, 4.0D, 1.2D, 3, 1);
    }

    public static int getMode(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? MODE_CURSE : Mth.clamp(tag.getInt(MODE_TAG), 0, 2);
    }

    private static void setMode(ItemStack stack, int mode) {
        stack.getOrCreateTag().putInt(MODE_TAG, mode);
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
        if (player.isShiftKeyDown()) { // 쉬프트 + 우클릭: 기술(색) 바꾸기
            int next = (getMode(stack) + 1) % 3;
            setMode(stack, next);
            if (level instanceof ServerLevel server) {
                server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.PLAYERS, 1.2F, 0.8F + next * 0.35F);
                player.displayClientMessage(Component.translatable("item.relicmod.goblin_staff.mode" + next), true);
            }
            player.getCooldowns().addCooldown(this, 6);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        if (level instanceof ServerLevel server) {
            boolean cast;
            switch (getMode(stack)) {
                case MODE_RALLY: cast = castRally(server, player, stack, hand); break;
                case MODE_BIND: cast = castBind(server, player, stack, hand); break;
                default: cast = castCurse(server, player, stack, hand); break;
            }
            if (!cast) return InteractionResultHolder.fail(stack);
            player.getCooldowns().addCooldown(this, 8); // 연타 방지용 짧은 잠금
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    // ---------------- 기술 3개 ----------------

    private boolean castCurse(ServerLevel server, Player player, ItemStack stack, InteractionHand hand) {
        long now = server.getGameTime();
        CompoundTag data = player.getPersistentData();
        if (!ready(player, data, KEY_CURSE, now)) return false;
        CurseBolt bolt = new CurseBolt(server, player);
        bolt.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.2F, 0.6F);
        server.addFreshEntity(bolt);
        server.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 1.2F);
        data.putLong(KEY_CURSE, now + 40L);
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        return true;
    }

    private boolean castRally(ServerLevel server, Player player, ItemStack stack, InteractionHand hand) {
        long now = server.getGameTime();
        CompoundTag data = player.getPersistentData();
        if (!ready(player, data, KEY_RALLY, now)) return false;
        rally(server, player);
        data.putLong(KEY_RALLY, now + 300L);
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        return true;
    }

    private boolean castBind(ServerLevel server, Player player, ItemStack stack, InteractionHand hand) {
        long now = server.getGameTime();
        CompoundTag data = player.getPersistentData();
        if (!ready(player, data, KEY_BIND, now)) return false;
        Aim aim = aim(server, player, 18.0D);
        int bound = Binding.bindArea(server, aim.point(), 3.0D, e -> canBind(player, e), 60);
        if (bound == 0) {
            player.displayClientMessage(Component.translatable("item.relicmod.goblin_staff.nobind"), true);
            return false;
        }
        server.playSound(null, player.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 1.0F, 0.8F);
        data.putLong(KEY_BIND, now + 400L);
        stack.hurtAndBreak(3, player, p -> p.broadcastBreakEvent(hand));
        return true;
    }

    private static boolean canBind(Player player, LivingEntity e) {
        return e != player && !(e instanceof ArmorStand)
                && !(e instanceof TamableAnimal pet && pet.isOwnedBy(player))
                && !(e instanceof AbstractGoblin g && g.isAllied());
    }

    // ---------------- 조준 표시 ----------------

    /** 지팡이를 들고 있는 동안, 지금 겨누는 대상/범위를 기술 색깔의 링으로 (나에게만) 보여줘요 */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer player)) return;
        if (!(selected || player.getOffhandItem() == stack)) return;
        if (level.getGameTime() % 3 != 0) return;
        switch (getMode(stack)) {
            case MODE_CURSE: {
                Aim a = aim(server, player, 30.0D);
                if (a.entity() != null) {   // 저주 구체가 맞을 대상
                    ring(server, player, a.entity().position(), a.entity().getBbWidth() * 0.5D + 0.45D, RED);
                    server.sendParticles(player, RED, true, a.entity().getX(), a.entity().getY() + a.entity().getBbHeight() + 0.45D,
                            a.entity().getZ(), 2, 0.1D, 0.1D, 0.1D, 0.0D);
                }
                break;
            }
            case MODE_RALLY: {
                if (level.getGameTime() % 9 == 0) {   // 강화될 범위: 내 발밑
                    ring(server, player, player.position(), 1.3D, YELLOW);
                }
                break;
            }
            default: {
                Aim a = aim(server, player, 18.0D);
                Vec3 c = a.point();
                ring(server, player, c, 3.0D, PURPLE);   // 속박 범위
                AABB box = new AABB(c.x - 3.0D, c.y - 1.5D, c.z - 3.0D, c.x + 3.0D, c.y + 2.5D, c.z + 3.0D);
                for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, box, x -> x.isAlive() && canBind(player, x))) {
                    double dx = e.getX() - c.x;
                    double dz = e.getZ() - c.z;
                    if (dx * dx + dz * dz > 9.0D) continue;
                    ring(server, player, e.position(), e.getBbWidth() * 0.5D + 0.35D, PURPLE);   // 묶일 대상
                    server.sendParticles(player, PURPLE, true, e.getX(), e.getY() + e.getBbHeight() + 0.45D, e.getZ(),
                            2, 0.1D, 0.1D, 0.1D, 0.0D);
                }
                break;
            }
        }
    }

    private static void ring(ServerLevel server, ServerPlayer viewer, Vec3 c, double r, DustParticleOptions p) {
        int n = Math.max(12, (int) (r * 10.0D));
        for (int i = 0; i < n; i++) {
            double ang = Math.PI * 2.0D * i / n;
            server.sendParticles(viewer, p, true, c.x + Math.cos(ang) * r, c.y + 0.08D, c.z + Math.sin(ang) * r,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    /** 조준한 곳: 겨눈 몹이 있으면 그 몹, 아니면 바라보는 블록 위치 */
    private static Aim aim(ServerLevel level, Player player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        HitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 limit = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, player, eye, limit,
                player.getBoundingBox().expandTowards(limit.subtract(eye)).inflate(1.0D),
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e != player);
        if (hit != null && hit.getEntity() instanceof LivingEntity living) {
            return new Aim(hit.getLocation(), living);
        }
        return new Aim(limit, null);
    }

    /** 쿨타임이 안 지났으면 남은 시간을 액션바로 알려주고 false */
    private static boolean ready(Player player, CompoundTag data, String key, long now) {
        long readyAt = data.getLong(key);
        if (now >= readyAt) return true;
        player.displayClientMessage(Component.translatable("item.relicmod.goblin_staff.cooldown",
                String.format("%.1f", (readyAt - now) / 20.0D)), true);
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.relicmod.goblin_staff.current",
                Component.translatable("item.relicmod.goblin_staff.mode" + getMode(stack))));
        super.appendHoverText(stack, level, tooltip, flag);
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
