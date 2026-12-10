package net.qiuyu.tinkersmastermind.combat;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.qiuyu.tinkersmastermind.combat.ActionState.ActiveHit;
import net.qiuyu.tinkersmastermind.particle.SwordQiOptions;
import org.slf4j.Logger;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

/**
 * 服务端的一道剑气 (蓄力攻击的 {@code "projectile"}, 见 {@link ChargeProjectile}). 不是实体: 挂在放出它的玩家的动作状态上, 每个玩家 tick 末尾往前飞一段,
 * 打这一段碰到的敌人, 画面是客户端的粒子 ({@link SwordQiOptions}, 起点、速度、距离相同, 撞墙也各自判定).
 * <ul>
 *   <li>竖着的一道, 上下约 2.4 格、左右约 0.8 格 (判定时再加上目标身体的半宽), 中心在玩家脚下往上 1 格; 沿松开时的水平朝向飞.</li>
 *   <li>碰到敌人才打: 用玩家主手的武器打一下 (匠魂的正常攻击流程, 和蓄力攻击不放剑气时打出的那一下一样: 伤害倍率、松开时的攻击冷却、
 *       满值保持期间松开的暴击、打中效果), 不算原版跳劈暴击; 不用武器本身的击退, 改为沿剑气飞的方向推一下. 每个敌人只打一次.</li>
 *   <li>撞到方块 (剑气中心的高度) 就散; 飞满距离、玩家换了武器 (或武器坏了)、换了维度、下线时也散.</li>
 * </ul>
 */
final class SwordQi {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** 剑气中心离玩家脚下多高 (格), 潜行时也一样 */
    static final double CENTER_HEIGHT = 1.0;
    /** 剑气上下的半高 (格), 和粒子的月牙一样高 */
    static final double HALF_HEIGHT = 1.2;
    /** 剑气左右的半宽 (格), 判定时再加上目标身体的半宽 */
    static final double HALF_WIDTH = 0.4;
    /** 起点在玩家身前多远 (格) */
    private static final double START_OFFSET = 0.3;
    /** 沿飞的方向推开目标的力度 (原版普通攻击是 0.4) */
    private static final float KNOCKBACK = 0.4f;
    private static final int COLOR = 0xDDF3FF;
    private static final float ALPHA = 0.95f;

    private final ServerLevel level;
    private final Item item;
    private final Vec3 direction;
    private final ChargeProjectile config;
    private final float damage;
    private final float cooldown;
    private final float crit;
    @Nullable
    private final WeaponMove.MoveEffect hitEffect;
    /** 已经打过的目标 */
    private final IntSet hit = new IntOpenHashSet();
    /** 剑气中心现在的位置 */
    private Vec3 position;
    /** 已经飞了多远 */
    private double travelled;

    private SwordQi(ServerLevel level, Item item, Vec3 position, Vec3 direction, ChargeProjectile config, float damage, float cooldown, float crit,
                    @Nullable WeaponMove.MoveEffect hitEffect) {
        this.level = level;
        this.item = item;
        this.position = position;
        this.direction = direction;
        this.config = config;
        this.damage = damage;
        this.cooldown = cooldown;
        this.crit = crit;
        this.hitEffect = hitEffect;
    }

