package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;
import slimeknights.mantle.data.loadable.primitive.BooleanLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.behavior.ToolActionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.List;

/**
 * 武器格挡, 词条模块 {@code tinkersmastermind:guard}: 主手拿着武器按住右键, 拿武器本身当盾挡 (和举盾一样: 正面的攻击挡下, 移动变慢).
 * <ul>
 *   <li>挡多少、挡多大角度按匠魂的工具属性 (格挡量 {@code block_amount}、格挡角度 {@code block_angle}), 由匠魂自己结算, 也由匠魂扣耐久.</li>
 *   <li>挡下的伤害扣盾值, 盾值上限和恢复速度按物品配 ({@code shield_values}, 见 {@link ShieldGuard}); 盾值扣光破防, 武器进入物品冷却.</li>
 *   <li>{@code sneaking} 为 true 时要潜行才能举起; 只在举起时要求, 举起来后松开潜行也继续格挡. 松开右键结束.</li>
 *   <li>对着方块的右键交互优先; 副手拿着盾时让给盾 (举盾). 匠魂按词条优先级 (同优先级时玩家自己加的在前) 依次问右键,
 *       所以挂这个模块的词条要调高优先级 (劈刀的 {@code cleaver_guard} 是 150), 才能排在玩家自己加的右键词条 (例如跳斩) 前面;
 *       不满足条件 (没潜行) 时不响应, 那些词条照常.</li>
 *   <li>只在格挡中 (这个词条发起的使用) 才算盾 ({@link ToolActions#SHIELD_BLOCK}), 平时拿在手上不算, 武器的其他使用 (别的右键词条) 也不算.</li>
 * </ul>
 * <pre>{@code
 * {
 *   "type": "tinkersmastermind:guard",
 *   "sneaking": true   // 要潜行才能举起, 默认 false
 * }
 * }</pre>
 */
public record GuardModule(boolean sneaking) implements ModifierModule, GeneralInteractionModifierHook, ToolActionModifierHook {
    /** 使用物品的时长, 足够长, 实际由松开右键结束 */
    public static final int USE_DURATION = 72000;

    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<GuardModule>defaultHooks(ModifierHooks.GENERAL_INTERACT, ModifierHooks.TOOL_ACTION);
    public static final RecordLoadable<GuardModule> LOADER = RecordLoadable.create(
        BooleanLoadable.INSTANCE.defaultField("sneaking", false, GuardModule::sneaking),
        GuardModule::new);

    @Override
    public RecordLoadable<GuardModule> getLoader() {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks() {
        return DEFAULT_HOOKS;
    }

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source) {
        if (source != InteractionSource.RIGHT_CLICK || hand != InteractionHand.MAIN_HAND || tool.isBroken()
            || (sneaking && !player.isShiftKeyDown()) || ActionInputs.isShield(player.getOffhandItem())) {
            return InteractionResult.PASS;
        }
        GeneralInteractionModifierHook.startUsing(tool, modifier.getId(), player, hand);
        // CONSUME 不挥手
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(IToolStackView tool, ModifierEntry modifier) {
        return USE_DURATION;
    }

    @Override
    public UseAnim getUseAction(IToolStackView tool, ModifierEntry modifier) {
        return UseAnim.BLOCK;
    }

    /** 只在这个词条发起的使用中算盾: 原版据此判断格挡, 匠魂据此按工具的格挡量结算 */
    @Override
    public boolean canPerformAction(IToolStackView tool, ModifierEntry modifier, ToolAction toolAction) {
        return toolAction == ToolActions.SHIELD_BLOCK && GeneralInteractionModifierHook.getActiveModifier(tool).getId().equals(modifier.getId());
    }
}
