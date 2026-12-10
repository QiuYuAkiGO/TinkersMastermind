package net.qiuyu.tinkersmastermind.combat.hook;

import net.minecraft.resources.ResourceLocation;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.module.ModuleHook;

/** 本模组新增的匠魂词条钩子, 用匠魂公开的注册方法注册, 不改匠魂本身 */
public final class TMMHooks {
    /** 出招, 见 {@link SwingModifierHook} */
    public static final ModuleHook<SwingModifierHook> SWING = ModifierHooks.register(
        new ResourceLocation(TinkersMastermind.MOD_ID, "swing"), SwingModifierHook.class, SwingModifierHook.AllMerger::new,
        (tool, modifier, player, context) -> {});

    /** 出招前选招 (连段分支), 见 {@link MoveSelectModifierHook} */
    public static final ModuleHook<MoveSelectModifierHook> MOVE_SELECT = ModifierHooks.register(
        new ResourceLocation(TinkersMastermind.MOD_ID, "move_select"), MoveSelectModifierHook.class, MoveSelectModifierHook.FirstMerger::new,
        (tool, modifier, player, context) -> null);

    /** 长按左键蓄力, 见 {@link ChargeModifierHook} */
    public static final ModuleHook<ChargeModifierHook> CHARGE = ModifierHooks.register(
        new ResourceLocation(TinkersMastermind.MOD_ID, "charge"), ChargeModifierHook.class, ChargeModifierHook.AllMerger::new,
        new ChargeModifierHook() {});

    /** 查找工具上的蓄力攻击配置, 见 {@link ChargeAttackHook} */
    public static final ModuleHook<ChargeAttackHook> CHARGE_ATTACK = ModifierHooks.register(
        new ResourceLocation(TinkersMastermind.MOD_ID, "charge_attack"), ChargeAttackHook.class, ChargeAttackHook.FirstMerger::new,
        (tool, modifier, input) -> null);

    /** 使用物品 (举盾) 期间的左键, 见 {@link UsingAttackModifierHook} */
    public static final ModuleHook<UsingAttackModifierHook> USING_ATTACK = ModifierHooks.register(
        new ResourceLocation(TinkersMastermind.MOD_ID, "using_attack"), UsingAttackModifierHook.class, UsingAttackModifierHook.AllMerger::new,
        (tool, modifier, player, context) -> {});

    /** 查找工具上的后撤步配置, 见 {@link BackstepHook} */
    public static final ModuleHook<BackstepHook> BACKSTEP = ModifierHooks.register(
        new ResourceLocation(TinkersMastermind.MOD_ID, "backstep"), BackstepHook.class, BackstepHook.FirstMerger::new,
        (tool, modifier, input) -> null);

    /** 查找发起使用的词条上的架势, 见 {@link StanceHook} */
    public static final ModuleHook<StanceHook> STANCE = ModifierHooks.register(
        new ResourceLocation(TinkersMastermind.MOD_ID, "stance"), StanceHook.class, StanceHook.FirstMerger::new,
        (tool, modifier) -> null);

    /** 查找工具上的储气配置, 见 {@link QiEnergyHook} */
    public static final ModuleHook<QiEnergyHook> QI_ENERGY = ModifierHooks.register(
        new ResourceLocation(TinkersMastermind.MOD_ID, "qi_energy"), QiEnergyHook.class, QiEnergyHook.FirstMerger::new,
        (tool, modifier) -> null);

    private TMMHooks() {}

    /** 模组构造时调用, 确保钩子在词条加载之前注册 */
    public static void init() {}
}