    /**
     * 放出一道剑气: 记到玩家的动作状态上, 发粒子和音效. 之后由 {@link #tickAll} 每 tick 推进
     * @param damage    伤害倍率
     * @param cooldown  松开时的攻击冷却 (0~1), 匠魂按它打折伤害
     * @param crit      满值保持期间松开时为暴击倍率, 否则为 0
     * @param hitEffect 打中时给目标的效果, 没有时为 null
     */
    static void launch(ServerPlayer player, ActionState state, Item item, ChargeProjectile config, float damage, float cooldown, float crit,
                       @Nullable WeaponMove.MoveEffect hitEffect) {
        Vec3 direction = AreaTargets.facing(player);
        Vec3 start = player.position().add(direction.scale(START_OFFSET)).add(0, CENTER_HEIGHT, 0);
        ServerLevel level = player.serverLevel();
        state.swordQi.add(new SwordQi(level, item, start, direction, config, damage, cooldown, crit, hitEffect));
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        level.sendParticles(new SwordQiOptions(yaw, config.speed(), config.range(), COLOR, ALPHA), start.x, start.y, start.z, 1, 0, 0, 0, 0);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, player.getSoundSource(), 1, 0.7f);
        LOGGER.debug("Sword qi of {} launched: damage x{}, cooldown {}, crit {}, range {}", player.getScoreboardName(), String.format("%.2f", damage),
            String.format("%.2f", cooldown), crit, config.range());
    }

    /** 每个玩家 tick 末尾: 推进这个玩家所有的剑气, 散了的去掉 */
    static void tickAll(ServerPlayer player, ActionState state) {
        if (!state.swordQi.isEmpty()) {
            state.swordQi.removeIf(qi -> !qi.tick(player, state));
        }
    }

    /** 往前飞一段, 打途中碰到的敌人. 散了返回 false */
    private boolean tick(ServerPlayer player, ActionState state) {
        ToolStack tool = ActionDispatcher.hookTool(player, item);
        if (tool == null || player.level() != level || !player.isAlive()) {
            return false;
        }
        double step = Math.min(config.speed(), config.range() - travelled);
        Vec3 next = position.add(direction.scale(step));
        boolean ended = travelled + step >= config.range() - 1.0E-6;
        BlockHitResult block = level.clip(new ClipContext(position, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) {
            next = block.getLocation();
            ended = true;
        }
        Vec3 from = position;
        Vec3 to = next;
        AABB swept = new AABB(from, to).inflate(HALF_WIDTH + 1, HALF_HEIGHT, HALF_WIDTH + 1);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, swept,
            entity -> !hit.contains(entity.getId()) && AreaTargets.canTarget(player, entity) && touches(entity, from, to));
        targets.sort(Comparator.comparingDouble(entity -> along(entity, from)));
        for (LivingEntity target : targets) {
            hit.add(target.getId());
            strike(player, state, tool, target);
            if (!config.pierce()) {
                return false;
            }
        }
        position = next;
        travelled += step;
        return !ended;
    }

    /** 目标在这一段 (from 到 to) 扫过的范围里: 水平离线段不超过半宽加目标的半宽, 上下和剑气有重叠 */
    private static boolean touches(LivingEntity entity, Vec3 from, Vec3 to) {
        AABB box = entity.getBoundingBox();
        if (box.maxY < from.y - HALF_HEIGHT || box.minY > from.y + HALF_HEIGHT) {
            return false;
        }
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double px = entity.getX() - from.x;
        double pz = entity.getZ() - from.z;
        double lengthSq = dx * dx + dz * dz;
        double t = lengthSq < 1.0E-8 ? 0 : Math.max(0, Math.min(1, (px * dx + pz * dz) / lengthSq));
        double ox = px - dx * t;
        double oz = pz - dz * t;
        double reach = HALF_WIDTH + entity.getBbWidth() / 2;
        return ox * ox + oz * oz <= reach * reach;
    }

    /** 目标沿飞的方向离 from 多远, 用来按先后顺序打 */
    private double along(LivingEntity entity, Vec3 from) {
        return (entity.getX() - from.x) * direction.x + (entity.getZ() - from.z) * direction.z;
    }

    /**
     * 用主手的武器打这个目标 (匠魂的正常攻击, 不是额外攻击: 满值暴击和不放剑气时一样由暴击事件给), 乘上伤害倍率; 不算原版跳劈暴击,
     * 不用武器本身的击退, 打中后沿剑气飞的方向推一下
     */
    private void strike(ServerPlayer player, ActionState state, ToolStack tool, LivingEntity target) {
        if (!ToolAttackUtil.canPerformAttack(tool) || !ToolAttackUtil.isAttackable(player, target)) {
            return;
        }
        state.active = new ActiveHit(damage, target.getId(), hitEffect);
        state.forcedCrit = crit;
        state.qiStrike = true;
        state.suppressKnockback = true;
        boolean dealt;
        try {
            dealt = ToolAttackUtil.performAttack(tool, ToolAttackContext.attacker(player).target(target).hand(InteractionHand.MAIN_HAND)
                .cooldown(cooldown).applyAttributes().build());
        } finally {
            state.active = null;
            state.forcedCrit = 0;
            state.qiStrike = false;
            state.suppressKnockback = false;
        }
        LOGGER.debug("Sword qi of {} {} {} after {} blocks", player.getScoreboardName(), dealt ? "hit" : "failed to hit", target.getName().getString(),
            String.format("%.1f", travelled));
        if (dealt && target.isAlive()) {
            // knockback 往参数的反方向推, 所以传飞的方向取反
            target.knockback(KNOCKBACK, -direction.x, -direction.z);
            target.hurtMarked = true;
        }
    }
}
