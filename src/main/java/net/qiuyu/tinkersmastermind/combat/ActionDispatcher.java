package net.qiuyu.tinkersmastermind.combat;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.ActionState.ActiveHit;
import net.qiuyu.tinkersmastermind.combat.ActionState.BonusKnockback;
import net.qiuyu.tinkersmastermind.combat.ActionState.DelayedArea;
import net.qiuyu.tinkersmastermind.combat.ActionState.DelayedCharge;
import net.qiuyu.tinkersmastermind.combat.ActionState.DelayedHit;
import net.qiuyu.tinkersmastermind.combat.ActionState.DelayedOffhand;
import net.qiuyu.tinkersmastermind.combat.ChargeAttackModule.Input;
import net.qiuyu.tinkersmastermind.combat.ActionState.Swing;
import net.qiuyu.tinkersmastermind.combat.hook.ChargeContext;
import net.qiuyu.tinkersmastermind.combat.hook.SwingContext;
import net.qiuyu.tinkersmastermind.combat.hook.TMMHooks;
import net.qiuyu.tinkersmastermind.combat.hook.UsingAttackContext;
import net.qiuyu.tinkersmastermind.combat.network.ActionAnimPacket;
import net.qiuyu.tinkersmastermind.combat.network.ActionSyncPacket;
import net.qiuyu.tinkersmastermind.combat.network.ChargePacket;
import net.qiuyu.tinkersmastermind.combat.network.PlayMovePacket;
import net.qiuyu.tinkersmastermind.combat.network.SwingPacket;
import net.qiuyu.tinkersmastermind.combat.network.UsingAttackPacket;
import net.qiuyu.tinkersmastermind.register.ModNetwork;
import org.slf4j.Logger;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.mantle.util.OffhandCooldownTracker;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 服务端的出招流程, 不改匠魂也不 mixin.
 * <p>
 * 普通出招 (左键、跳劈、冲刺、副手):
 * <ol>
 *   <li>收到客户端的 {@link SwingPacket}: 复核输入和连段步, 转发动作给周围玩家.
 *       挥空时立即触发出招钩子; 报了打中时先记下, 等随后的原版攻击包.</li>
 *   <li>原版攻击 ({@link AttackEntityEvent}, 在匠魂结算伤害之前): 和记下的那一招对上, 触发出招钩子.</li>
 *   <li>这次攻击对目标造成伤害 ({@link LivingHurtEvent}): 乘上这一招的伤害倍率.</li>
 *   <li>玩家 tick 结束: 清掉这次攻击; 等了太久还没来原版攻击的, 按挥空处理.</li>
 * </ol>
 * 蓄力攻击 (见 {@link ChargeAttackModule}):
 * <ul>
 *   <li>长按左键 ({@link ChargePacket}): 客户端按下攻击键就发开始, 服务端复核条件, 每 tick 检查武器是否还在手上、
 *       条件是否满足、是否超时. 松开时采用客户端报的蓄力时长 (和服务端自己的计时相差不大时).</li>
 *   <li>长按右键: 走匠魂的使用物品流程, 由蓄力攻击模块调用这里的 {@link #startRightCharge} 等方法.</li>
 *   <li>松开: 找目标, 触发蓄力钩子, 再用主手武器打出, 伤害按蓄力值乘倍率; 满值保持期间松开可以算暴击;
 *       配了范围的 (转一圈、前方半个椭圆) 打范围内所有敌人, 配了击退的向外击退; 目标在举盾时让盾冷却.</li>
 * </ul>
 * <p>
 * 使用中攻击 ({@link UsingAttackPacket}, 见 {@link UsingAttackConfig}): 复核确实在举盾、攻击冷却够了,
 * 触发使用中攻击钩子, 再用主手武器对目标打一下, 不打断格挡.
 * <p>
 * 关键节点都会写调试日志 (logs/debug.log), 测试时用来看判定是否稳定.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ActionDispatcher {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** 报了打中以后, 最多等原版攻击包这么多 tick, 等不到按挥空处理 */
    private static final int HIT_TIMEOUT = 2;
    /** 超过最长蓄力时间这么多 tick 还没收到客户端的松开或取消 (丢包、客户端卡住), 服务端自己取消 */
    private static final int CHARGE_GRACE = 20;
    /**
     * 蓄力的条件 (潜行、副手盾) 连续这么多 tick 不满足, 服务端才取消. 客户端同一 tick 松开潜行和左键时算松开,
     * 但松开潜行的包先发出, 松开左键的包可能晚一个 tick 才到, 立刻取消会吞掉客户端已经打出的那一下
     */
    private static final int CONDITION_GRACE = 5;
    /** 蓄力松开、使用中攻击时, 目标离眼睛最远可以比攻击距离多出这么多 (格), 抵消延迟和移动 */
    private static final double REACH_PADDING = 2;
    /** 客户端报的蓄力时长和服务端自己的计时相差不超过这么多 tick 时采用客户端的, 时机和客户端的蓄力条一致 */
    private static final int TICK_TOLERANCE = 3;
    /** 原版斧头打中举盾的玩家时让盾冷却的时长 (tick); 蓄力攻击的盾冷却比它短时不再覆盖 */
    private static final int VANILLA_SHIELD_DISABLE = 100;
    /** LivingEntity#attackStrengthTicker: 原版按它算攻击冷却 */

    private ActionDispatcher() {}

    /* 普通出招 */

    /** 处理客户端的出招包 */
    public static void handleSwing(ServerPlayer player, SwingPacket packet) {
        if (player.isSpectator()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        WeaponMoveSet moves = WeaponMoves.get(false, stack);
        ActionState state = ActionState.get(player);
        if (moves == null || state == null) {
            return;
        }
        int now = player.tickCount;
        // 每 tick 最多出一招, 防止恶意刷包
        if (state.lastSwingPacketTick == now) {
            return;
        }
        state.lastSwingPacketTick = now;
        // 上一招报了打中却一直没等到原版攻击
        flushPending(player, state);

        // 复核输入: 客户端报的输入服务端也认可就用, 否则按服务端的状态重新判定
        float charge = player.getAttackStrengthScale(0.5f);
        InputType input = packet.input();
        int clientStep = packet.step();
        if (!ActionInputs.isAvailable(player, moves, input, charge, ActionInputs.CHARGE_TOLERANCE)) {
            input = ActionInputs.classify(player, moves, charge);
            clientStep = -1;
        }
        int window = ActionInputs.comboWindow(player, moves);
        // 上一招要在记下这一招之前取, 选招钩子 (连段分支) 用; 窗口到期后多容忍一点, 抵消网络抖动
        ActionState.PreviousSwing previous = state.previous(now, ActionState.STEP_TOLERANCE);
        int step = state.accept(input, clientStep, moves.length(input), now, window);
        if (input != packet.input() || step != packet.step()) {
            LOGGER.debug("Corrected swing of {}: client {} #{}, server {} #{}",
                player.getScoreboardName(), packet.input().key(), packet.step() + 1, input.key(), step + 1);
            ModNetwork.get().sendTo(new ActionSyncPacket(input, step, window), player);
        }
        WeaponMove move = ActionInputs.selectMove(player, stack, input, step, moves.get(input, step), previous);
        // 出招者自己已经播放过了, 只发给周围的玩家; 发选定的招式 (可能被连段分支换掉了), 周围玩家不用自己查
        ModNetwork.get().sendToTracking(new PlayMovePacket(player.getId(), move), player);

        // 双持同时打: 副手和主手一起进入攻击间隔, 副手那一下按出招前的副手冷却打
        float offhandCooldown = 1;
        if (move.dualStrike()) {
            offhandCooldown = OffhandCooldownTracker.getCooldown(player);
            DualWield.resetCooldown(player);
        }
        // 出招后攻击冷却减少 (如剑花): 等原版的重置 (跟着挥手包) 以后再补, 见 ActionState#reduceCooldown
        if (move.cooldownReduction() > 0) {
            state.reduceCooldown(move.cooldownReduction(), now);
        }
        Swing swing = new Swing(input, step, move, stack.getItem(), packet.targetId(), now, charge, offhandCooldown);
        if (packet.targetId() == SwingPacket.NO_TARGET) {
            dispatchSwing(player, swing, null);
        } else {
            state.pending = swing;
        }
    }

    /** 原版攻击开始, 在匠魂结算伤害之前. 最低优先级: 被其他模组取消的攻击不会收到 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ActionState state = ActionState.get(player);
        if (state == null || state.pending == null) {
            return;
        }
        Swing swing = state.pending;
        state.pending = null;
        Entity target = event.getTarget();
        if (swing.targetId() == target.getId() && player.getMainHandItem().is(swing.item()) && player.tickCount - swing.tick() <= HIT_TIMEOUT) {
            // 疾跑中的跳劈 (满蓄力时) 补上暴击, 原版和匠魂在疾跑时不算暴击
            boolean sprintCrit = swing.input() == InputType.JUMP && player.isSprinting() && swing.cooldown() > ActionInputs.FULL_CHARGE;
            state.active = new ActiveHit(swing.move().damage(), swing.targetId(), sprintCrit, swing.move().shieldBreak(), swing.move().stagger(),
                swing.move().hitEffect());
            state.bonusKnockback = swing.move().knockback() > 0 ? new BonusKnockback(swing.targetId(), swing.move().knockback()) : null;
            if (swing.move().dualStrike() && DualWield.canStrike(player.getOffhandItem())) {
                state.delayedOffhand = new DelayedOffhand(player.tickCount, player.getOffhandItem().getItem(), target.getId(), swing.offhandCooldown(),
                    swing.move().damage());
            }
            dispatchSwing(player, swing, target);
        } else {
            LOGGER.debug("Attack of {} did not match the reported hit (target {} vs {}, {} ticks), treated as a miss",
                player.getScoreboardName(), target.getId(), swing.targetId(), player.tickCount - swing.tick());
            dispatchSwing(player, swing, null);
        }
    }

    /**
     * 这次攻击对目标造成伤害, 乘上这一招 (或这次蓄力) 的伤害倍率 (护甲减免之前); 这一招配了踉跄、打中效果且真的打到了 (没被盾全挡下)
     * 时给目标. 被盾全挡下时也会走到这里, 伤害为 0; 挡下时破了盾的踉跄和打中效果由 {@link ShieldGuard} (或蓄力攻击的
     * {@link #disableShield}) 给
     */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player) {
            return;
        }
        ActionState state = ActionState.get(player);
        if (state == null || state.active == null || state.active.targetId() != event.getEntity().getId()) {
            return;
        }
        float damage = state.active.damage();
        int stagger = state.active.stagger();
        WeaponMove.MoveEffect hitEffect = state.active.hitEffect();
        state.active = null;
        if (damage != 1) {
            event.setAmount(event.getAmount() * damage);
        }
        if (stagger > 0 && event.getAmount() > 0) {
            Stagger.apply(event.getEntity(), stagger);
        }
        if (hitEffect != null && event.getAmount() > 0) {
            hitEffect.apply(event.getEntity(), player);
        }
    }

    /**
     * 这一招配了额外击退: 加在这次击退上 (击退附魔每级 0.5). 击退事件不带攻击者, 用目标刚记下的 "最后打我的" 找到出招的玩家;
     * 记录在攻击开始时写下, 用掉或到 tick 末尾清掉
     */
    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.getLastHurtByMob() instanceof ServerPlayer player)) {
            return;
        }
        ActionState state = ActionState.get(player);
        if (state != null && state.offhandStrikeTarget == target.getId()) {
            event.setCanceled(true);
            return;
        }
        BonusKnockback bonus = state == null ? null : state.bonusKnockback;
        if (bonus != null && bonus.targetId() == target.getId()) {
            state.bonusKnockback = null;
            event.setStrength(event.getStrength() + bonus.levels() * 0.5f);
        }
    }

    /** 原版疾跑跳劈的暴击倍率 */
    private static final float VANILLA_CRIT = 1.5f;

    /**
     * 补上暴击 (原版本来就暴击的不变): 蓄力攻击在满值保持期间松开且配了暴击; 疾跑中出的跳劈 (原版和匠魂因为在疾跑不算暴击,
     * 见 {@link ActionInputs#meetsCondition}), 按原版的 1.5 倍. 剑气打中的那一下不算原版暴击 (见 {@link SwordQi})
     */
    @SubscribeEvent
    public static void onCriticalHit(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ActionState state = ActionState.get(player);
        if (state == null) {
            return;
        }
        // 剑气打中时玩家可能正好在下落, 原版的跳劈暴击不算, 只有满值时松开才暴击 (下面给)
        if (state.qiStrike && state.forcedCrit <= 0) {
            event.setResult(Event.Result.DENY);
            return;
        }
        if (event.isVanillaCritical()) {
            return;
        }
        float crit = state.forcedCrit;
        if (crit <= 0 && state.active != null && state.active.sprintCrit() && state.active.targetId() == event.getTarget().getId()) {
            crit = VANILLA_CRIT;
        }
        if (crit <= 0) {
            return;
        }
        event.setResult(Event.Result.ALLOW);
        // 匠魂只把倍率大于 1 的算暴击; 配成 1 (只算暴击, 伤害由蓄力倍率决定) 时用比 1 大一点点的数
        event.setDamageModifier(Math.max(crit, Math.nextUp(1f)));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        ActionState state = ActionState.get(player);
        if (state == null) {
            return;
        }
        // 攻击和伤害在同一次处理里完成, 到这里还没用掉说明没有造成伤害 (或没有击退)
        state.active = null;
        state.applyCooldownFloor(player);
        state.bonusKnockback = null;
        if (state.pending != null && player.tickCount - state.pending.tick() > HIT_TIMEOUT) {
            LOGGER.debug("No attack followed the hit reported by {} within {} ticks, treated as a miss", player.getScoreboardName(), HIT_TIMEOUT);
            flushPending(player, state);
        }
        if (state.chargeStart >= 0) {
            tickCharge(player, state);
        }
        DelayedArea delayed = state.delayedArea;
        if (delayed != null && player.tickCount >= delayed.due()) {
            state.delayedArea = null;
            delayedStrike(player, state, delayed);
        }
        DelayedHit hit = state.delayedHit;
        if (hit != null && player.tickCount >= hit.due()) {
            state.delayedHit = null;
            delayedHit(player, state, hit);
        }
        DelayedOffhand offhand = state.delayedOffhand;
        if (offhand != null && player.tickCount >= offhand.due()) {
            state.delayedOffhand = null;
            offhandStrike(player, state, offhand);
        }
        DelayedCharge charge = state.delayedCharge;
        if (charge != null && player.tickCount >= charge.due()) {
            state.delayedCharge = null;
            delayedChargeStrike(player, state, charge);
        }
        SwordQi.tickAll(player, state);
    }

    /**
     * 双持同时打的副手一击: 用副手的武器打主手打中的目标 (匠魂的副手攻击, 副手武器自己的词条、耐久都照常), 伤害和主手那一下叠加,
     * 也乘这一招的伤害倍率. 清掉目标的无敌时间, 否则只能打出两下的差值; 不再击退
     */
    private static void offhandStrike(ServerPlayer player, ActionState state, DelayedOffhand strike) {
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.is(strike.item()) || !DualWield.canStrike(offhand) || !(resolveTarget(player, strike.targetId()) instanceof LivingEntity target)
            || !ToolAttackUtil.isAttackable(player, target)) {
            return;
        }
        LOGGER.debug("Offhand strike of {} on {}: cooldown {}", player.getScoreboardName(), target.getName().getString(),
            String.format("%.2f", strike.cooldown()));
        ToolStack tool = ToolStack.from(offhand);
        target.invulnerableTime = 0;
        state.offhandStrikeTarget = target.getId();
        state.active = new ActiveHit(strike.damage(), target.getId());
        try {
            ToolAttackUtil.performAttack(tool, ToolAttackContext.attacker(player).target(target).cooldown(strike.cooldown())
                .slot(EquipmentSlot.OFFHAND, InteractionHand.OFF_HAND).toolAttributes(tool).build());
        } finally {
            state.offhandStrikeTarget = -1;
            state.active = null;
        }
    }

    /** 下线时取消进行中的蓄力和等着打的范围伤害、追加一击、冲刺后的一击, 还在飞的剑气也散掉 */
    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ActionState state = ActionState.get(player);
            if (state != null) {
                cancelCharge(player, state, false);
                state.delayedArea = null;
                state.delayedHit = null;
                state.delayedOffhand = null;
                state.delayedCharge = null;
                state.swordQi.clear();
            }
        }
    }

    /** 记下的那一招没等到原版攻击, 按挥空触发 */
    private static void flushPending(ServerPlayer player, ActionState state) {
        Swing swing = state.pending;
        if (swing != null) {
            state.pending = null;
            dispatchSwing(player, swing, null);
        }
    }

    /** 对出招的工具上每个词条触发出招钩子; 已经换了武器或工具损坏时不触发. 落空 (target 为 null) 且这一招配了落空惩罚时先给出招者加上 */
    private static void dispatchSwing(ServerPlayer player, Swing swing, @Nullable Entity target) {
        if (target == null && swing.move().missEffect() != null) {
            swing.move().missEffect().apply(player, null);
        }
        ToolStack tool = hookTool(player, swing.item());
        if (tool == null) {
            return;
        }
        SwingContext context = new SwingContext(swing.input(), swing.step(), swing.move(), target, swing.cooldown());
        LOGGER.debug("Swing of {}: {} #{} {} {}", player.getScoreboardName(), swing.input().key(), swing.step() + 1,
            swing.move().animation(), describe(target));
        for (ModifierEntry entry : tool.getModifierList()) {
            entry.getHook(TMMHooks.SWING).onSwing(tool, entry, player, context);
        }
    }

    /* 跟着出招的范围伤害 */

    /**
     * 安排一次跟着出招的范围伤害 (例如连段分支的剑花): delay tick 后打 area 范围内的敌人, exclude (这一招本身打中的目标) 除外,
     * 伤害乘 damage. 到时主手已经不是这把武器就不打. 同一时间只记一个, 新的顶掉旧的.
     * <p>
     * 不当场打: 出招钩子可能在原版攻击结算中途触发 (打中时), 这时再发起攻击会打乱这一下的伤害倍率; delay 为 0 时在这个 tick 末尾打.
     * @param cooldown 出招前的攻击冷却 (0~1), 匠魂按它打折伤害
     */
    public static void scheduleArea(ServerPlayer player, ChargeArea area, float damage, float cooldown, @Nullable Entity exclude, int delay) {
        ActionState state = ActionState.get(player);
        if (state != null) {
            state.delayedArea = new DelayedArea(player.tickCount + Math.max(0, delay), player.getMainHandItem().getItem(), area, damage, cooldown,
                exclude == null ? -1 : exclude.getId());
        }
    }

    /** 到时间了: 武器还在手上就打范围内的敌人, 带横扫音效; 用范围配的击退 (没配时用武器本身的) */
    private static void delayedStrike(ServerPlayer player, ActionState state, DelayedArea delayed) {
        if (hookTool(player, delayed.item()) == null) {
            return;
        }
        ChargeArea area = delayed.area();
        List<LivingEntity> targets = AreaTargets.find(player, area, entity -> entity.getId() != delayed.excludeId());
        LOGGER.debug("Delayed area strike of {}: {} targets, damage x{}, cooldown {}", player.getScoreboardName(), targets.size(),
            String.format("%.2f", delayed.damage()), String.format("%.2f", delayed.cooldown()));
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, player.getSoundSource(),
            0.8f, 1.2f);
        hitAll(player, state, targets, delayed.damage(), delayed.cooldown(), area.knockback(), null, 1);
    }

    /**
     * 安排一次对同一个目标的追加一击 (例如连段分支矿脉锤敲头后的大力下劈): delay tick 后再打 target 一下, 伤害乘 damage.
     * 到时主手已经不是这把武器、目标死了或不在攻击距离内 (加上容差) 就不打. 同一时间只记一个, 新的顶掉旧的; 不当场打的原因同 {@link #scheduleArea}
     * @param cooldown 出招前的攻击冷却 (0~1), 匠魂按它打折伤害
     */
    public static void scheduleHit(ServerPlayer player, Entity target, float damage, float cooldown, int delay) {
        ActionState state = ActionState.get(player);
        if (state != null) {
            state.delayedHit = new DelayedHit(player.tickCount + Math.max(0, delay), player.getMainHandItem().getItem(), target.getId(), damage, cooldown);
        }
    }

    /** 到时间了: 武器还在手上、目标还打得到就再打一下; 清掉目标的无敌时间, 否则上一下的无敌时间内只能打出两下的差值 */
    private static void delayedHit(ServerPlayer player, ActionState state, DelayedHit hit) {
        if (hookTool(player, hit.item()) == null || !(resolveTarget(player, hit.targetId()) instanceof LivingEntity target)) {
            return;
        }
        LOGGER.debug("Follow-up hit of {} on {}: damage x{}, cooldown {}", player.getScoreboardName(), target.getName().getString(),
            String.format("%.2f", hit.damage()), String.format("%.2f", hit.cooldown()));
        target.invulnerableTime = 0;
        hitAll(player, state, List.of(target), hit.damage(), hit.cooldown(), 0, null, 1);
    }

    /* 长按左键蓄力 */

    /** 处理客户端的蓄力包 */
    public static void handleCharge(ServerPlayer player, ChargePacket packet) {
        ActionState state = ActionState.get(player);
        if (state == null) {
            return;
        }
        switch (packet.action()) {
            case START -> startCharge(player, state);
            case RELEASE -> releaseCharge(player, state, packet.targetId(), packet.ticks());
            case CANCEL -> cancelCharge(player, state, false);
            // 紧接着的原版松开右键包用
            case RIGHT_RELEASE -> state.rightReleaseTicks = state.rightChargeItem != null ? packet.ticks() : -1;
        }
    }

    private static void startCharge(ServerPlayer player, ActionState state) {
        // 上一次蓄力没收到松开或取消 (丢包), 先按取消结束
        cancelCharge(player, state, false);
        ItemStack stack = player.getMainHandItem();
        // 摆着架势时是架势中长按左键 (客户端在原版处理按键前读走点击, 这时服务端已经收到了开始使用的包)
        Input input = ChargeAttackModule.clickInput(player);
        ChargeAttackModule charge = ChargeAttackModule.find(stack, input);
        if (player.isSpectator() || charge == null || !charge.canStart(player)) {
            LOGGER.debug("Rejected charge of {}", player.getScoreboardName());
            ModNetwork.get().sendTo(new ActionAnimPacket(player.getId(), ActionAnimPacket.Kind.CHARGE_CANCEL, input.ordinal()), player);
            return;
        }
        // 客户端按下攻击键就发开始, 蓄力时长从这里算起
        state.chargeStart = player.tickCount;
        state.chargeItem = stack.getItem();
        state.chargeLostTicks = 0;
        state.chargeInput = input;
        ModNetwork.get().sendToTracking(new ActionAnimPacket(player.getId(), ActionAnimPacket.Kind.CHARGE_START, input.ordinal()), player);
        LOGGER.debug("Charge of {} started", player.getScoreboardName());
        fireChargeStart(player, state.chargeItem);
    }

    /** 蓄力中每 tick: 武器还在手上、没有开始使用物品 (架势中的除外)、条件满足、没超时就触发 tick 钩子, 否则取消 */
    private static void tickCharge(ServerPlayer player, ActionState state) {
        ItemStack stack = player.getMainHandItem();
        ChargeAttackModule charge = heldCharge(stack, state);
        int ticks = player.tickCount - state.chargeStart;
        boolean usingOther = state.chargeInput != Input.STANCE && player.isUsingItem();
        if (!player.isAlive() || player.isSpectator() || usingOther || !stack.is(state.chargeItem) || charge == null
            || ticks > ChargeAttackModule.MAX_TICKS + CHARGE_GRACE) {
            LOGGER.debug("Charge of {} cancelled by the server after {} ticks", player.getScoreboardName(), ticks);
            cancelCharge(player, state, true);
            return;
        }
        if (charge.canContinue(player)) {
            state.chargeLostTicks = 0;
        } else if (++state.chargeLostTicks > CONDITION_GRACE) {
            LOGGER.debug("Charge of {} cancelled by the server after {} ticks: no longer sneaking, holding a shield or in stance", player.getScoreboardName(), ticks);
            cancelCharge(player, state, true);
            return;
        }
        fireChargeTick(player, state.chargeItem, ticks);
    }

    private static void releaseCharge(ServerPlayer player, ActionState state, int targetId, int clientTicks) {
        // 已经被服务端取消了
        if (state.chargeStart < 0) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        ChargeAttackModule charge = heldCharge(stack, state);
        if (charge == null || !stack.is(state.chargeItem)) {
            cancelCharge(player, state, true);
            return;
        }
        int ticks = reconcileTicks(clientTicks, player.tickCount - state.chargeStart);
        if (charge.requireFull() && !charge.isFull(player, ticks)) {
            LOGGER.debug("Charge of {} released after {} ticks before it was full, cancelled", player.getScoreboardName(), ticks);
            cancelCharge(player, state, true);
            return;
        }
        if (!charge.hasQi(player) && !charge.strikesInstead(player, ticks)) {
            LOGGER.debug("Charge of {} released without enough qi ({} needed), cancelled", player.getScoreboardName(), charge.qiCost());
            cancelCharge(player, state, true);
            return;
        }
        Item item = state.chargeItem;
        state.chargeStart = -1;
        state.chargeItem = null;
        Entity target = resolveTarget(player, targetId);
        boolean sneak = charge.sneakRelease(player);
        ModNetwork.get().sendToTracking(new ActionAnimPacket(player.getId(), releaseKind(sneak), state.chargeInput.ordinal()), player);
        release(player, state, charge, ticks, target, item, sneak);
    }

    /** 告诉周围玩家松开了, 用的是不是潜行松开的那种出手 (sneak_release) */
    private static ActionAnimPacket.Kind releaseKind(boolean sneak) {
        return sneak ? ActionAnimPacket.Kind.CHARGE_RELEASE_SNEAK : ActionAnimPacket.Kind.CHARGE_RELEASE;
    }

    /**
     * 取消进行中的蓄力 (没在蓄力时什么都不做). 武器还在手上时触发取消钩子; 换了武器时那把工具已经不在手上, 不触发
     * @param notifySelf 是否通知玩家本人的客户端停下 (服务端主动取消时)
     */
    private static void cancelCharge(ServerPlayer player, ActionState state, boolean notifySelf) {
        if (state.chargeStart < 0) {
            return;
        }
        int ticks = player.tickCount - state.chargeStart;
        Item item = state.chargeItem;
        state.chargeStart = -1;
        state.chargeItem = null;
        ActionAnimPacket packet = new ActionAnimPacket(player.getId(), ActionAnimPacket.Kind.CHARGE_CANCEL, state.chargeInput.ordinal());
        if (notifySelf) {
            ModNetwork.get().sendToTrackingAndSelf(packet, player);
        } else {
            ModNetwork.get().sendToTracking(packet, player);
        }
        fireChargeCancel(player, item, ticks);
    }

    /** 正在进行的左键蓄力 (长按左键或架势中长按左键) 在这把武器上的配置 */
    @Nullable
    private static ChargeAttackModule heldCharge(ItemStack stack, ActionState state) {
        return ChargeAttackModule.find(stack, state.chargeInput);
    }

    /** 客户端报的蓄力时长和服务端的计时相差不大时用客户端的, 否则用服务端的 */
    private static int reconcileTicks(int clientTicks, int serverTicks) {
        return clientTicks >= 0 && Math.abs(clientTicks - serverTicks) <= TICK_TOLERANCE ? clientTicks : serverTicks;
    }

    /* 长按右键蓄力, 由蓄力攻击模块在匠魂的使用物品流程里调用 */

    /** 开始长按右键蓄力 (已经开始使用物品) */
    public static void startRightCharge(ServerPlayer player) {
        ActionState state = ActionState.get(player);
        if (state == null) {
            return;
        }
        state.rightChargeItem = player.getMainHandItem().getItem();
        state.rightReleaseTicks = -1;
        LOGGER.debug("Right charge of {} started", player.getScoreboardName());
        fireChargeStart(player, state.rightChargeItem);
    }

    /** 长按右键蓄力中, 每 tick 一次 */
    public static void tickRightCharge(ServerPlayer player, int ticks) {
        ActionState state = ActionState.get(player);
        if (state != null && state.rightChargeItem != null && ticks > 0) {
            fireChargeTick(player, state.rightChargeItem, ticks);
        }
    }

    /** 松开右键: 要求蓄满却没蓄满时取消, 否则打出 */
    public static void releaseRightCharge(ServerPlayer player, ChargeAttackModule charge, int serverTicks) {
        ActionState state = ActionState.get(player);
        if (state == null || state.rightChargeItem == null) {
            return;
        }
        Item item = state.rightChargeItem;
        state.rightChargeItem = null;
        int ticks = reconcileTicks(state.rightReleaseTicks, serverTicks);
        state.rightReleaseTicks = -1;
        if (charge.requireFull() && !charge.isFull(player, ticks) || !charge.hasQi(player) && !charge.strikesInstead(player, ticks)) {
            LOGGER.debug("Right charge of {} released after {} ticks before it was full or without enough qi, cancelled", player.getScoreboardName(), ticks);
            ModNetwork.get().sendToTracking(new ActionAnimPacket(player.getId(), ActionAnimPacket.Kind.CHARGE_CANCEL, Input.RIGHT.ordinal()), player);
            fireChargeCancel(player, item, ticks);
            return;
        }
        // 松开那一刻是否按着潜行: 客户端在同一时刻看的, 它的潜行状态比松开右键的包先到
        boolean sneak = charge.sneakRelease(player);
        Entity target = charge.area(sneak) != null || charge.projectile(player, ticks) != null ? null : pickTarget(player);
        ModNetwork.get().sendToTracking(new ActionAnimPacket(player.getId(), releaseKind(sneak), Input.RIGHT.ordinal()), player);
        release(player, state, charge, ticks, target, item, sneak);
    }

    /** 右键的使用结束了 (松开以后也会调用): 没有松开就结束的 (换快捷栏、死亡等) 按取消处理 */
    public static void endRightCharge(ServerPlayer player, int ticks) {
        ActionState state = ActionState.get(player);
        if (state == null || state.rightChargeItem == null) {
            return;
        }
        Item item = state.rightChargeItem;
        state.rightChargeItem = null;
        state.rightReleaseTicks = -1;
        LOGGER.debug("Right charge of {} cancelled after {} ticks", player.getScoreboardName(), ticks);
        ModNetwork.get().sendToTracking(new ActionAnimPacket(player.getId(), ActionAnimPacket.Kind.CHARGE_CANCEL, Input.RIGHT.ordinal()), player);
        fireChargeCancel(player, item, ticks);
    }

    /** 服务端自己看准星对着的实体 (长按右键松开时客户端不报目标), 规则同 {@link #resolveTarget} */
    @Nullable
    private static Entity pickTarget(ServerPlayer player) {
        double reach = player.getEntityReach();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1);
        Vec3 end = eye.add(look.scale(reach));
        // 方块挡住的部分不算
        HitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
        }
        AABB area = player.getBoundingBox().expandTowards(look.scale(reach)).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, area, entity -> !entity.isSpectator() && entity.isPickable(), eye.distanceToSqr(end));
        return hit == null ? null : validTarget(player, hit.getEntity());
    }

    /* 蓄力松开 */

    /**
     * 松开蓄力: 找目标, 触发蓄力钩子, 再用主手武器打出. 伤害按蓄力值乘倍率; 满值保持期间松开且配了暴击时算暴击;
     * 配了范围的打范围内所有敌人 (配了击退的向外击退), 配了剑气的放出剑气 (碰到敌人才打, 见 {@link SwordQi}), 否则打准星对着的目标;
     * 目标挨打前在举盾的, 让盾冷却. 范围配了冲刺的先不打, 等冲完再打, 见 {@link #delayedChargeStrike}
     * @param aimed 准星对着的目标, 配了范围或剑气时不用
     * @param sneak 松开那一刻按着潜行, 用 sneak_release 那种出手 (见 {@link ChargeAttackModule#sneakRelease(Player)})
     */
    private static void release(ServerPlayer player, ActionState state, ChargeAttackModule charge, int ticks, @Nullable Entity aimed, Item item,
                                boolean sneak) {
        float value = charge.charge(player, ticks);
        boolean peak = charge.isPeak(player, ticks);
        float damage = charge.damage(value);
        float cooldown = charge.attackCooldown(player, ticks);
        ChargeArea area = charge.area(sneak);
        ChargeProjectile projectile = area == null ? charge.projectile(player, ticks) : null;
        // 剑气要求蓄满却没蓄满: 不放剑气, 改为往前砍一下 (打准星对着的目标), 算普通攻击, 不扣气
        boolean strikeInstead = area == null && charge.strikesInstead(player, ticks);
        WeaponMove move = new WeaponMove(charge.releaseAnimation(player, sneak), null, damage);
        // 打出后一段时间内不能再蓄力 (例如转圈的动作做完之前), 客户端松开时也自己加上了
        charge.startRecovery(player, item);
        // 配了 qi_cost 的松开就扣气 (前面已经确认够了), 打没打中都扣; 改为往前砍一下的不扣
        if (!strikeInstead) {
            charge.consumeQi(player);
        }
        if (area != null && area.dash() > 0) {
            // 先冲过去再打: 冲刺由客户端做 (玩家的移动由客户端决定), 等冲完在玩家那时的位置、按松开时的朝向打. 伤害和攻击冷却按松开时算,
            // 攻击冷却也在松开时重置 (客户端松开时已经重置, 两边一致)
            LOGGER.debug("Charge of {} released after {} ticks{}: charge {}{}, damage x{}, cooldown {}, dash {} then strike", player.getScoreboardName(), ticks,
                sneak ? " (sneaking)" : "", String.format("%.2f", value), peak ? " (peak)" : "", String.format("%.2f", damage),
                String.format("%.2f", cooldown), area.dash());
            state.delayedCharge = new DelayedCharge(player.tickCount + ChargeArea.DASH_TICKS + 1, item, charge, area, move, ticks, value, peak, damage, cooldown,
                player.getYRot());
            afterAreaRelease(player, charge);
            return;
        }
        List<LivingEntity> targets = area != null ? AreaTargets.find(player, area, entity -> true) : List.of();
        LOGGER.debug("Charge of {} released after {} ticks (full at {}){}: charge {}{}, damage x{}, cooldown {}, {}", player.getScoreboardName(), ticks,
            String.format("%.1f", charge.fullTime(player)), sneak ? " (sneaking)" : "", String.format("%.2f", value), peak ? " (peak)" : "",
            String.format("%.2f", damage), String.format("%.2f", cooldown),
            area != null ? targets.size() + (area.around() ? " targets around" : " targets ahead") : projectile != null ? "sword qi"
                : (strikeInstead ? "not full, plain strike at " : "") + describe(aimed));
        fireChargeRelease(player, item, new ChargeContext(ticks, value, peak, charge, move, area != null || projectile != null ? null : aimed, targets.size()));
        state.forcedCrit = peak ? charge.peakCrit() : 0;
        // 储气按蓄力攻击打中攒 (剑气放出去时不打, 打中时另算); 改为往前砍一下的按普通攻击攒
        state.chargeStrike = projectile == null && !strikeInstead;
        state.chargeQiGained = false;
        try {
            if (area != null) {
                areaStrike(player, state, charge, area, value, damage, cooldown, targets, player.getYRot());
                afterAreaRelease(player, charge);
            } else if (projectile != null) {
                // 剑气: 现在只放出去, 碰到敌人时再按松开时的伤害倍率、攻击冷却和暴击打
                SwordQi.launch(player, state, item, projectile, damage, cooldown, peak ? charge.peakCrit() : 0, charge.hitEffect());
                player.resetAttackStrengthTicker();
            } else {
                Player blocker = blockingPlayer(aimed);
                // 跟攻速挂钩的蓄力: 攻击冷却按蓄力进度算 (同范围攻击), 蓄力前恢复了多少不算, 点一下就松开只有约 2 成伤害
                if (charge.fullAttacks() > 0) {
                    setAttackStrength(player, cooldown);
                }
                strike(player, state, damage, aimed, charge.hitEffect());
                disableShield(blocker, charge, value);
            }
        } finally {
            state.forcedCrit = 0;
            state.chargeStrike = false;
        }
    }

    /** 范围攻击打出后: 造成伤害的重置攻击冷却; 不造成伤害的 (只拉人) 不进入攻击冷却, 拉过来可以马上打 */
    private static void afterAreaRelease(ServerPlayer player, ChargeAttackModule charge) {
        if (charge.dealsDamage()) {
            player.resetAttackStrengthTicker();
        } else {
            // 这时客户端只在本地挥手, 不发挥手包 (见 ActionInputClient#strikeLocally), 由这里转发给周围玩家;
            // 不能调 swing(hand): ServerPlayer 的这个方法会重置攻击冷却
            player.swing(InteractionHand.MAIN_HAND, false);
        }
    }

    /** 触发蓄力松开的钩子; 主手已经不是这把武器时不触发 */
    private static void fireChargeRelease(ServerPlayer player, Item item, ChargeContext context) {
        ToolStack tool = hookTool(player, item);
        if (tool != null) {
            for (ModifierEntry entry : tool.getModifierList()) {
                entry.getHook(TMMHooks.CHARGE).onChargeRelease(tool, entry, player, context);
            }
        }
    }

    /**
     * 先冲刺再打的蓄力范围攻击冲完了: 武器还在手上就在玩家现在的位置、按松开时的朝向找目标, 触发蓄力钩子, 打范围内的敌人
     * (伤害、攻击冷却、暴击按松开时算的)
     */
    private static void delayedChargeStrike(ServerPlayer player, ActionState state, DelayedCharge delayed) {
        if (hookTool(player, delayed.item()) == null) {
            return;
        }
        ChargeArea area = delayed.area();
        List<LivingEntity> targets = AreaTargets.find(player, player.position(), AreaTargets.facing(delayed.yaw()), area, entity -> true);
        LOGGER.debug("Dash strike of {}: {} targets ahead, damage x{}, cooldown {}", player.getScoreboardName(), targets.size(),
            String.format("%.2f", delayed.damage()), String.format("%.2f", delayed.cooldown()));
        ChargeAttackModule charge = delayed.charge();
        fireChargeRelease(player, delayed.item(), new ChargeContext(delayed.ticks(), delayed.value(), delayed.peak(), charge, delayed.release(), null,
            targets.size()));
        state.forcedCrit = delayed.peak() ? charge.peakCrit() : 0;
        state.chargeStrike = true;
        state.chargeQiGained = false;
        try {
            areaStrike(player, state, charge, area, delayed.value(), delayed.damage(), delayed.cooldown(), targets, delayed.yaw());
        } finally {
            state.forcedCrit = 0;
            state.chargeStrike = false;
        }
    }

    /**
     * 范围攻击: 剑风 (和刀光) 和音效, 然后依次打范围内的每个敌人; 配了击退的向外击退, 否则用武器本身的击退
     * @param cooldown 这一下的攻击冷却 (匠魂按它打折伤害), 见 {@link ChargeAttackModule#attackCooldown}
     * @param yaw      剑风按这个朝向 (度) 摆
     */
    private static void areaStrike(ServerPlayer player, ActionState state, ChargeAttackModule charge, ChargeArea area, float value, float damage,
                                   float cooldown, List<LivingEntity> targets, float yaw) {
        ServerLevel level = player.serverLevel();
        if (damage > 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, player.getSoundSource(), 1,
                area.around() ? 0.8f : 1.0f);
            SlashEffects.play(player, area, yaw);
        } else {
            // 只拉 / 推, 不攻击: 收线的声音
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, player.getSoundSource(), 1, 0.8f);
        }
        hitAll(player, state, targets, damage, cooldown, area.knockback() * (0.5f + 0.5f * value), charge, value);
    }

    /**
     * 用主手武器依次打每个目标 (匠魂的额外攻击: 不横扫, 不重置攻击冷却), 伤害乘 damage; damage 为 0 时不攻击, 只拉 / 推
     * @param cooldown  这一下的攻击冷却, 匠魂按它打折伤害
     * @param knockback 大于 0 时向外击退这么多, 小于 0 时往玩家这里拉 (见 {@link #pull}), 都不用武器本身的击退
     * @param charge    蓄力攻击时给, 用来让举盾的目标的盾冷却; 其他时候为 null
     * @param value     蓄力值, 盾冷却按它缩放
     */
    private static void hitAll(ServerPlayer player, ActionState state, List<LivingEntity> targets, float damage, float cooldown, float knockback,
                               @Nullable ChargeAttackModule charge, float value) {
        ItemStack stack = player.getMainHandItem();
        if (targets.isEmpty() || !stack.is(TinkerTags.Items.MODIFIABLE)) {
            return;
        }
        ToolStack tool = ToolStack.from(stack);
        state.suppressKnockback = knockback != 0;
        try {
            for (LivingEntity target : targets) {
                if (!ToolAttackUtil.canPerformAttack(tool)) {
                    break;
                }
                if (!ToolAttackUtil.isAttackable(player, target)) {
                    continue;
                }
                Player blocker = blockingPlayer(target);
                if (damage > 0) {
                    state.active = new ActiveHit(damage, target.getId(), charge == null ? null : charge.hitEffect());
                    ToolAttackUtil.performAttack(tool, ToolAttackContext.attacker(player).target(target).hand(InteractionHand.MAIN_HAND)
                        .cooldown(cooldown).extraAttack().applyAttributes().build());
                    state.active = null;
                }
                if (knockback > 0) {
                    // 方向参数是从目标指向攻击者, 击退朝反方向 (向外); 玩家的速度靠 hurtMarked 同步
                    target.knockback(knockback, player.getX() - target.getX(), player.getZ() - target.getZ());
                    target.hurtMarked = true;
                } else if (knockback < 0) {
                    pull(player, target, -knockback);
                }
                if (charge != null) {
                    disableShield(blocker, charge, value);
                }
            }
        } finally {
            state.suppressKnockback = false;
            state.active = null;
        }
    }

    /** 拉人时停在离玩家多远 (格) */
    private static final double PULL_STOP = 1.3;
    /** 拉人时目标一共走出初速度的几倍 (实测) */
    private static final double PULL_TRAVEL = 4.8;
    /** 拉人的最大水平速度 (格 / tick) */
    private static final double PULL_MAX_SPEED = 1.2;

    /**
     * 把目标往玩家这里拉: 稍微挑起来, 水平速度按距离算, strength 为 1 时大约落在身前 {@link #PULL_STOP} 格.
     * 腾空约 8 tick, 落地后再滑一点, 一共走出初速度的 4.8 倍左右 (在平地上用盔甲架实测). 按目标的击退抗性减弱; 玩家的速度靠 hurtMarked 同步
     */
    private static void pull(ServerPlayer player, LivingEntity target, float strength) {
        double dx = player.getX() - target.getX();
        double dz = player.getZ() - target.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        double scale = strength * (1 - Math.min(1, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
        if (distance <= PULL_STOP || scale <= 0) {
            return;
        }
        double speed = Math.min(PULL_MAX_SPEED, (distance - PULL_STOP) / PULL_TRAVEL * scale);
        Vec3 motion = target.getDeltaMovement();
        target.setDeltaMovement(dx / distance * speed, target.onGround() ? Math.max(motion.y, 0.3) : motion.y, dz / distance * speed);
        target.hasImpulse = true;
        target.hurtMarked = true;
    }

    /** 正在举盾的玩家目标, 否则为 null */
    @Nullable
    private static Player blockingPlayer(@Nullable Entity target) {
        return target instanceof Player other && other.isBlocking() ? other : null;
    }

    /**
     * 目标挨打前在举盾: 让它的盾冷却 (按蓄力值缩放) 并放下. 斧头这一下已经让盾冷却了 (原版固定 5 秒) 时, 只在更长时覆盖.
     * 这算破了盾, 蓄力攻击配了打中效果 ({@code hit_effect}) 的照样给
     * @param blocker 挨打前在举盾的玩家, 没有时什么都不做
     */
    private static void disableShield(@Nullable Player blocker, ChargeAttackModule charge, float value) {
        int ticks = Math.round(charge.shieldCooldown() * value);
        if (blocker == null || ticks <= 0) {
            return;
        }
        if (charge.hitEffect() != null) {
            charge.hitEffect().apply(blocker, null);
        }
        if (blocker.isBlocking()) {
            blocker.getCooldowns().addCooldown(blocker.getUseItem().getItem(), ticks);
            blocker.stopUsingItem();
            // 盾破的音效
            blocker.level().broadcastEntityEvent(blocker, (byte) 30);
        } else if (ticks > VANILLA_SHIELD_DISABLE) {
            // 已经被这一下放下了: 盾还在手上且在冷却, 就延长
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack shield = blocker.getItemInHand(hand);
                if (ActionInputs.isShield(shield) && blocker.getCooldowns().isOnCooldown(shield.getItem())) {
                    blocker.getCooldowns().addCooldown(shield.getItem(), ticks);
                }
            }
        }
    }

    private static void fireChargeStart(ServerPlayer player, Item item) {
        ToolStack tool = hookTool(player, item);
        if (tool != null) {
            for (ModifierEntry entry : tool.getModifierList()) {
                entry.getHook(TMMHooks.CHARGE).onChargeStart(tool, entry, player);
            }
        }
    }

    private static void fireChargeTick(ServerPlayer player, Item item, int ticks) {
        ToolStack tool = hookTool(player, item);
        if (tool != null) {
            for (ModifierEntry entry : tool.getModifierList()) {
                entry.getHook(TMMHooks.CHARGE).onChargeTick(tool, entry, player, ticks);
            }
        }
    }

    /** 触发取消钩子; 换了武器时那把工具已经不在手上, 不触发 */
    private static void fireChargeCancel(ServerPlayer player, @Nullable Item item, int ticks) {
        ToolStack tool = item == null ? null : hookTool(player, item);
        if (tool != null) {
            for (ModifierEntry entry : tool.getModifierList()) {
                entry.getHook(TMMHooks.CHARGE).onChargeCancel(tool, entry, player, ticks);
            }
        }
    }

    /* 使用中攻击 */

    /** 处理客户端的使用中攻击包 */
    public static void handleUsingAttack(ServerPlayer player, UsingAttackPacket packet) {
        if (player.isSpectator()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        WeaponMoveSet moves = WeaponMoves.get(false, stack);
        UsingAttackConfig config = moves == null ? null : moves.usingAttack();
        ActionState state = ActionState.get(player);
        if (config == null || state == null) {
            return;
        }
        int now = player.tickCount;
        // 每 tick 最多一下
        if (state.lastUsingAttackTick == now) {
            return;
        }
        if (!config.canAttack(player)) {
            LOGGER.debug("Rejected using attack of {}: not blocking with an offhand shield", player.getScoreboardName());
            return;
        }
        float strength = player.getAttackStrengthScale(0.5f);
        if (config.fullCharge() && strength <= ActionInputs.FULL_CHARGE - ActionInputs.CHARGE_TOLERANCE) {
            LOGGER.debug("Rejected using attack of {}: attack strength {}", player.getScoreboardName(), strength);
            return;
        }
        state.lastUsingAttackTick = now;
        int step = state.nextUsingStep(config.moves().size(), now, ActionInputs.comboWindow(player, moves));
        WeaponMove move = config.get(step);
        Entity target = resolveTarget(player, packet.targetId());
        ModNetwork.get().sendToTracking(new ActionAnimPacket(player.getId(), ActionAnimPacket.Kind.USING_ATTACK, step), player);
        LOGGER.debug("Using attack of {}: #{} {} {}", player.getScoreboardName(), step + 1, move.animation(), describe(target));
        ToolStack tool = hookTool(player, stack.getItem());
        if (tool != null) {
            UsingAttackContext context = new UsingAttackContext(step, move, player.getUsedItemHand(), target);
            for (ModifierEntry entry : tool.getModifierList()) {
                entry.getHook(TMMHooks.USING_ATTACK).onUsingAttack(tool, entry, player, context);
            }
        }
        strike(player, state, move.damage(), target, null);
    }

    /* 共用 */

    /** 把玩家的攻击冷却设成 cooldown (0~1), 接下来的原版攻击 (和匠魂) 按它打折伤害 */
    private static void setAttackStrength(Player player, float cooldown) {
        ActionState.setAttackStrength(player, cooldown);
    }

    /**
     * 用主手武器打一下: 走原版 / 匠魂的正常攻击流程 (匠魂的近战钩子、暴击、横扫等照常生效), 对目标的伤害乘上 damage.
     * 挥空时只重置攻击冷却
     * @param hitEffect 打中时给目标的效果, 没有时为 null
     */
    private static void strike(ServerPlayer player, ActionState state, float damage, @Nullable Entity target, @Nullable WeaponMove.MoveEffect hitEffect) {
        if (target != null) {
            state.active = new ActiveHit(damage, target.getId(), hitEffect);
            // 挥手由出招者的客户端发 (原版挥手包), 服务端转发给周围玩家, 这里不再重复
            player.attack(target);
            state.active = null;
        }
        // 匠魂接管攻击后跳过了原版 Player#attack 里重置攻击冷却的那一步, 挥空时原版服务端也不重置;
        // 客户端这时已经重置, 这里也重置, 两端的攻击冷却保持一致
        player.resetAttackStrengthTicker();
    }

    /** 客户端报的目标: 存在、活着、可以攻击、在攻击距离内 (加上容差), 否则按挥空 */
    @Nullable
    private static Entity resolveTarget(ServerPlayer player, int targetId) {
        if (targetId == SwingPacket.NO_TARGET) {
            return null;
        }
        Entity entity = player.level().getEntity(targetId);
        return entity == null ? null : validTarget(player, entity);
    }

    /** 和原版服务端处理攻击包时一样, 不能攻击掉落物、经验球、箭和自己; 还要活着、在攻击距离内 (加上容差) */
    @Nullable
    private static Entity validTarget(ServerPlayer player, Entity entity) {
        if (entity == player || !entity.isAlive() || !entity.isAttackable()
            || entity instanceof ItemEntity || entity instanceof ExperienceOrb || entity instanceof AbstractArrow) {
            return null;
        }
        return player.canReach(entity, REACH_PADDING) ? entity : null;
    }

    /** 主手的匠魂工具, 用来触发钩子; 主手已经不是这把武器、不是匠魂工具或已损坏时返回 null */
    @Nullable
    static ToolStack hookTool(ServerPlayer player, Item item) {
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(item) || !stack.is(TinkerTags.Items.MODIFIABLE)) {
            return null;
        }
        ToolStack tool = ToolStack.from(stack);
        return tool.isBroken() ? null : tool;
    }

    private static String describe(@Nullable Entity target) {
        return target != null ? "hit " + target.getName().getString() : "miss";
    }
}
