package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * 玩家的动作状态, 两端各有一份, 挂在匠魂给所有生物附加的数据上, 不存盘.
 * <ul>
 *   <li>连段: 上一次出招的输入、第几下、出招和窗口到期的 tick. 客户端用来预测, 服务端是准的, 不一致时服务端发包纠正.
 *       选招钩子靠它知道上一招是什么 ({@link #previous}), 用来做"跳劈后接左键"这类连段分支.</li>
 *   <li>服务端: 客户端报了打中、正在等原版攻击包的那一下 ({@link #pending}), 以及正在结算伤害的那一下 ({@link #active}).</li>
 *   <li>服务端: 正在进行的长按左键蓄力 ({@link #chargeStart}) 和长按右键蓄力 ({@link #rightChargeItem}), 使用中攻击的连段.</li>
 * </ul>
 * 时间都用玩家自己的 tickCount, 两端各算各的.
 */
public final class ActionState {
    private static final TinkerDataCapability.ComputableDataKey<ActionState> KEY =
        TinkerDataCapability.ComputableDataKey.of(new ResourceLocation(TinkersMastermind.MOD_ID, "action_state"), ActionState::new);
    /** 服务端复核连段时, 窗口到期前后各容忍这么多 tick, 抵消网络抖动 */
    public static final int STEP_TOLERANCE = 2;
    /** 原版攻击冷却的计数 (LivingEntity#attackStrengthTicker), 开发和正式环境都能用这个名字找到 */
    private static final Field ATTACK_STRENGTH_TICKER = ObfuscationReflectionHelper.findField(LivingEntity.class, "f_20922_");
    /** 出招后这么多 tick 内补攻击冷却 (见 {@link #reduceCooldown}): 服务端的原版重置跟着挥手包来, 偶尔会晚一点 */
    private static final int COOLDOWN_FLOOR_TICKS = 2;

    /**
     * 服务端记录的一次出招
     * @param cooldown 出招前的攻击冷却 (0~1), 范围伤害等跟着这一下打的额外攻击用
     * @param offhandCooldown 出招前副手的攻击冷却 (0~1), 双持同时打时副手那一下用; 不是双持招时为 1
     */
    record Swing(InputType input, int step, WeaponMove move, Item item, int targetId, int tick, float cooldown, float offhandCooldown) {}

    /**
     * 上一招, 见 {@link #previous}
     * @param input    上一招的输入
     * @param step     上一招是这种输入的第几下, 从 0 开始
     * @param ticksAgo 隔了多少 tick
     */
    public record PreviousSwing(InputType input, int step, int ticksAgo) {}

    /**
     * 服务端: 过一会儿再打的范围伤害 (例如剑花转起来时), 到时武器还在手上才打
     * @param due      哪个 tick 打
     * @param item     出招的武器
     * @param area     范围
     * @param damage   伤害倍率
     * @param cooldown 攻击冷却 (出招前的)
     * @param excludeId 不打的实体 (这一招本身打中的目标), 没有时为 -1
     */
    record DelayedArea(int due, Item item, ChargeArea area, float damage, float cooldown, int excludeId) {}

    /**
     * 服务端: 过一会儿对同一个目标再打一下 (例如矿脉锤敲头后的大力下劈), 到时武器还在手上、目标还在攻击距离内才打
     * @param due      哪个 tick 打
     * @param item     出招的武器
     * @param targetId 目标
     * @param damage   伤害倍率
     * @param cooldown 攻击冷却 (出招前的)
     */
    record DelayedHit(int due, Item item, int targetId, float damage, float cooldown) {}

    /**
     * 服务端: 双持同时打时副手的那一下, 主手打中后在这个 tick 末尾打 (不在主手攻击结算中途打), 到时副手还拿着这把武器、目标还在攻击距离内才打
     * @param due      哪个 tick 打
     * @param item     副手的武器
     * @param targetId 目标 (主手打中的)
     * @param cooldown 副手的攻击冷却 (出招前的)
     */
    record DelayedOffhand(int due, Item item, int targetId, float cooldown, float damage) {}

    /**
     * 服务端: 先冲刺再打的蓄力范围攻击 (例如潜行松开的居合), 松开时已经算好伤害和冷却, 冲完 (due) 时在玩家那时的位置打; 到时武器还在手上才打
     * @param due     哪个 tick 打
     * @param item    蓄力的武器
     * @param charge  蓄力攻击的配置
     * @param area    这次出手的范围
     * @param release 松开时的一招 (动作和伤害倍率), 蓄力钩子用
     * @param ticks   蓄了多少 tick
     * @param value   蓄力值
     * @param peak    是否在满值保持期间松开
     * @param damage  伤害倍率
     * @param cooldown 攻击冷却 (松开时的, 匠魂按它打折伤害)
     * @param yaw     松开时的朝向 (度), 范围按它摆
     */
    record DelayedCharge(int due, Item item, ChargeAttackModule charge, ChargeArea area, WeaponMove release, int ticks, float value, boolean peak,
                         float damage, float cooldown, float yaw) {}

    /** 服务端: 这一下攻击对这个目标额外加的击退 (击退附魔等级) */
    record BonusKnockback(int targetId, float levels) {}

    /**
     * 服务端: 正在结算伤害的一下攻击, 对这个目标造成的伤害乘上 damage
     * @param sprintCrit  疾跑中的跳劈: 原版和匠魂因为在疾跑不算暴击, 由 ActionDispatcher.onCriticalHit 补上
     * @param shieldBreak 这一招的破盾等级, 目标举盾挡下时 {@link ShieldGuard} 用
     * @param stagger     打中时给目标踉跄多少 tick, 见 {@link Stagger}
     * @param hitEffect   打中时给目标的效果 (规则同踉跄), 没有时为 null, 见 {@link WeaponMove#hitEffect}
     */
    record ActiveHit(float damage, int targetId, boolean sprintCrit, ShieldBreak shieldBreak, int stagger, @Nullable WeaponMove.MoveEffect hitEffect) {
        ActiveHit(float damage, int targetId) {
            this(damage, targetId, null);
        }

        ActiveHit(float damage, int targetId, @Nullable WeaponMove.MoveEffect hitEffect) {
            this(damage, targetId, false, ShieldBreak.NONE, 0, hitEffect);
        }
    }

    @Nullable
    private InputType lastInput;
    private int lastStep;
    private int lastTick;
    private int comboExpire;

    /** 服务端: 客户端报了打中, 正在等随后的原版攻击包 */
    @Nullable
    Swing pending;
    /** 服务端: 攻击正在进行, 等它的伤害事件 */
    @Nullable
    ActiveHit active;
    /** 服务端: 上一次收到出招包的 tick, 每 tick 最多处理一次 */
    int lastSwingPacketTick = Integer.MIN_VALUE;
    /** 服务端: 上一次收到使用中攻击包的 tick, 每 tick 最多处理一次 */
    int lastUsingAttackTick = Integer.MIN_VALUE;
    /** 服务端: 正在蓄力时为开始蓄力的 tick, 没在蓄力时为 -1 */
    int chargeStart = -1;
    /** 服务端: 蓄力用的武器, 换了就取消 */
    @Nullable
    Item chargeItem;
    /** 服务端: 蓄力的条件 (潜行、副手盾、架势) 已经连续多少 tick 不满足 */
    int chargeLostTicks;
    /** 服务端: 正在进行的左键蓄力是长按左键还是架势中长按左键 */
    ChargeAttackModule.Input chargeInput = ChargeAttackModule.Input.LEFT;
    /** 服务端: 正在长按右键蓄力时为用的武器, 没在蓄力 (或已经松开、取消) 时为 null */
    @Nullable
    Item rightChargeItem;
    /** 服务端: 客户端报的长按右键蓄力时长, 紧接着的松开右键用; 没报时为 -1 */
    int rightReleaseTicks = -1;
    /** 服务端: 蓄力攻击正在结算, 大于 0 时这次攻击算暴击, 为暴击倍率 */
    float forcedCrit;
    /** 服务端: 蓄力攻击的范围攻击正在结算且配了击退, 不用武器本身的击退 */
    boolean suppressKnockback;
    /** 服务端: 等着打的范围伤害, 没有时为 null; 新的会顶掉旧的 */
    @Nullable
    DelayedArea delayedArea;
    /** 服务端: 等着打的追加一击, 没有时为 null; 新的会顶掉旧的 */
    @Nullable
    DelayedHit delayedHit;
    /** 服务端: 等着打的双持副手一击, 没有时为 null */
    @Nullable
    DelayedOffhand delayedOffhand;
    /** 服务端: 等着打的先冲刺再打的蓄力范围攻击, 没有时为 null; 新的会顶掉旧的 */
    @Nullable
    DelayedCharge delayedCharge;
    /** 服务端: 还在飞的剑气, 见 {@link SwordQi} */
    final List<SwordQi> swordQi = new ArrayList<>();
    /** 服务端: 剑气打中的那一下正在结算, 不算原版的跳劈暴击 (只有蓄力满值时松开才暴击) */
    boolean qiStrike;
    /** 服务端: 蓄力攻击松开的那一下 (范围或单体, 剑气不算) 正在结算, 储气按蓄力攻击打中攒 (见 {@link QiEnergyModule}) */
    boolean chargeStrike;
    /** 服务端: 这次蓄力松开已经攒过气了, 打中几个都只攒一次 */
    boolean chargeQiGained;
    /** 服务端: 双持副手一击正在结算时为目标, 这一下不击退 (主手那一下已经击退过); 否则为 -1 */
    int offhandStrikeTarget = -1;
    /** 服务端: 正在结算的这一下攻击要加的击退, 用掉或到 tick 末尾清掉 */
    @Nullable
    BonusKnockback bonusKnockback;

    private int usingStep;
    private int usingExpire = Integer.MIN_VALUE;
    /** 出招后攻击冷却至少从这个进度开始恢复 (招式的 cooldown_reduction), 到 cooldownFloorUntil 为止; 没有时 until 为 -1 */
    private float cooldownFloor;
    private int cooldownFloorUntil = -1;

    /**
     * 这一招配了攻击冷却减少 ({@link WeaponMove#cooldownReduction}): 出招时调用 (两端各自), 之后每 tick 末尾调 {@link #applyCooldownFloor}.
     * 原版在出招之后才重置攻击冷却 (客户端在同一 tick 稍后, 服务端收到挥手包时), 所以不能当场改, 等重置以后再把冷却抬到这个进度
     */
    public void reduceCooldown(float reduction, int now) {
        cooldownFloor = reduction;
        cooldownFloorUntil = now + COOLDOWN_FLOOR_TICKS;
    }

    /** 每 tick 末尾调用 (两端): 出招后的几 tick 内, 攻击冷却低于 {@link #reduceCooldown} 定的进度就抬上去 */
    public void applyCooldownFloor(Player player) {
        if (cooldownFloorUntil < 0) {
            return;
        }
        if (player.tickCount > cooldownFloorUntil) {
            cooldownFloorUntil = -1;
            return;
        }
        // 冷却按整 tick 计, 四舍五入到最近的 tick (间隔 12.5 tick 时补 3 tick, 向下取整只有 2 tick 即 16%)
        int ticks = Math.round(cooldownFloor * player.getCurrentItemAttackStrengthDelay());
        try {
            if (ATTACK_STRENGTH_TICKER.getInt(player) < ticks) {
                ATTACK_STRENGTH_TICKER.setInt(player, ticks);
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 把玩家的攻击冷却设成 cooldown (0~1), 接下来的原版攻击 (和匠魂) 按它打折伤害 */
    public static void setAttackStrength(Player player, float cooldown) {
        try {
            ATTACK_STRENGTH_TICKER.setInt(player, Mth.floor(cooldown * player.getCurrentItemAttackStrengthDelay()));
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 玩家的动作状态; 理论上不会为 null (匠魂给所有生物都附加了数据) */
    @Nullable
    public static ActionState get(Player player) {
        TinkerDataCapability.Holder data = TinkerDataCapability.getData(player);
        return data == null ? null : data.computeIfAbsent(KEY);
    }

    /**
     * 客户端预测: 这次出招是连段的第几下, 并记下来
     * @param length 这种输入的招式序列长度
     * @param window 连段窗口, 见 {@link ActionInputs#comboWindow}
     */
    public int advance(InputType input, int length, int now, int window) {
        int step = nextStep(input, length, now, 0);
        record(input, step, now + window);
        lastTick = now;
        return step;
    }

    /**
     * 上一招, 还在它的连段窗口内才算, 否则 (或者还没出过招) 为 null. 要在 {@link #advance} / {@link #accept} 之前取, 之后就是这一招了
     * @param tolerance 窗口到期后还容忍多少 tick: 客户端预测用 0, 服务端复核用 {@link #STEP_TOLERANCE} 抵消网络抖动
     */
    @Nullable
    public PreviousSwing previous(int now, int tolerance) {
        return lastInput != null && now <= comboExpire + tolerance ? new PreviousSwing(lastInput, lastStep, now - lastTick) : null;
    }

    /**
     * 服务端复核客户端报的连段步: 和服务端算的一致就用; 不一致但正好卡在窗口到期前后 (网络抖动) 时也采用客户端的;
     * 否则用服务端算的. 结果会记下来
     * @param clientStep 客户端报的第几下, 输入被服务端改掉时传 -1
     */
    public int accept(InputType input, int clientStep, int length, int now, int window) {
        int step = nextStep(input, length, now, 0);
        if (clientStep != step && clientStep >= 0 && clientStep < length && input == lastInput && Math.abs(now - comboExpire) <= STEP_TOLERANCE) {
            int continued = (lastStep + 1) % length;
            if (clientStep == continued || clientStep == 0) {
                step = clientStep;
            }
        }
        record(input, step, now + window);
        lastTick = now;
        return step;
    }

    /**
     * 使用中攻击的连段: 窗口内接着上一下, 否则从第一下开始, 并记下来. 两端各算各的, 只影响播放哪个动作和用哪一招的数值,
     * 以服务端为准, 不纠正客户端
     * @param length 招式序列长度
     * @param window 连段窗口, 见 {@link ActionInputs#comboWindow}
     */
    public int nextUsingStep(int length, int now, int window) {
        usingStep = now <= usingExpire ? (usingStep + 1) % length : 0;
        usingExpire = now + window;
        return usingStep;
    }

    /** 客户端: 按服务端的纠正改写连段状态 */
    public void sync(InputType input, int step, int expire) {
        record(input, step, expire);
    }

    /** 连段窗口还剩多少 tick */
    public int comboRemaining(int now) {
        return Math.max(0, comboExpire - now);
    }

    private int nextStep(InputType input, int length, int now, int tolerance) {
        return input == lastInput && now <= comboExpire + tolerance ? (lastStep + 1) % length : 0;
    }

    private void record(InputType input, int step, int expire) {
        lastInput = input;
        lastStep = step;
        comboExpire = expire;
    }
}
