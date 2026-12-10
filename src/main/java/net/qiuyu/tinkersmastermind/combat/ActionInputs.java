package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ToolActions;
import net.qiuyu.tinkersmastermind.combat.hook.MoveSelectContext;
import net.qiuyu.tinkersmastermind.combat.hook.TMMHooks;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;

/**
 * 攻击输入的判定, 两端共用: 客户端按下攻击键时判定并立即播放, 服务端收到后用自己的玩家状态复核.
 * 判定只看攻击者发起攻击时的状态, 和被攻击的实体无关, 挥空也算. 必须在攻击冷却重置之前调用.
 */
public final class ActionInputs {
    /** 满蓄力的门槛, 和原版 / 匠魂疾跑击退、暴击的条件相同 */
    public static final float FULL_CHARGE = 0.9f;
    /** 服务端复核满蓄力时的容差: 两端的攻击冷却可能差一两 tick */
    public static final float CHARGE_TOLERANCE = 0.15f;
    /** 判定优先级, 都不满足时为左键 */
    private static final InputType[] PRIORITY = {InputType.JUMP, InputType.SPRINT, InputType.OFFHAND};

    private ActionInputs() {}

    /**
     * 判定这次攻击的输入: 按优先级取第一个满足条件、武器也配了招式的输入, 都不满足时为左键
     * @param charge 攻击冷却进度 ({@link Player#getAttackStrengthScale}), 冷却重置前取
     */
    public static InputType classify(Player player, WeaponMoveSet moves, float charge) {
        for (InputType input : PRIORITY) {
            if (isAvailable(player, moves, input, charge, 0)) {
                return input;
            }
        }
        return InputType.LIGHT;
    }

    /** 这次攻击能否算作这种输入; tolerance 为满蓄力门槛的容差 */
    public static boolean isAvailable(Player player, WeaponMoveSet moves, InputType input, float charge, float tolerance) {
        if (input == InputType.LIGHT) {
            return true;
        }
        return moves.has(input) && meetsCondition(player, moves, input) && (!moves.requiresFullCharge(input) || charge > FULL_CHARGE - tolerance);
    }

    /** 输入本身的条件 (不含蓄力) */
    public static boolean meetsCondition(Player player, WeaponMoveSet moves, InputType input) {
        return switch (input) {
            case LIGHT -> true;
            // 暴击的条件 (匠魂 ToolAttackUtil.getCriticalModifier, 去掉"目标是生物"和满蓄力, 满蓄力由招式的 full_charge 决定):
            // 正在下落, 不在地面、攀爬、水中, 没有失明, 不骑乘. 跳起上升时不算, 这时攻击不会暴击.
            // 原版和匠魂还要求不疾跑; 这里只有招式文件写了 sprint_in_air 的武器才要求, 其他武器疾跑跳起下落时也先出跳劈, 由服务端补上暴击
            // (见 ActionDispatcher.onCriticalHit)
            case JUMP -> player.fallDistance > 0 && !player.onGround() && !player.onClimbable() && !player.isInWater()
                && !player.hasEffect(MobEffects.BLINDNESS) && !player.isPassenger() && !(moves.sprintInAir() && player.isSprinting());
            case SPRINT -> player.isSprinting();
            // 主手拿着双手武器时副手不能用
            case OFFHAND -> !player.getOffhandItem().isEmpty() && !TwoHanded.blocksOffhand(player)
                && (!moves.offhandDualWield() || DualWield.canStrike(player.getOffhandItem()));
        };
    }

    /** 是不是盾: 能格挡的物品 (原版盾、匠魂的盾等), 不看是否正在举起 */
    public static boolean isShield(ItemStack stack) {
        return !stack.isEmpty() && stack.canPerformAction(ToolActions.SHIELD_BLOCK);
    }

    /** 连段窗口 (tick): 一次攻击冷却加上宽限, 窗口内再用同一种输入攻击就接下一招 */
    public static int comboWindow(Player player, WeaponMoveSet moves) {
        return Mth.ceil(player.getCurrentItemAttackStrengthDelay() * (1 + moves.comboGrace()));
    }

    /**
     * 这一下实际出的招: 招式文件给的招式, 武器上的词条可以按上一招换掉 (选招钩子, 按词条顺序第一个换的生效). 两端共用
     * @param move     招式文件给的招式
     * @param previous 上一招, 见 {@link ActionState#previous}
     */
    public static WeaponMove selectMove(Player player, ItemStack stack, InputType input, int step, WeaponMove move, @Nullable ActionState.PreviousSwing previous) {
        // 踉跄时不能用特殊技, 连段分支不换招
        if (!stack.is(TinkerTags.Items.MODIFIABLE) || Stagger.isStaggered(player)) {
            return move;
        }
        ToolStack tool = ToolStack.from(stack);
        if (tool.isBroken()) {
            return move;
        }
        MoveSelectContext context = new MoveSelectContext(input, step, move, previous);
        for (ModifierEntry entry : tool.getModifierList()) {
            WeaponMove replaced = entry.getHook(TMMHooks.MOVE_SELECT).selectMove(tool, entry, player, context);
            if (replaced != null) {
                return replaced;
            }
        }
        return move;
    }
}
