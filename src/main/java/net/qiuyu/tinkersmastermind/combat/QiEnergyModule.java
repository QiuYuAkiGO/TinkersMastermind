package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.hook.QiEnergyHook;
import net.qiuyu.tinkersmastermind.combat.hook.TMMHooks;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 储气, 词条模块 {@code tinkersmastermind:qi_energy}: 武器打中敌人时攒气 (存在这把武器上), 蓄力攻击配了 {@code qi_cost} 的要攒够才能出手,
 * 出手时扣掉 (见 {@link ChargeAttackModule#qiCost()}). 气格显示在物品栏里耐久条下面 (客户端的 QiBarDecorator), 按住 Shift 看属性时也有一行.
 * <ul>
 *   <li>普通攻击打中 (原版 / 匠魂的近战攻击, 包括连招、跳劈; 横扫等匠魂的额外攻击不算, 一下打中几个也只算一次): 攒 {@code melee_gain} 格</li>
 *   <li>蓄力攻击松开打中 (例如居合, 范围打中几个都只算一次; 先冲刺再打的在打中时算): 攒 {@code charge_gain} 格</li>
 *   <li>剑气打中不攒</li>
 * </ul>
 * 只算真的造成了伤害的 (被盾全挡下不算). 最多攒 {@code capacity} 格, 加上工具易变数据里的 {@code tinkersmastermind:qi_capacity}
 * (以后的强化词条可以用匠魂的 {@code tconstruct:volatile_int} 模块加, 不用改代码).
 * <pre>{@code
 * {
 *   "type": "tinkersmastermind:qi_energy",
 *   "capacity": 3,        // 可选, 最多攒几格, 默认 3
 *   "melee_gain": 1,      // 可选, 普通攻击打中攒几格, 默认 1
 *   "charge_gain": 2      // 可选, 蓄力攻击打中攒几格, 默认 2
 * }
 * }</pre>
 * 气存在工具的持久数据 ({@code tinkersmastermind:qi}) 里, 跟着物品走, 由服务端改, 随物品同步到客户端 (匠魂不会因此播放换手动作).
 */
public record QiEnergyModule(int capacity, int meleeGain, int chargeGain)
    implements ModifierModule, QiEnergyHook, MeleeHitModifierHook, TooltipModifierHook {

    /** 持久数据: 现在攒了几格 */
    public static final ResourceLocation QI = new ResourceLocation(TinkersMastermind.MOD_ID, "qi");
    /** 易变数据: 强化加的上限 */
    public static final ResourceLocation CAPACITY_BONUS = new ResourceLocation(TinkersMastermind.MOD_ID, "qi_capacity");

    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<QiEnergyModule>defaultHooks(
        TMMHooks.QI_ENERGY, ModifierHooks.MELEE_HIT, ModifierHooks.TOOLTIP);
    public static final RecordLoadable<QiEnergyModule> LOADER = RecordLoadable.create(
        IntLoadable.FROM_ONE.defaultField("capacity", 3, QiEnergyModule::capacity),
        IntLoadable.FROM_ZERO.defaultField("melee_gain", 1, QiEnergyModule::meleeGain),
        IntLoadable.FROM_ZERO.defaultField("charge_gain", 2, QiEnergyModule::chargeGain),
        QiEnergyModule::new);

    @Override
    public RecordLoadable<QiEnergyModule> getLoader() {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks() {
        return DEFAULT_HOOKS;
    }

    @Nullable
    @Override
    public QiEnergyModule getQiEnergy(IToolStackView tool, ModifierEntry modifier) {
        return this;
    }

    /* 攒气 */

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        if (damageDealt <= 0 || !(context.getAttacker() instanceof ServerPlayer player)) {
            return;
        }
        ActionState state = ActionState.get(player);
        if (state != null && state.qiStrike) {
            return;
        }
        if (state != null && state.chargeStrike) {
            // 蓄力攻击松开的那一下: 打中几个 (包括匠魂的横扫) 都只攒一次
            if (!state.chargeQiGained) {
                state.chargeQiGained = true;
                add(tool, chargeGain);
            }
            return;
        }
        // 横扫等额外攻击不算, 一下普通攻击只攒一次
        if (!context.isExtraAttack()) {
            add(tool, meleeGain);
        }
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey,
                           TooltipFlag tooltipFlag) {
        if (find(tool) == this) {
            tooltip.add(Component.translatable("tooltip.tinkersmastermind.qi", get(tool), capacity(tool)).withStyle(ChatFormatting.AQUA));
        }
    }

    /* 读写, 两端都能用 (改只在服务端改) */

    /** 工具上的储气 (按词条顺序第一个), 没有时为 null */
    @Nullable
    public static QiEnergyModule find(IToolStackView tool) {
        for (ModifierEntry entry : tool.getModifierList()) {
            QiEnergyModule module = entry.getHook(TMMHooks.QI_ENERGY).getQiEnergy(tool, entry);
            if (module != null) {
                return module;
            }
        }
        return null;
    }

    /** 最多攒几格: 储气模块的 capacity 加上强化加的, 没有储气时为 0 */
    public static int capacity(IToolStackView tool) {
        QiEnergyModule module = find(tool);
        return module == null ? 0 : Math.max(0, module.capacity + tool.getVolatileData().getInt(CAPACITY_BONUS));
    }

    /** 现在攒了几格 (不超过上限) */
    public static int get(IToolStackView tool) {
        return Math.max(0, Math.min(capacity(tool), tool.getPersistentData().getInt(QI)));
    }

    /** 物品上现在攒了几格; 不是匠魂工具时为 0 */
    public static int get(ItemStack stack) {
        return stack.is(TinkerTags.Items.MODIFIABLE) ? get(ToolStack.from(stack)) : 0;
    }

    /** 攒 amount 格, 到上限为止 */
    public static void add(IToolStackView tool, int amount) {
        int capacity = capacity(tool);
        if (amount > 0 && capacity > 0) {
            int qi = get(tool);
            if (qi < capacity) {
                tool.getPersistentData().putInt(QI, Math.min(capacity, qi + amount));
            }
        }
    }

    /** 扣掉 amount 格; 不够时不扣, 返回 false */
    public static boolean consume(ItemStack stack, int amount) {
        if (amount <= 0) {
            return true;
        }
        if (!stack.is(TinkerTags.Items.MODIFIABLE)) {
            return false;
        }
        ToolStack tool = ToolStack.from(stack);
        int qi = get(tool);
        if (qi < amount) {
            return false;
        }
        tool.getPersistentData().putInt(QI, qi - amount);
        return true;
    }
}
