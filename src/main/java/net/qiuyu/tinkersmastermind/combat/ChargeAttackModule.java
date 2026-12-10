package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.qiuyu.tinkersmastermind.client.ActionInputClient;
import net.qiuyu.tinkersmastermind.combat.hook.ChargeAttackHook;
import net.qiuyu.tinkersmastermind.combat.hook.TMMHooks;
import slimeknights.mantle.data.loadable.Loadables;
import slimeknights.mantle.data.loadable.primitive.BooleanLoadable;
import slimeknights.mantle.data.loadable.primitive.EnumLoadable;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.hook.interaction.UsingToolModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 蓄力攻击, 词条模块 {@code tinkersmastermind:charge_attack}. 写在词条里, 作为武器自带的词条 (特性) 时移除词条就关掉这个特殊技.
 * <ul>
 *   <li>长按左键 ({@code "input": "left"}): 满足条件 (潜行、副手盾) 时按下左键不出手, 直接开始蓄力, 松开打出;
 *       按下就松开蓄力为 0, 伤害倍率为 min_damage (一般是 1 倍, 和普通攻击一样). 蓄力中条件不满足就取消.
 *       客户端判定, 服务端复核, 见 {@link ActionDispatcher}.</li>
 *   <li>长按右键 ({@code "input": "right"}): 和弓一样用匠魂的"使用物品"实现, 原版会自动减速. 对着方块的右键交互 (去皮等)
 *       优先; 副手拿着盾时让给盾 (举盾). 写了 {@code offhand_sneak} 时, 副手拿着盾或匠魂武器 (双持) 时不潜行右键让给副手 (举盾、
 *       匠魂的副手攻击), 潜行右键才蓄力. 按词条顺序, 排在前面的其他右键词条会先响应右键.</li>
 *   <li>架势中长按左键 ({@code "input": "stance"}): 按住右键摆出架势 ({@link StanceModule}, 一般和蓄力攻击写在同一个词条里) 时,
 *       按下左键开始蓄力, 其余和长按左键一样. 蓄力中松开右键 (架势结束) 就取消; 打出后还按着右键就回到架势.</li>
 * </ul>
 * 蓄力值随时间变化: 线性涨到满, 保持 {@code peak_ticks}, 然后在 {@code decay_ticks} 内掉到 {@code decay_floor} 并停在那里
 * (像原版骑马跳跃, 要掐时机). 松开时伤害倍率 = min_damage 到 max_damage 之间按蓄力值插值.
 * 不回落的 ({@code decay_floor} 为 1, 默认) 蓄满以后一直算满值保持期间 (暴击、蓄力条变绿), {@code peak_ticks} 不起作用.
 * <p>
 * 蓄满的时间默认是固定的 {@code full_ticks}. 写了 {@code full_attacks} 时改为跟攻速挂钩: 蓄满要这么多个攻击间隔 (按手上武器现在的攻速,
 * 材料、强化、急迫都算); 而且松开时的攻击冷却按蓄力进度算, 蓄满一个攻击间隔才是满冷却, 蓄力前攻击冷却恢复了多少不算.
 * 这样蓄力攻击和普通攻击一样快, 早松开一样吃匠魂的冷却惩罚 (伤害乘 0.2 + 0.8 × 冷却²), 区别只在范围和更高的伤害上限.
 * 范围攻击和单体的都一样 (单体的松开前把玩家的攻击冷却设成蓄力进度, 见 ActionDispatcher#release).
 * <pre>{@code
 * {
 *   "type": "tinkersmastermind:charge_attack",
 *   "input": "left",                                    // left 长按左键, right 长按右键, stance 架势中长按左键
 *   "sneaking": true,                                   // 可选, 是否要求潜行 (整个蓄力过程), 默认 false
 *   "offhand_shield": false,                            // 可选, 是否要求副手拿着盾 (整个蓄力过程), 默认 false
 *   "offhand_sneak": false,                             // 可选, 只对长按右键: 副手拿着盾或匠魂武器时潜行右键也能蓄力, 默认 false (让给盾)
 *   "qi_cost": 0,                                       // 可选, 主手武器要攒够这么多格气才能开始蓄力, 打出时扣掉 (见 QiEnergyModule), 默认 0 不要气
 *   "full_ticks": 30,                                   // 可选, 蓄满要多少 tick, 从按下算起, 默认 20
 *   "full_attacks": 0,                                  // 可选, 大于 0 时蓄满要这么多个攻击间隔 (跟攻速挂钩, 取代 full_ticks), 见上
 *   "peak_ticks": 4,                                    // 可选, 蓄满后保持满值多少 tick, 默认 4
 *   "decay_ticks": 20,                                  // 可选, 之后用多少 tick 掉到 decay_floor, 默认 20
 *   "decay_floor": 0.7,                                 // 可选, 掉到多少为止 (0~1), 默认 1 即不掉
 *   "require_full": false,                              // 可选, 没蓄满松开时取消 (不出手), 默认 false
 *   "animation": "tinkersmastermind:smash_charge",      // 蓄力时循环播放的动作
 *   "release_animation": "tinkersmastermind:chop_strike", // 松开时的动作
 *   "min_damage": 1.0,                                  // 可选, 蓄力值为 0 时的伤害倍率, 默认 1
 *   "max_damage": 2.0,                                  // 蓄满时的伤害倍率
 *   "peak_crit": 1.0,                                   // 可选, 在满值保持期间 (不回落的: 蓄满以后) 松开算暴击, 值为暴击倍率, 1 为只算暴击不另加伤害; 默认 0 不暴击
 *   "area": {"reach": 4.0, "side": 2.0},                // 可选, 打范围内的所有敌人 (前方半个椭圆, 或者转一圈), 不写只打准星对着的目标; 见 ChargeArea
 *   "projectile": {"range": 16.0, "speed": 1.6},        // 可选, 不打准星对着的目标, 改为放出剑气往前飞, 碰到敌人才打; 见 ChargeProjectile. 不和 area 一起写;
 *                                                       // 写了 "require_full": true 时没蓄满松开不放剑气, 改为往前砍一下 (算普通攻击, 不扣气)
 *   "sneak_release": {                                  // 可选, 松开那一刻按着潜行时改用的另一种出手 (同一个蓄力, 蓄力条件照旧)
 *     "release_animation": "tinkersmastermind:iai_dash_slash", // 这种出手的动作
 *     "area": {"reach": 5.0, "side": 2.0, "angle": 240, "dash": 3.0} // 可选, 这种出手的范围, 不写用上面的 area
 *   },
 *   "shield_cooldown": 0,                               // 可选, 目标正在举盾时让盾冷却多少 tick (按蓄力值缩放), 默认 0
 *   "hit_effect": {"effect": "minecraft:slowness", "duration": 15, "level": 5}, // 可选, 打中时给目标的效果; 被盾挡下时只有让盾冷却了才给
 *   "recovery": 0,                                      // 可选, 打出后多少 tick 内不能再蓄力 (例如转圈的动作做完之前), 默认 0
 *   "two_handed": {                                     // 可选, 副手空着时改用的双手动作, 副手拿着东西 (盾等) 时仍用上面的单手动作
 *     "animation": "tinkersmastermind:cleaver_raise",
 *     "release_animation": "tinkersmastermind:cleaver_chop"
 *   }
 * }
 * }</pre>
 * 打出后的 {@code recovery} 用原版的物品冷却实现 (快捷栏上能看到, 同一种武器都算): 期间右键原版直接不响应, 左键蓄力不能开始.
 * 不造成伤害的 (min_damage 和 max_damage 都是 0, 例如只拉人) 打出时不重置攻击冷却, 拉过来可以马上打.
 * <p>
 * {@code two_handed} 只换动作 (另一只手也握到柄上), 不影响判定: 副手拿着盾也能蓄力, 只是用单手动作. 每次开始蓄力、松开时各看一次副手,
 * 其他玩家那边按他们自己看到的副手选, 不用另外同步.
 * <p>
 * {@code sneak_release} 在松开时看一次潜行 (两端各看各的, 客户端先报的蓄力时长和潜行状态按顺序到服务端, 结果一致), 周围玩家由服务端告诉他们用了哪种
 * ({@code ActionAnimPacket.Kind.CHARGE_RELEASE_SNEAK}). 配了冲刺的 ({@code "dash"}) 由客户端冲, 服务端等冲完再打, 见 ActionDispatcher.
 * <p>
 * {@code qi_cost} 在开始蓄力时看 (两端, 客户端看同步过来的物品), 松开时服务端再看一次, 不够就取消; 够的话松开时就扣掉 (先冲刺再打的也是),
 * 打没打中都扣. 剑气要求蓄满却没蓄满、改为往前砍一下的不扣. 气由储气模块攒 ({@link QiEnergyModule}, 一般和蓄力攻击写在同一个词条里).
 */
public record ChargeAttackModule(Input input, boolean sneaking, boolean offhandShield, boolean offhandSneak, int qiCost, int fullTicks, float fullAttacks, int peakTicks, int decayTicks,
                                 float decayFloor, boolean requireFull, ResourceLocation animation, ResourceLocation releaseAnimation,
                                 float minDamage, float maxDamage, float peakCrit, @Nullable ChargeArea area, @Nullable ChargeProjectile projectile,
                                 @Nullable SneakRelease sneakRelease, int shieldCooldown, @Nullable WeaponMove.MoveEffect hitEffect, int recovery,
                                 @Nullable TwoHanded twoHanded)
    implements ModifierModule, ChargeAttackHook, GeneralInteractionModifierHook, UsingToolModifierHook, MeleeHitModifierHook {

    /**
     * 蓄力的条件 (sneaking、offhand_shield、offhand_sneak、qi_cost). 同下面的 Decay, 只是为了凑进 16 个字段的限制, JSON 里写在同一层
     */
    private record Conditions(boolean sneaking, boolean offhandShield, boolean offhandSneak, int qiCost) {
        static final RecordLoadable<Conditions> LOADER = RecordLoadable.create(
            BooleanLoadable.INSTANCE.defaultField("sneaking", false, Conditions::sneaking),
            BooleanLoadable.INSTANCE.defaultField("offhand_shield", false, Conditions::offhandShield),
            BooleanLoadable.INSTANCE.defaultField("offhand_sneak", false, Conditions::offhandSneak),
            IntLoadable.FROM_ZERO.defaultField("qi_cost", 0, Conditions::qiCost),
            Conditions::new);
    }

    /**
     * 蓄满后的回落 (peak_ticks、decay_ticks、decay_floor). 只是为了凑进 Mantle 一次最多 16 个字段的限制, 在 JSON 里和其他字段写在同一层
     */
    private record Decay(int peakTicks, int decayTicks, float decayFloor) {
        static final RecordLoadable<Decay> LOADER = RecordLoadable.create(
            IntLoadable.FROM_ZERO.defaultField("peak_ticks", 4, Decay::peakTicks),
            IntLoadable.FROM_ONE.defaultField("decay_ticks", 20, Decay::decayTicks),
            FloatLoadable.PERCENT.defaultField("decay_floor", 1f, Decay::decayFloor),
            Decay::new);
    }

    /**
     * 打中的效果 (shield_cooldown、hit_effect). 同上, 只是为了凑进 16 个字段的限制, JSON 里写在同一层
     */
    private record OnHit(int shieldCooldown, @Nullable WeaponMove.MoveEffect hitEffect) {
        static final RecordLoadable<OnHit> LOADER = RecordLoadable.create(
            IntLoadable.FROM_ZERO.defaultField("shield_cooldown", 0, OnHit::shieldCooldown),
            WeaponMove.MoveEffect.LOADER.nullableField("hit_effect", OnHit::hitEffect),
            OnHit::new);
    }

    /**
     * 伤害倍率 (min_damage、max_damage、peak_crit). 同上, 只是为了凑进 16 个字段的限制, JSON 里写在同一层
     */
    private record Damage(float minDamage, float maxDamage, float peakCrit) {
        static final RecordLoadable<Damage> LOADER = RecordLoadable.create(
            FloatLoadable.FROM_ZERO.defaultField("min_damage", 1f, Damage::minDamage),
            FloatLoadable.FROM_ZERO.requiredField("max_damage", Damage::maxDamage),
            FloatLoadable.FROM_ZERO.defaultField("peak_crit", 0f, Damage::peakCrit),
            Damage::new);
    }

    /**
     * 松开那一刻按着潜行时改用的出手: 动作, 和范围 (不写时用蓄力攻击本身的 area)
     */
    public record SneakRelease(ResourceLocation releaseAnimation, @Nullable ChargeArea area) {
        public static final RecordLoadable<SneakRelease> LOADER = RecordLoadable.create(
            Loadables.RESOURCE_LOCATION.requiredField("release_animation", SneakRelease::releaseAnimation),
            ChargeArea.LOADER.nullableField("area", SneakRelease::area),
            SneakRelease::new);
    }

    /** 副手空着时改用的双手动作 (蓄力、松开) */
    public record TwoHanded(ResourceLocation animation, ResourceLocation releaseAnimation) {
        public static final RecordLoadable<TwoHanded> LOADER = RecordLoadable.create(
            Loadables.RESOURCE_LOCATION.requiredField("animation", TwoHanded::animation),
            Loadables.RESOURCE_LOCATION.requiredField("release_animation", TwoHanded::releaseAnimation),
            TwoHanded::new);
    }

    /** 蓄力的输入. 序号会发给客户端 (动作包), 只能往后加 */
    public enum Input { LEFT, RIGHT, STANCE }

    /** 长按左键: 最长蓄力时间 (tick), 超过自动取消 */
    public static final int MAX_TICKS = 200;
    /** 长按右键: 使用物品的时长, 足够长, 实际由松开右键结束 */
    public static final int USE_DURATION = 72000;

    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<ChargeAttackModule>defaultHooks(
        TMMHooks.CHARGE_ATTACK, ModifierHooks.GENERAL_INTERACT, ModifierHooks.TOOL_USING, ModifierHooks.MELEE_HIT);
    public static final RecordLoadable<ChargeAttackModule> LOADER = RecordLoadable.create(
        new EnumLoadable<>(Input.class).requiredField("input", ChargeAttackModule::input),
        Conditions.LOADER.directField(module -> new Conditions(module.sneaking, module.offhandShield, module.offhandSneak, module.qiCost)),
        IntLoadable.FROM_ONE.defaultField("full_ticks", 20, ChargeAttackModule::fullTicks),
        FloatLoadable.FROM_ZERO.defaultField("full_attacks", 0f, ChargeAttackModule::fullAttacks),
        Decay.LOADER.directField(module -> new Decay(module.peakTicks, module.decayTicks, module.decayFloor)),
        BooleanLoadable.INSTANCE.defaultField("require_full", false, ChargeAttackModule::requireFull),
        Loadables.RESOURCE_LOCATION.requiredField("animation", ChargeAttackModule::animation),
        Loadables.RESOURCE_LOCATION.requiredField("release_animation", ChargeAttackModule::releaseAnimation),
        Damage.LOADER.directField(module -> new Damage(module.minDamage, module.maxDamage, module.peakCrit)),
        ChargeArea.LOADER.nullableField("area", ChargeAttackModule::area),
        ChargeProjectile.LOADER.nullableField("projectile", ChargeAttackModule::projectile),
        SneakRelease.LOADER.nullableField("sneak_release", ChargeAttackModule::sneakRelease),
        OnHit.LOADER.directField(module -> new OnHit(module.shieldCooldown, module.hitEffect)),
        IntLoadable.FROM_ZERO.defaultField("recovery", 0, ChargeAttackModule::recovery),
        TwoHanded.LOADER.nullableField("two_handed", ChargeAttackModule::twoHanded),
        (input, conditions, fullTicks, fullAttacks, decay, requireFull, animation, releaseAnimation, damage, area, projectile, sneakRelease,
         onHit, recovery, twoHanded) -> new ChargeAttackModule(input, conditions.sneaking(), conditions.offhandShield(), conditions.offhandSneak(),
            conditions.qiCost(), fullTicks, fullAttacks, decay.peakTicks(), decay.decayTicks(), decay.decayFloor(), requireFull, animation, releaseAnimation,
            damage.minDamage(), damage.maxDamage(), damage.peakCrit(), area, projectile, sneakRelease, onHit.shieldCooldown(), onHit.hitEffect(),
            recovery, twoHanded));

    /** 是否用双手动作: 写了 two_handed 且副手空着 (或主手是双手武器, 副手的东西不算, 见 combat.TwoHanded) */
    private boolean useTwoHanded(LivingEntity holder) {
        return twoHanded != null && (holder.getOffhandItem().isEmpty() || net.qiuyu.tinkersmastermind.combat.TwoHanded.blocksOffhand(holder));
    }

    /** 这个人蓄力时循环播放的动作 (副手空着时用双手动作) */
    public ResourceLocation animation(LivingEntity holder) {
        return useTwoHanded(holder) ? twoHanded.animation() : animation;
    }

    /** 这个人松开时的动作 (副手空着时用双手动作) */
    public ResourceLocation releaseAnimation(LivingEntity holder) {
        return useTwoHanded(holder) ? twoHanded.releaseAnimation() : releaseAnimation;
    }

    /** 这个人松开时的动作; sneak 为松开那一刻按着潜行且配了 sneak_release (见 {@link #sneakRelease(Player)}) 时用那种出手的动作 */
    public ResourceLocation releaseAnimation(LivingEntity holder, boolean sneak) {
        return sneak && sneakRelease != null ? sneakRelease.releaseAnimation() : releaseAnimation(holder);
    }

    /** 现在松开是否用 sneak_release 那种出手: 配了且按着潜行. 两端都能用, 在松开那一刻看 */
    public boolean sneakRelease(Player player) {
        return sneakRelease != null && player.isShiftKeyDown();
    }

    /** 这种出手的范围: sneak_release 写了范围就用它的, 否则用 area; 都没有时为 null (打单个目标或放剑气) */
    @Nullable
    public ChargeArea area(boolean sneak) {
        return sneak && sneakRelease != null && sneakRelease.area() != null ? sneakRelease.area() : area;
    }

    @Override
    public RecordLoadable<ChargeAttackModule> getLoader() {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks() {
        return DEFAULT_HOOKS;
    }

    /* 蓄力值 */

    /** 这个玩家现在蓄满要多少 tick: 固定的 full_ticks, 或者跟攻速挂钩时 full_attacks 个攻击间隔. 两端都能用 (攻速属性会同步) */
    public float fullTime(Player player) {
        return fullAttacks > 0 ? Math.max(1, fullAttacks * player.getCurrentItemAttackStrengthDelay()) : fullTicks;
    }

    /** 从按下算起蓄了 ticks 后的蓄力值 (0~1), 见类说明 */
    public float charge(Player player, float ticks) {
        float full = fullTime(player);
        if (ticks < full) {
            return Math.max(0, ticks) / full;
        }
        float over = ticks - full - peakTicks;
        if (over < 0) {
            return 1;
        }
        return 1 - (1 - decayFloor) * Math.min(1, over / decayTicks);
    }

    /** 是否已经蓄满 (之后即使往下掉也算) */
    public boolean isFull(Player player, float ticks) {
        return ticks >= fullTime(player);
    }

    /** 是否在满值保持期间; 不回落的 (decay_floor 为 1) 蓄满以后一直算 */
    public boolean isPeak(Player player, float ticks) {
        float full = fullTime(player);
        return ticks >= full && (decayFloor >= 1 || ticks < full + peakTicks);
    }

    /** 这次松开放出的剑气: 配了剑气, 而且不要求蓄满或已经蓄满; 否则为 null */
    @Nullable
    public ChargeProjectile projectile(Player player, float ticks) {
        return projectile != null && (!projectile.requireFull() || isFull(player, ticks)) ? projectile : null;
    }

    /**
     * 配了要蓄满才放的剑气、这次却没蓄满: 不放剑气, 改为打准星对着的目标 (往前砍一下), 算普通攻击 (储气按普通攻击攒), 不扣 qi_cost
     */
    public boolean strikesInstead(Player player, float ticks) {
        return projectile != null && projectile(player, ticks) == null;
    }

    /**
     * 松开时的攻击冷却 (0~1, 匠魂按它打折伤害). 跟攻速挂钩时按蓄力进度算 (蓄了几分之一个攻击间隔), 否则是玩家自己的攻击冷却
     */
    public float attackCooldown(Player player, float ticks) {
        if (fullAttacks > 0) {
            return Math.max(0, Math.min(1, ticks / player.getCurrentItemAttackStrengthDelay()));
        }
        return player.getAttackStrengthScale(0.5f);
    }

    /** 这个蓄力值对应的伤害倍率 */
    public float damage(float charge) {
        return minDamage + (maxDamage - minDamage) * charge;
    }

    /**
     * 现在按下能否开始蓄力 (长按左键还要求对着空气或生物, 那个只有客户端知道). 架势中的要正在摆架势, 其他的要没在使用物品;
     * 上一次打出后的 recovery 没过完 (主手武器在物品冷却中) 也不行; 配了 qi_cost 的主手武器要攒够气.
     * 不能开始时长按左键的按下照常是普通攻击
     */
    public boolean canStart(Player player) {
        return (input == Input.STANCE || !player.isUsingItem()) && !isRecovering(player) && hasQi(player) && canContinue(player);
    }

    /** 主手武器攒的气够不够这次蓄力攻击 (没配 qi_cost 的总是够). 两端都能用 (气随物品同步) */
    public boolean hasQi(Player player) {
        return qiCost <= 0 || QiEnergyModule.get(player.getMainHandItem()) >= qiCost;
    }

    /** 打出时扣掉主手武器上的 qi_cost 格气, 只在服务端调用 (随物品同步到客户端); 不够时返回 false */
    public boolean consumeQi(Player player) {
        return QiEnergyModule.consume(player.getMainHandItem(), qiCost);
    }

    /** 主手武器是否在物品冷却中 (上一次打出后的 recovery) */
    public static boolean isRecovering(Player player) {
        return player.getCooldowns().isOnCooldown(player.getMainHandItem().getItem());
    }

    /** 打出后让这种武器进入 recovery 的物品冷却 (两端各自调用: 客户端立即生效, 服务端的会同步过去) */
    public void startRecovery(Player player, Item item) {
        if (recovery > 0) {
            player.getCooldowns().addCooldown(item, recovery);
        }
    }

    /** 会不会造成伤害. 不造成伤害的 (只拉 / 推) 打出时不重置攻击冷却 */
    public boolean dealsDamage() {
        return minDamage > 0 || maxDamage > 0;
    }

    /** 蓄力中是否还满足潜行、副手盾、架势的条件, 不满足就取消 */
    public boolean canContinue(Player player) {
        return !Stagger.isStaggered(player)
            && (!sneaking || player.isShiftKeyDown())
            && (!offhandShield || ActionInputs.isShield(player.getOffhandItem()))
            && (input != Input.STANCE || StanceModule.isInStance(player));
    }

    /** 按下左键时对应的蓄力输入: 正在摆架势时是架势中长按左键, 否则是长按左键 */
    public static Input clickInput(Player player) {
        return StanceModule.isInStance(player) ? Input.STANCE : Input.LEFT;
    }

    /* 查找 */

    @Nullable
    @Override
    public ChargeAttackModule getChargeAttack(IToolStackView tool, ModifierEntry modifier, Input input) {
        return input == this.input ? this : null;
    }

    /** 主手武器上这种输入的蓄力攻击 (按词条顺序第一个); 不是匠魂工具、已损坏或没有时为 null. 两端都能用 */
    @Nullable
    public static ChargeAttackModule find(ItemStack stack, Input input) {
        if (!stack.is(TinkerTags.Items.MODIFIABLE)) {
            return null;
        }
        ToolStack tool = ToolStack.from(stack);
        if (tool.isBroken()) {
            return null;
        }
        for (ModifierEntry entry : tool.getModifierList()) {
            ChargeAttackModule module = entry.getHook(TMMHooks.CHARGE_ATTACK).getChargeAttack(tool, entry, input);
            if (module != null) {
                return module;
            }
        }
        return null;
    }

    /** 实体正在长按右键蓄力时的蓄力攻击, 否则为 null. 两端都能用 */
    @Nullable
    public static ChargeAttackModule findUsing(LivingEntity entity) {
        if (!entity.isUsingItem()) {
            return null;
        }
        ItemStack stack = entity.getUseItem();
        if (!stack.is(TinkerTags.Items.MODIFIABLE)) {
            return null;
        }
        ToolStack tool = ToolStack.from(stack);
        ModifierEntry active = GeneralInteractionModifierHook.getActiveModifier(tool);
        return active == ModifierEntry.EMPTY ? null : active.getHook(TMMHooks.CHARGE_ATTACK).getChargeAttack(tool, active, Input.RIGHT);
    }

    /* 长按右键 */

    /**
     * 长按右键时右键是否让给副手: 副手拿着盾时让给盾 (举盾). 写了 offhand_sneak 时改为: 副手拿着盾或匠魂武器 (双持, 右键是匠魂的副手攻击)
     * 且没潜行时让给副手, 潜行时照样蓄力. 副手拿着其他东西时不让.
     * 主手是双手武器 (板斧等, 见 combat.TwoHanded) 时副手不能用, 不让: 否则拿着盾时右键既举不了盾也蓄不了力
     */
    private boolean yieldsToOffhand(Player player) {
        if (net.qiuyu.tinkersmastermind.combat.TwoHanded.blocksOffhand(player)) {
            return false;
        }
        ItemStack offhand = player.getOffhandItem();
        if (offhandSneak) {
            return !player.isShiftKeyDown() && (ActionInputs.isShield(offhand) || offhand.is(TinkerTags.Items.MODIFIABLE));
        }
        return ActionInputs.isShield(offhand);
    }

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source) {
        // 只用主手 (松开时用主手武器攻击); 副手拿着盾等时让给副手, 见 yieldsToOffhand
        if (input != Input.RIGHT || source != InteractionSource.RIGHT_CLICK || hand != InteractionHand.MAIN_HAND || tool.isBroken()
            || !canStart(player) || yieldsToOffhand(player)) {
            return InteractionResult.PASS;
        }
        GeneralInteractionModifierHook.startUsing(tool, modifier.getId(), player, hand);
        if (player instanceof ServerPlayer serverPlayer) {
            ActionDispatcher.startRightCharge(serverPlayer);
        }
        // CONSUME 不挥手
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(IToolStackView tool, ModifierEntry modifier) {
        return input == Input.RIGHT ? USE_DURATION : 0;
    }

    /* 下面几个由匠魂对发起使用的词条的所有模块调用: 和架势写在同一个词条里时, 架势的使用也会走到这里, 只处理长按右键 */

    @Override
    public void onUsingTick(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int timeLeft) {
        if (input == Input.RIGHT && entity instanceof ServerPlayer player) {
            ActionDispatcher.tickRightCharge(player, USE_DURATION - timeLeft);
        }
    }

    @Override
    public void onStoppedUsing(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int timeLeft) {
        if (input != Input.RIGHT) {
            return;
        }
        int ticks = USE_DURATION - timeLeft;
        if (entity instanceof ServerPlayer player) {
            ActionDispatcher.releaseRightCharge(player, this, ticks);
        } else if (entity instanceof Player player && player.level().isClientSide && FMLEnvironment.dist == Dist.CLIENT) {
            // 本地玩家松开右键, 立即播放 (不等服务端)
            ActionInputClient.onRightChargeReleased(player, this, ticks);
        }
    }

    /** 没有松开就结束了使用 (换快捷栏、死亡等), 松开时这里也会调用, 已经结算过的不再处理 */
    @Override
    public void afterStopUsing(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int useDuration, int timeLeft, ModifierEntry activeModifier) {
        if (input == Input.RIGHT && entity instanceof ServerPlayer player && activeModifier.getId().equals(modifier.getId())) {
            ActionDispatcher.endRightCharge(player, USE_DURATION - timeLeft);
        }
    }

    /* 范围攻击配了击退时不用武器本身的击退, 由蓄力攻击向外击退 */

    @Override
    public float beforeMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage, float baseKnockback, float knockback) {
        if (context.getAttacker() instanceof ServerPlayer player) {
            ActionState state = ActionState.get(player);
            if (state != null && state.suppressKnockback) {
                return 0;
            }
        }
        return knockback;
    }
}
