package net.qiuyu.tinkersmastermind.tinkering.modifier;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.WeaponMove;
import net.qiuyu.tinkersmastermind.combat.hook.ChargeContext;
import net.qiuyu.tinkersmastermind.combat.hook.ChargeModifierHook;
import net.qiuyu.tinkersmastermind.combat.hook.SwingContext;
import net.qiuyu.tinkersmastermind.combat.hook.SwingModifierHook;
import net.qiuyu.tinkersmastermind.combat.hook.TMMHooks;
import net.qiuyu.tinkersmastermind.combat.hook.UsingAttackContext;
import net.qiuyu.tinkersmastermind.combat.hook.UsingAttackModifierHook;
import org.slf4j.Logger;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * 出招调试: 每次触发出招、蓄力 (开始、松开、取消)、使用中攻击钩子时, 在聊天栏告诉玩家这一下的输入、第几下、动作、
 * 伤害倍率、蓄力时长和目标, 同时写进日志 (前缀 [swing debug]). 蓄力中每 tick 的钩子不显示, 免得刷屏.
 * 没有配方, 只能用命令加到配了招式的武器上: {@code /tconstruct modifiers @s add tinkersmastermind:swing_debug}
 */
public class SwingDebugModifier extends Modifier implements SwingModifierHook, ChargeModifierHook, UsingAttackModifierHook {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PREFIX = TinkersMastermind.MOD_ID + ".swing_debug.";

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        hookBuilder.addHook(this, TMMHooks.SWING);
        hookBuilder.addHook(this, TMMHooks.CHARGE);
        hookBuilder.addHook(this, TMMHooks.USING_ATTACK);
    }

    @Override
    public void onSwing(IToolStackView tool, ModifierEntry modifier, Player player, SwingContext context) {
        WeaponMove move = context.move();
        Component input = Component.translatable(TinkersMastermind.MOD_ID + ".input." + context.input().key());
        // 显示从 1 开始, 和设计表的"第几下"一致
        int step = context.step() + 1;
        Component message = context.target() != null
            ? Component.translatable(PREFIX + "hit", input, step, animation(move), damage(move), context.target().getDisplayName())
            : Component.translatable(PREFIX + "miss", input, step, animation(move), damage(move));
        player.displayClientMessage(message, false);
        log(tool, player, "swing input=" + context.input().key() + " step=" + step + " animation=" + animation(move)
            + " damage=" + damage(move) + " target=" + target(context.target()));
    }

    @Override
    public void onChargeStart(IToolStackView tool, ModifierEntry modifier, Player player) {
        player.displayClientMessage(Component.translatable(PREFIX + "charge_start"), false);
        log(tool, player, "charge start");
    }

    @Override
    public void onChargeRelease(IToolStackView tool, ModifierEntry modifier, Player player, ChargeContext context) {
        WeaponMove move = context.release();
        int ticks = context.chargeTicks();
        String seconds = String.format(Locale.ROOT, "%.2f", ticks / 20f);
        Component message = context.target() != null
            ? Component.translatable(PREFIX + "charge_release_hit", ticks, seconds, animation(move), damage(move), context.target().getDisplayName())
            : Component.translatable(PREFIX + "charge_release_miss", ticks, seconds, animation(move), damage(move));
        player.displayClientMessage(message, false);
        log(tool, player, "charge release ticks=" + ticks + " charge=" + String.format(Locale.ROOT, "%.2f", context.charge())
            + " peak=" + context.peak() + " animation=" + animation(move) + " damage=" + damage(move)
            + " target=" + target(context.target()) + " targets=" + context.targets());
    }

    @Override
    public void onChargeCancel(IToolStackView tool, ModifierEntry modifier, Player player, int chargeTicks) {
        player.displayClientMessage(Component.translatable(PREFIX + "charge_cancel", chargeTicks), false);
        log(tool, player, "charge cancel ticks=" + chargeTicks);
    }

    @Override
    public void onUsingAttack(IToolStackView tool, ModifierEntry modifier, Player player, UsingAttackContext context) {
        WeaponMove move = context.move();
        int step = context.step() + 1;
        Component message = context.target() != null
            ? Component.translatable(PREFIX + "using_hit", step, animation(move), damage(move), context.target().getDisplayName())
            : Component.translatable(PREFIX + "using_miss", step, animation(move), damage(move));
        player.displayClientMessage(message, false);
        log(tool, player, "using attack step=" + step + " hand=" + context.usedHand() + " animation=" + animation(move)
            + " damage=" + damage(move) + " target=" + target(context.target()));
    }

    private static String animation(WeaponMove move) {
        return move.animation().getPath() + (move.raisedAnimation() != null ? " / " + move.raisedAnimation().getPath() : "");
    }

    private static String damage(WeaponMove move) {
        return String.format(Locale.ROOT, "%.2f", move.damage());
    }

    private static String target(@Nullable Entity target) {
        return target != null ? target.getName().getString() : "miss";
    }

    private static void log(IToolStackView tool, Player player, String details) {
        LOGGER.info("[swing debug] {} {} {}", player.getScoreboardName(), BuiltInRegistries.ITEM.getKey(tool.getItem()), details);
    }
}
