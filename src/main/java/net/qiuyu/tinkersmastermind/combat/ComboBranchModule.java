package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.qiuyu.tinkersmastermind.combat.hook.MoveSelectContext;
import net.qiuyu.tinkersmastermind.combat.hook.MoveSelectModifierHook;
import net.qiuyu.tinkersmastermind.combat.hook.SwingContext;
import net.qiuyu.tinkersmastermind.combat.hook.SwingModifierHook;
import net.qiuyu.tinkersmastermind.combat.hook.TMMHooks;
import slimeknights.mantle.data.loadable.primitive.BooleanLoadable;
import slimeknights.mantle.data.loadable.primitive.EnumLoadable;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 连段分支, 词条模块 {@code tinkersmastermind:combo_branch}: 上一招是 after 这种输入 (还在它的连段窗口内), 这一下又用 input 攻击时,
 * 换成 move 这一招. 副手拿着东西时左键算 offhand 输入 (武器的招式文件配了副手招时), 写了 offhand_as_light 时 after、input 里的
 * light 也认 offhand, 持盾等时也能接这个分支. 写在武器自带的词条里, 移除词条就没有这个分支. 上一招记在玩家的动作状态里 ({@link ActionState}), 不存进工具.
 * <p>
 * 可以另外打一次范围伤害 (例如剑花): 出招后过 area_delay tick, 打 area 范围内的其他敌人 (这一招本身打中的目标不再打), 伤害倍率
 * area_damage, 攻击冷却用出招前的. 到时武器不在手上了就不打.
 * <p>
 * 也可以对这一招打中的目标追加一击 (例如矿脉锤敲头后的大力下劈): 出招后过 follow_up.delay tick 再打一下, 伤害倍率 follow_up.damage,
 * 打之前清掉目标的无敌时间. 到时武器不在手上、目标不在攻击距离内就不打; 这一招挥空时没有追加.
 * <pre>{@code
 * {
 *   "type": "tinkersmastermind:combo_branch",
 *   "after": "jump",                                   // 上一招的输入: light / sprint / jump / offhand
 *   "input": "light",                                  // 可选, 这一下的输入, 默认 light
 *   "offhand_as_light": true,                          // 可选, after、input 写的 light 也认 offhand (副手拿着东西时的左键), 默认 false
 *   "move": {"animation": "tinkersmastermind:chop_quick_strike_flourish", "damage": 1.0},  // 换成的招式, 格式同招式文件
 *   "area": {"reach": 2.5, "around": true},            // 可选, 范围伤害, 格式见 ChargeArea
 *   "area_damage": 0.5,                                // 可选, 范围伤害的倍率, 默认 1
 *   "area_delay": 9,                                   // 可选, 出招后几 tick 打范围伤害 (对上动作), 默认 0
 *   "follow_up": {"damage": 1.5, "delay": 13}          // 可选, 对打中的目标追加一击: 伤害倍率 (默认 1), 出招后几 tick (对上动作)
 * }
 * }</pre>
 * 窗口和连段一样是一次攻击冷却加宽限 (招式文件的 combo_grace). 换成的这一下仍按 input 记连段, 再按 input 就接这种输入的下一招.
 */
public record ComboBranchModule(InputType after, InputType input, boolean offhandAsLight, WeaponMove move, @Nullable ChargeArea area, float areaDamage, int areaDelay,
                                @Nullable FollowUp followUp)
    implements ModifierModule, MoveSelectModifierHook, SwingModifierHook {

    /** 对打中的目标追加一击 */
    public record FollowUp(float damage, int delay) {
        public static final RecordLoadable<FollowUp> LOADER = RecordLoadable.create(
            FloatLoadable.FROM_ZERO.defaultField("damage", 1f, FollowUp::damage),
            IntLoadable.range(0, 100).requiredField("delay", FollowUp::delay),
            FollowUp::new);
    }

    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<ComboBranchModule>defaultHooks(TMMHooks.MOVE_SELECT, TMMHooks.SWING);
    public static final RecordLoadable<ComboBranchModule> LOADER = RecordLoadable.create(
        new EnumLoadable<>(InputType.class).requiredField("after", ComboBranchModule::after),
        new EnumLoadable<>(InputType.class).defaultField("input", InputType.LIGHT, ComboBranchModule::input),
        BooleanLoadable.INSTANCE.defaultField("offhand_as_light", false, ComboBranchModule::offhandAsLight),
        WeaponMove.LOADER.requiredField("move", ComboBranchModule::move),
        ChargeArea.LOADER.nullableField("area", ComboBranchModule::area),
        FloatLoadable.FROM_ZERO.defaultField("area_damage", 1f, ComboBranchModule::areaDamage),
        IntLoadable.range(0, 100).defaultField("area_delay", 0, ComboBranchModule::areaDelay),
        FollowUp.LOADER.nullableField("follow_up", ComboBranchModule::followUp),
        ComboBranchModule::new);

    @Override
    public RecordLoadable<ComboBranchModule> getLoader() {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks() {
        return DEFAULT_HOOKS;
    }

    @Nullable
    @Override
    public WeaponMove selectMove(IToolStackView tool, ModifierEntry modifier, Player player, MoveSelectContext context) {
        ActionState.PreviousSwing previous = context.previous();
        return matches(input, context.input()) && previous != null && matches(after, previous.input()) ? move : null;
    }

    /** 实际的输入是否算作写的输入: 写了 offhand_as_light 时 light 也认 offhand */
    private boolean matches(InputType wanted, InputType actual) {
        return actual == wanted || offhandAsLight && wanted == InputType.LIGHT && actual == InputType.OFFHAND;
    }

    /** 服务端: 出的是这个分支的招式时, 安排范围伤害和追加一击 */
    @Override
    public void onSwing(IToolStackView tool, ModifierEntry modifier, Player player, SwingContext context) {
        if (!(player instanceof ServerPlayer serverPlayer) || !context.move().equals(move)) {
            return;
        }
        if (area != null) {
            ActionDispatcher.scheduleArea(serverPlayer, area, areaDamage, context.cooldown(), context.target(), areaDelay);
        }
        if (followUp != null && context.target() != null) {
            ActionDispatcher.scheduleHit(serverPlayer, context.target(), followUp.damage(), context.cooldown(), followUp.delay());
        }
    }
}
