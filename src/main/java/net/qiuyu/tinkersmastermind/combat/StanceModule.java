package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.qiuyu.tinkersmastermind.combat.hook.StanceHook;
import net.qiuyu.tinkersmastermind.combat.hook.TMMHooks;
import slimeknights.mantle.data.loadable.Loadables;
import slimeknights.mantle.data.loadable.primitive.BooleanLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 架势, 词条模块 {@code tinkersmastermind:stance}: 主手拿着武器按住右键摆出架势 (用匠魂的 "使用物品" 实现, 原版会自动减速,
 * 写了 keep_speed 时不减速), 松开右键结束.
 * 架势本身不做别的事, 给同一个词条里 {@code "input": "stance"} 的蓄力攻击 ({@link ChargeAttackModule}) 用: 架势中长按左键蓄力, 松开打出.
 * 对着方块的右键交互优先; 副手拿着盾时让给盾 (举盾); 副手拿着匠魂工具 (双持) 时右键留给匠魂的副手攻击, 要潜行右键才摆架势.
 * 按词条顺序, 排在前面的其他右键词条会先响应右键.
 * <pre>{@code
 * {
 *   "type": "tinkersmastermind:stance",
 *   "animation": "tinkersmastermind:sword_stance",  // 架势中循环播放的动作
 *   "keep_speed": true                               // 可选, 架势中 (含架势中的蓄力) 不减速, 默认 false (和举盾一样减速)
 * }
 * }</pre>
 */
public record StanceModule(ResourceLocation animation, boolean keepSpeed) implements ModifierModule, GeneralInteractionModifierHook, StanceHook {
    /** 使用物品的时长, 足够长, 实际由松开右键结束 */
    public static final int USE_DURATION = 72000;

    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<StanceModule>defaultHooks(ModifierHooks.GENERAL_INTERACT, TMMHooks.STANCE);
    public static final RecordLoadable<StanceModule> LOADER = RecordLoadable.create(
        Loadables.RESOURCE_LOCATION.requiredField("animation", StanceModule::animation),
        BooleanLoadable.INSTANCE.defaultField("keep_speed", false, StanceModule::keepSpeed),
        StanceModule::new);

    @Override
    public RecordLoadable<StanceModule> getLoader() {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks() {
        return DEFAULT_HOOKS;
    }

    @Override
    public StanceModule getStance(IToolStackView tool, ModifierEntry modifier) {
        return this;
    }

    /** 实体正在摆的架势 (正在用匠魂工具, 发起这次使用的词条有架势), 否则为 null. 两端都能用 */
    @Nullable
    public static StanceModule findUsing(LivingEntity entity) {
        if (!entity.isUsingItem()) {
            return null;
        }
        ItemStack stack = entity.getUseItem();
        if (!stack.is(TinkerTags.Items.MODIFIABLE)) {
            return null;
        }
        ToolStack tool = ToolStack.from(stack);
        ModifierEntry active = GeneralInteractionModifierHook.getActiveModifier(tool);
        return active == ModifierEntry.EMPTY ? null : active.getHook(TMMHooks.STANCE).getStance(tool, active);
    }

    /** 实体是否正在摆架势 */
    public static boolean isInStance(LivingEntity entity) {
        return findUsing(entity) != null;
    }

    /* 按住右键 */

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source) {
        if (source != InteractionSource.RIGHT_CLICK || hand != InteractionHand.MAIN_HAND || tool.isBroken()) {
            return InteractionResult.PASS;
        }
        ItemStack offhand = player.getOffhandItem();
        // 持盾时右键举盾; 双持时右键是匠魂的副手攻击, 潜行右键才摆架势
        if (ActionInputs.isShield(offhand) || (offhand.is(TinkerTags.Items.MODIFIABLE) && !player.isShiftKeyDown())) {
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
}
