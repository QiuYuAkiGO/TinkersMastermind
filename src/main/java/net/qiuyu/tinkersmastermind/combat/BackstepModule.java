package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.qiuyu.tinkersmastermind.client.BackstepClient;
import net.qiuyu.tinkersmastermind.combat.hook.BackstepHook;
import net.qiuyu.tinkersmastermind.combat.hook.TMMHooks;
import slimeknights.mantle.data.loadable.primitive.EnumLoadable;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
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
 * 后撤步, 词条模块 {@code tinkersmastermind:backstep}: 按一下就朝身体朝向的反方向跳一小步, 只能在地上用.
 * 连续用 charges 次后要等 cooldown tick; 两次之间隔了 cooldown tick 以上就重新计数. 两次之间至少隔 interval tick.
 * <ul>
 *   <li>{@code use}: 主手拿着武器按右键. 副手拿着盾时不生效 (右键举盾); 副手拿着匠魂工具 (双持) 时右键留给匠魂的副手攻击,
 *       要潜行右键才后撤. 用完次数时右键照常 (双持时就是副手攻击).</li>
 *   <li>{@code sneak_jump}: 潜行时按跳跃. 原版的跳跃照常, 再加上往后的速度.</li>
 * </ul>
 * 位移由客户端自己做 (玩家的移动本来就由客户端决定, 服务端跟着同步位置), 次数和冷却也只在客户端记, 见 {@link BackstepClient}.
 * <pre>{@code
 * {
 *   "type": "tinkersmastermind:backstep",
 *   "input": "use",       // use: 右键; sneak_jump: 潜行时按跳跃
 *   "distance": 1.0,      // 可选, 落地时往后走出几格, 默认 1
 *   "lift": 0.2,          // 可选, 往上的初速度 (格 / tick), 只对 use 生效 (sneak_jump 用原版跳跃), 默认 0.2 (小跳一下)
 *   "charges": 5,         // 可选, 连续能用几次, 默认 1
 *   "cooldown": 60,       // 可选, 用完次数后等几 tick, 也是重新计数要隔的时间, 默认 60
 *   "interval": 4         // 可选, 两次之间至少隔几 tick, 默认 4
 * }
 * }</pre>
 */
public record BackstepModule(Input input, float distance, float lift, int charges, int cooldown, int interval)
    implements ModifierModule, GeneralInteractionModifierHook, BackstepHook {

    public enum Input { USE, SNEAK_JUMP }

    /** 原版跳跃的竖直初速度 (不算跳跃提升) */
    public static final double JUMP_SPEED = 0.42;

    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<BackstepModule>defaultHooks(ModifierHooks.GENERAL_INTERACT, TMMHooks.BACKSTEP);
    public static final RecordLoadable<BackstepModule> LOADER = RecordLoadable.create(
        new EnumLoadable<>(Input.class).requiredField("input", BackstepModule::input),
        FloatLoadable.range(0.25f, 10f).defaultField("distance", 1f, BackstepModule::distance),
        FloatLoadable.range(0f, 1f).defaultField("lift", 0.2f, BackstepModule::lift),
        IntLoadable.FROM_ONE.defaultField("charges", 1, BackstepModule::charges),
        IntLoadable.FROM_ZERO.defaultField("cooldown", 60, BackstepModule::cooldown),
        IntLoadable.FROM_ZERO.defaultField("interval", 4, BackstepModule::interval),
        BackstepModule::new);

    @Override
    public RecordLoadable<BackstepModule> getLoader() {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks() {
        return DEFAULT_HOOKS;
    }

    @Nullable
    @Override
    public BackstepModule getBackstep(IToolStackView tool, ModifierEntry modifier, Input input) {
        return this.input == input ? this : null;
    }

    /** 物品上这种输入的后撤步, 不是匠魂工具、坏了或没有时为 null */
    @Nullable
    public static BackstepModule find(ItemStack stack, Input input) {
        if (!stack.is(TinkerTags.Items.MODIFIABLE)) {
            return null;
        }
        ToolStack tool = ToolStack.from(stack);
        if (tool.isBroken()) {
            return null;
        }
        for (ModifierEntry entry : tool.getModifierList()) {
            BackstepModule module = entry.getHook(TMMHooks.BACKSTEP).getBackstep(tool, entry, input);
            if (module != null) {
                return module;
            }
        }
        return null;
    }

    /** 起跳时的水平速度: 一共 (连落地后滑的) 正好走出 distance 格, 不算玩家自己按的移动键 */
    public double horizontalSpeed(double verticalSpeed) {
        return distance / travelPerSpeed(verticalSpeed);
    }

    /**
     * 起跳时水平速度为 1 时一共走出几格, 照原版生物 / 玩家的移动算: 起跳那一 tick 还按地面摩擦 (0.6 × 0.91), 空中每 tick 乘 0.91,
     * 重力 0.08、竖直阻力 0.98, 落地后按地面摩擦滑到停下 (速度小于 0.003 时原版直接归零). 平地上用盔甲架实测相差不到 1%
     */
    static double travelPerSpeed(double verticalSpeed) {
        double x = 0;
        double y = 0;
        double vx = 1;
        double vy = verticalSpeed;
        boolean onGround = true;
        for (int tick = 0; tick < 80 && vx >= 0.003; tick++) {
            double friction = onGround ? 0.6 * 0.91 : 0.91;
            x += vx;
            y += vy;
            if (y <= 0) {
                y = 0;
                vy = 0;
                onGround = true;
            } else {
                onGround = false;
                vy = (vy - 0.08) * 0.98;
            }
            vx *= friction;
        }
        return x;
    }

    /* 右键 */

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source) {
        if (input != Input.USE || source != InteractionSource.RIGHT_CLICK || hand != InteractionHand.MAIN_HAND || tool.isBroken()) {
            return InteractionResult.PASS;
        }
        ItemStack offhand = player.getOffhandItem();
        // 持盾时右键举盾; 双持时右键是匠魂的副手攻击, 潜行右键才后撤
        if (ActionInputs.isShield(offhand) || (offhand.is(TinkerTags.Items.MODIFIABLE) && !player.isShiftKeyDown())) {
            return InteractionResult.PASS;
        }
        if (player.level().isClientSide && FMLEnvironment.dist == Dist.CLIENT && !BackstepClient.tryStep(player, this, false)) {
            // 次数用完或在空中: 右键照常往下走 (双持时轮到副手). 服务端照样收到主手的这一下, 返回 CONSUME, 没有别的作用
            return InteractionResult.PASS;
        }
        // CONSUME 不挥手; 服务端什么都不做 (位移、次数都在客户端)
        return InteractionResult.CONSUME;
    }
}
