package net.qiuyu.tinkersmastermind.combat.hook;

import net.minecraft.world.entity.player.Player;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.Collection;

/**
 * 蓄力钩子: 玩家用有蓄力攻击的匠魂武器长按左键或右键 (见 {@link net.qiuyu.tinkersmastermind.combat.ChargeAttackModule}), 只在服务端调用.
 * 蓄力时长从按下算起, 以服务端计时为准. 工具损坏时不调用.
 * <ul>
 *   <li>{@link #onChargeStart}: 开始蓄力 (长按左键: 按下攻击键时).</li>
 *   <li>{@link #onChargeTick}: 蓄力中每 tick 一次.</li>
 *   <li>{@link #onChargeRelease}: 松开. 在松开那一下的攻击之前调用, 那一下攻击会照常触发匠魂的近战钩子
 *       ({@code MELEE_DAMAGE} / {@code MELEE_HIT}); 蓄力值对应的伤害倍率由本模组乘上, 不需要另外处理.</li>
 *   <li>{@link #onChargeCancel}: 没有松开就结束了: 打开界面、换了武器、开始使用物品、条件不满足、超过最长时间、
 *       要求蓄满却没蓄满、下线等.</li>
 * </ul>
 * 每次蓄力以 release 或 cancel 之一结束, 不会两个都调用. 方法都有空的默认实现, 只覆盖需要的.
 */
public interface ChargeModifierHook {
    /** 开始蓄力 */
    default void onChargeStart(IToolStackView tool, ModifierEntry modifier, Player player) {}

    /**
     * 蓄力中, 每 tick 一次
     * @param chargeTicks 已经蓄力多少 tick, 从 1 开始
     */
    default void onChargeTick(IToolStackView tool, ModifierEntry modifier, Player player, int chargeTicks) {}

    /** 松开, 在松开那一下的攻击之前调用 */
    default void onChargeRelease(IToolStackView tool, ModifierEntry modifier, Player player, ChargeContext context) {}

    /**
     * 蓄力被取消
     * @param chargeTicks 取消前蓄力了多少 tick
     */
    default void onChargeCancel(IToolStackView tool, ModifierEntry modifier, Player player, int chargeTicks) {}

    /** 同一个词条有多个模块实现本钩子时依次调用 */
    record AllMerger(Collection<ChargeModifierHook> modules) implements ChargeModifierHook {
        @Override
        public void onChargeStart(IToolStackView tool, ModifierEntry modifier, Player player) {
            for (ChargeModifierHook module : modules) {
                module.onChargeStart(tool, modifier, player);
            }
        }

        @Override
        public void onChargeTick(IToolStackView tool, ModifierEntry modifier, Player player, int chargeTicks) {
            for (ChargeModifierHook module : modules) {
                module.onChargeTick(tool, modifier, player, chargeTicks);
            }
        }

        @Override
        public void onChargeRelease(IToolStackView tool, ModifierEntry modifier, Player player, ChargeContext context) {
            for (ChargeModifierHook module : modules) {
                module.onChargeRelease(tool, modifier, player, context);
            }
        }

        @Override
        public void onChargeCancel(IToolStackView tool, ModifierEntry modifier, Player player, int chargeTicks) {
            for (ChargeModifierHook module : modules) {
                module.onChargeCancel(tool, modifier, player, chargeTicks);
            }
        }
    }
}
