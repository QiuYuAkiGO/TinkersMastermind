package net.qiuyu.tinkersmastermind.compat;

import com.mojang.logging.LogUtils;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.AnimationContainer;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.api.layered.modifier.MirrorModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.client.FirstPersonRig;
import net.qiuyu.tinkersmastermind.combat.ChargeAttackModule;
import net.qiuyu.tinkersmastermind.combat.StanceModule;
import net.qiuyu.tinkersmastermind.combat.UsingAttackConfig;
import net.qiuyu.tinkersmastermind.combat.WeaponMove;
import net.qiuyu.tinkersmastermind.combat.WeaponMoveSet;
import net.qiuyu.tinkersmastermind.combat.WeaponMoves;
import net.qiuyu.tinkersmastermind.combat.network.ActionAnimPacket;
import org.joml.Vector3f;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * playerAnimator 联动, 仅客户端.
 * <p>
 * 这是唯一引用 playerAnimator 的类, 只能在 {@link SkillAnimations#isAvailable()} 为 true 时调用, 否则会因找不到类而崩溃.
 * 每个玩家身上挂一层 {@link SkillLayer}: 蓄力动作和下落举刀由客户端每 tick 按玩家状态切换,
 * 派生技释放动作由服务端发包触发, 武器招式动作 (含长按左键蓄力、使用中攻击) 由攻击者的客户端触发并经服务端转发.
 * 武器的招式 (每种输入播放哪个动作) 来自数据包, 见 {@link WeaponMoves}.
 * 动作文件支持 F3+T 重载资源后立即生效, 方便调整.
 */
public final class PlayerAnimatorCompat {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation LAYER_ID = new ResourceLocation(TinkersMastermind.MOD_ID, "skill");
    /** 动作层优先级, 数值越大越靠上, 会覆盖其他模组较低优先级的动作 */
    private static final int LAYER_PRIORITY = 1500;
    /** 开始蓄力时从原版姿势过渡的时长 (tick) */
    private static final int FADE_IN_USING = 3;
    /** 释放、攻击动作从当前姿势过渡的时长 (tick), 要短, 否则出手显得拖沓 */
    private static final int FADE_IN_RELEASE = 1;
    /** 动作中断时回到原版姿势的时长 (tick) */
    private static final int FADE_OUT = 5;
    /** 松手后保持蓄力姿势等待服务端释放动作的最长时间 (tick), 等不到 (如蓄力不足) 就淡出 */
    private static final int RELEASE_GRACE = 6;
    /** 左键蓄力 (长按左键或架势中长按左键) 松开后这么多 tick 内不开始使用中动作: 架势中打出时还按着右键, 等打出的动作做完再回到架势 */
    private static final int CHARGE_RELEASE_GRACE = 8;
    /** 落地后放下武器的时长 (tick) */
    private static final int LAND_FADE = 6;
    /** 腾空动作开始后至少过这么多 tick 才检测落地, 避免起跳瞬间还算在地面上 */
    private static final int MIN_AIR_TICKS = 3;
    /** 腾空动作最多保持的时间 (tick), 防止飞行、落水等情况一直举着 */
    private static final int MAX_AIR_TICKS = 100;
    /** 离地至少这么多 tick 且正在下落, 才开始下落举刀, 避免下台阶、走下半砖时抖动 */
    private static final int FALL_MIN_AIR_TICKS = 2;
    /** 下落时脚下离地面至少这么高 (格), 才举刀; 平地跳跃最高约 1.25 格, 不会触发 */
    private static final double MIN_RAISE_FALL = 2.0;
    /** 离地面达到这么高 (格) 时举到最高; 介于 MIN_RAISE_FALL 和它之间时按比例举高 */
    private static final double FULL_RAISE_FALL = 5.0;
    /** 刚好 MIN_RAISE_FALL 高时的举刀幅度, 占完整幅度的比例 */
    private static final float MIN_RAISE_WEIGHT = 0.15f;
    /** 测量离地高度的精度 (格) */
    private static final double DROP_STEP = 0.25;
    /** 举刀幅度不到这个比例时攻击, 按没举刀处理 (快速抬手劈出), 避免一下子把手甩到头顶 */
    private static final float HIGH_RAISE_WEIGHT = 0.5f;

    // 代码里直接用到的动作文件, 其余武器动作都由招式文件指定
    /** 劈: 从较高处下落时逐渐举起武器, 保持到落地 (客户端自行触发, 幅度随离地高度变化) */
    private static final ResourceLocation CHOP_FALL_RAISE = id("chop_fall_raise");
    /** 劈 + 剑花 (举着武器时从头顶劈下), 剑花由代码完成 */
    private static final ResourceLocation CHOP_STRIKE_FLOURISH = id("chop_strike_flourish");
    /** 劈 + 剑花 (没举武器时快速抬手劈出) */
    private static final ResourceLocation CHOP_QUICK_STRIKE_FLOURISH = id("chop_quick_strike_flourish");
    /** 转一圈抡 (板斧 W+左键), 整个人转的一圈由代码完成 */
    private static final ResourceLocation SPIN_FULL = id("spin_full");
    /** 双手握戟转一圈 (戟的蓄力回旋斩), 整个人转的一圈由代码完成 */
    private static final ResourceLocation HALBERD_SPIN = id("halberd_spin");
    private static final ResourceLocation DUAL_THRUST = id("dual_thrust");
    private static final ResourceLocation DUAL_SPIN = id("dual_spin");

    /**
     * 动作里由代码完成的整圈旋转. 关键帧转满一圈后回到原位时会反着转回去, 所以整圈旋转不写在动作文件里.
     * 转满一圈和没转是同一个姿势, 转完直接去掉, 不会跳动.
     * @param part        身体部位, 同动作文件里的名字; body 为整个人
     * @param axis        旋转轴: (1,0,0) 为 pitch, (0,1,0) 为 yaw
     * @param start       从第几 tick 开始转
     * @param duration    转一圈用多少 tick
     * @param degrees     转多少度, 必须是 360 的整数倍. rightItem 的 pitch 为负时刀尖先向下转; body 的 yaw 为正时向左转
     * @param easeOut     true 为一开始就最快 (出手无前摇), false 为两头慢中间快
     * @param firstPerson 第一人称是否也转. 整个人转圈时镜头不跟着转, 第一人称只显示关键帧里的挥动, 否则武器会绕着镜头转
     */
    private record Spin(String part, Vec3f axis, int start, int duration, float degrees, boolean easeOut, boolean firstPerson) {}

    private static final Vec3f PITCH = new Vec3f(1, 0, 0);
    private static final Vec3f YAW = new Vec3f(0, 1, 0);
    private static final Map<ResourceLocation, Spin> SPINS = Map.of(
        // 剑花: 劈下去以后把武器顺着劈的方向前后转一圈, 用半秒转完, 两头慢中间快, 看得清
        CHOP_STRIKE_FLOURISH, new Spin("rightItem", PITCH, 3, 10, -360, false, true),
        CHOP_QUICK_STRIKE_FLOURISH, new Spin("rightItem", PITCH, 5, 10, -360, false, true),
        // 转一圈抡: 手臂平伸, 整个人向左转一圈 (斧头从右边领先), 两头慢中间快
        SPIN_FULL, new Spin("body", YAW, 2, 8, 360, false, false),
        // 双手握戟转一圈: 戟柄横在身前伸向右边, 整个人向左转一圈, 同上
        HALBERD_SPIN, new Spin("body", YAW, 2, 8, 360, false, false),
        // 双持转一圈: 两手平伸在两侧, 整个人向左转一圈, 同上
        DUAL_SPIN, new Spin("body", YAW, 2, 8, 360, false, false)
    );

    /** 两只手都在动的动作 (双持同时打): 第一人称连副手也按动作显示, 见 {@link #firstPersonPose(AbstractClientPlayer, float, boolean)} */
    private static final Set<ResourceLocation> BOTH_HANDS = Set.of(DUAL_THRUST, DUAL_SPIN);

    /** 正在为第一人称取姿势, 见 {@link Spin#firstPerson()}. 只在渲染线程上读写 */
    private static boolean extractingFirstPerson;

    /**
     * 第一人称也按动作显示的派生技动作, 见 {@link #firstPersonPose}. 武器招式和下落举刀总是按动作显示;
     * 锤击有自己的第一人称姿势, 不在这里
     */
    private static final Set<ResourceLocation> FIRST_PERSON_SKILLS = Set.of(SkillAnimations.LEAP_SLASH_RAISE);

    /** 已经报过缺失的动作, 避免刷屏 */
    private static final Set<ResourceLocation> MISSING = new HashSet<>();

    /**
     * 原版潜行会改动的轴: 上身前倾 (pitch) 并下移 (y), 手臂随肩膀下移 (y), 腿向后、向下移 (z, y).
     * playerAnimator 读取动作文件时, 动作写到的身体部位的所有轴都会启用, 没写的轴取站立时的默认值. 例如写了 torso
     * 的任意一项 (以前的动作写的是 torso 的弯曲), 潜行时上身就会被扳直、抬回站立的高度, 而腿还在潜行时的位置 (向后
     * 4 像素), 看起来上身直直地平移到了腿的前面; 写了持武器的手臂, 这边的肩膀就回到站立高度, 两边肩膀一高一低.
     * 这些轴动作文件里没写时关掉, 沿用原版的姿势 (潜行或站立).
     * <p>
     * 其他没写的轴保持默认值. 上身 (torso) 即使动作里一项都没写, 也总是启用: 原版攻击时上身会左右扭动 (最多约 11°),
     * 不启用的话会叠加到招式上 (招式的转身写在 body 上, 是整个人转)
     */
    private static final Map<String, List<Function<KeyframeAnimation.StateCollection, KeyframeAnimation.StateCollection.State>>> CROUCH_AXES = Map.of(
        "torso", List.of(part -> part.pitch, part -> part.y),
        "rightArm", List.of(part -> part.y),
        "leftArm", List.of(part -> part.y),
        "rightLeg", List.of(part -> part.y, part -> part.z),
        "leftLeg", List.of(part -> part.y, part -> part.z)
    );

    /** 去掉了潜行轴的动作, 按动作 id 缓存; 重载资源后原动作换了新对象, 重新生成. 只在客户端主线程上读写 */
    private static final Map<ResourceLocation, CrouchSafe> CROUCH_SAFE = new HashMap<>();

    private record CrouchSafe(KeyframeAnimation source, KeyframeAnimation animation) {}

    private PlayerAnimatorCompat() {}

    private static ResourceLocation id(String name) {
        return new ResourceLocation(TinkersMastermind.MOD_ID, name);
    }

    /** 取动作, 上身总是启用, 再关掉动作里没写的潜行轴, 见 {@link #CROUCH_AXES}. 动作不存在时返回 null */
    @Nullable
    private static KeyframeAnimation loadAnimation(ResourceLocation id) {
        KeyframeAnimation source = PlayerAnimationRegistry.getAnimation(id);
        if (source == null) {
            return null;
        }
        CrouchSafe cached = CROUCH_SAFE.get(id);
        if (cached == null || cached.source() != source) {
            cached = new CrouchSafe(source, crouchSafe(source));
            CROUCH_SAFE.put(id, cached);
        }
        return cached.animation();
    }

    private static KeyframeAnimation crouchSafe(KeyframeAnimation source) {
        KeyframeAnimation.AnimationBuilder builder = source.mutableCopy();
        KeyframeAnimation.StateCollection torso = builder.getPart("torso");
        if (torso != null) {
            torso.fullyEnablePart(true);
        }
        CROUCH_AXES.forEach((name, axes) -> {
            KeyframeAnimation.StateCollection part = builder.getPart(name);
            if (part != null) {
                for (Function<KeyframeAnimation.StateCollection, KeyframeAnimation.StateCollection.State> axis : axes) {
                    KeyframeAnimation.StateCollection.State state = axis.apply(part);
                    if (state.length() == 0) {
                        state.setEnabled(false);
                    }
                }
            }
        });
        return builder.build();
    }

    /** 客户端初始化时调用 */
    public static void init() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER_ID, LAYER_PRIORITY, player -> new SkillLayer());
        MinecraftForge.EVENT_BUS.addListener(PlayerAnimatorCompat::onClientTick);
    }

    /** 收到服务端的派生技动作包时调用 */
    public static void play(int entityId, ResourceLocation animation, boolean mirrored, SkillAnimations.Mode mode) {
        AbstractClientPlayer player = getPlayer(entityId);
        SkillLayer layer = player == null ? null : getLayer(player);
        if (layer != null) {
            layer.receive(animation, mirrored, mode);
        }
    }

    /** 收到服务端转发的其他玩家的出招时调用, 按这个玩家手里的武器查招式 */
    public static void playMove(int entityId, WeaponMove move) {
        AbstractClientPlayer player = getPlayer(entityId);
        if (player != null) {
            playMove(player, move);
        }
    }

    /** 玩家出了一招 (本地玩家按下攻击键时直接调用) */
    public static void playMove(AbstractClientPlayer player, WeaponMove move) {
        SkillLayer layer = getLayer(player);
        if (layer != null) {
            layer.playMove(player, move);
        }
    }

    /** 玩家开始长按左键蓄力: 循环播放蓄力动作, 直到松开 (播放松开的那一招) 或取消 */
    public static void startCharge(AbstractClientPlayer player, ResourceLocation animation) {
        SkillLayer layer = getLayer(player);
        if (layer != null) {
            layer.startCharge(player, animation);
        }
    }

    /** 蓄力被取消: 蓄力动作淡出 */
    public static void stopCharge(AbstractClientPlayer player) {
        SkillLayer layer = getLayer(player);
        if (layer != null) {
            layer.stopCharge();
        }
    }

    /**
     * 收到服务端转发的其他玩家的蓄力或使用中攻击时调用, 按这个玩家手里的武器查动作
     * @param step 使用中攻击的连段第几下; 蓄力时为蓄力输入 ({@link ChargeAttackModule.Input}) 的序号
     */
    public static void playAction(int entityId, ActionAnimPacket.Kind kind, int step) {
        AbstractClientPlayer player = getPlayer(entityId);
        SkillLayer layer = player == null ? null : getLayer(player);
        if (layer == null) {
            return;
        }
        if (kind == ActionAnimPacket.Kind.USING_ATTACK) {
            WeaponMoveSet moves = WeaponMoves.get(true, player.getMainHandItem());
            UsingAttackConfig usingAttack = moves == null ? null : moves.usingAttack();
            if (usingAttack != null) {
                layer.playMove(player, usingAttack.get(step));
            }
            return;
        }
        ChargeAttackModule.Input[] inputs = ChargeAttackModule.Input.values();
        ChargeAttackModule charge = ChargeAttackModule.find(player.getMainHandItem(), inputs[Math.floorMod(step, inputs.length)]);
        switch (kind) {
            case CHARGE_START -> {
                if (charge != null) {
                    layer.startCharge(player, charge.animation(player));
                }
            }
            case CHARGE_RELEASE, CHARGE_RELEASE_SNEAK -> {
                if (charge != null) {
                    layer.playMove(player, new WeaponMove(charge.releaseAnimation(player, kind == ActionAnimPacket.Kind.CHARGE_RELEASE_SNEAK), null, 1));
                } else {
                    layer.stopCharge();
                }
            }
            case CHARGE_CANCEL -> layer.stopCharge();
            default -> {}
        }
    }

    /**
     * 第一人称: 玩家当前武器动作里持武器那只手的第三人称姿势和动作占比, 没有需要接管的动作时返回 null.
     * 动作从原版姿势淡入、结束后回到原版姿势的过程都体现在占比里, 第一人称据此和原版持握平滑过渡
     */
    @Nullable
    public static FirstPersonRig.Pose firstPersonPose(AbstractClientPlayer player, float partialTick) {
        return firstPersonPose(player, partialTick, false);
    }

    /**
     * 同 {@link #firstPersonPose(AbstractClientPlayer, float)}, offhand 为 true 时取另一只手 (副手) 的姿势:
     * 只有两只手都在动的动作 (双持同时打) 才有, 其他动作的副手保持原版, 返回 null
     */
    @Nullable
    public static FirstPersonRig.Pose firstPersonPose(AbstractClientPlayer player, float partialTick, boolean offhand) {
        SkillLayer layer = getLayer(player);
        if (layer == null || !layer.firstPerson || !layer.isActive() || offhand && !layer.bothHands) {
            return null;
        }
        layer.setupAnim(partialTick);
        // 握把修正在最外层, 这里取它里面一层 (镜像) 的数值, 握把由第一人称按还原后的转动重新算
        extractingFirstPerson = true;
        try {
            // 镜像 (左手持武器) 时持武器的是左手; 副手是另一只
            return PoseExtractor.extract(layer.mirror, layer.mirror.isEnabled() != offhand, partialTick);
        } finally {
            extractingFirstPerson = false;
        }
    }

    @Nullable
    private static AbstractClientPlayer getPlayer(int entityId) {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.getEntity(entityId) instanceof AbstractClientPlayer player ? player : null;
    }

    @Nullable
    private static SkillLayer getLayer(AbstractClientPlayer player) {
        return PlayerAnimationAccess.getPlayerAssociatedData(player).get(LAYER_ID) instanceof SkillLayer layer ? layer : null;
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.level == null || minecraft.isPaused()) {
            return;
        }
        for (AbstractClientPlayer player : minecraft.level.players()) {
            SkillLayer layer = getLayer(player);
            if (layer != null) {
                layer.updateUsing(player);
                layer.updateAirborne(player);
                layer.updateFalling(player);
            }
        }
    }

    /** 每个玩家一层, 最外层套一个镜像修饰器, 用于左手持握 */
    private static class SkillLayer extends ModifierLayer<IAnimation> {
        private final MirrorModifier mirror = new BendFixedMirrorModifier();
        /** 当前正在播放的使用中动作 (右键蓄力), 没有则为 null */
        @Nullable
        private ResourceLocation using;
        private int grace;
        /**
         * 使用中动作刚被松开的动作或取消接管, 这么多 tick 内不再开始使用中动作: 服务端的"停止使用"同步得比动作包晚,
         * 其他玩家那边这期间看起来还在使用, 会把蓄力动作重新播一遍盖住松开的动作
         */
        private int usingSuppressed;
        /** 当前保持到落地的动作 (服务端触发, 如跳斩起跳), 没有则为 null */
        @Nullable
        private ResourceLocation airborne;
        private int airborneTicks;
        /** 是否正在播放下落举刀 (客户端自行触发) */
        private boolean falling;
        /** 本次下落举刀的幅度, 占完整幅度的比例, 由开始举刀时的离地高度决定 */
        private float raiseWeight;
        /** 本次离地的时长 (tick) */
        private int airTicks;
        /** 本次离地已经攻击过, 落地前不再重新举刀 */
        private boolean struck;
        /** 当前动作在第一人称也按动作显示 */
        private boolean firstPerson;
        /** 当前动作两只手都在动 (双持同时打), 第一人称副手也按动作显示 */
        private boolean bothHands;
        /** 是否正在播放长按左键的蓄力动作 (等松开或取消) */
        private boolean charging;

        SkillLayer() {
            mirror.setEnabled(false);
            addModifierBefore(mirror);
            // 握把修正放在最外层, 收到的已经是镜像后的左右手数据
            addModifierBefore(new GripModifier());
        }

        void play(ResourceLocation id, boolean mirrored, int fade) {
            play(id, mirrored, fade, 1, FIRST_PERSON_SKILLS.contains(id));
        }

        /**
         * @param weight      动作幅度, 占完整幅度的比例, 1 为原样播放
         * @param firstPerson 第一人称是否也按动作显示
         */
        void play(ResourceLocation id, boolean mirrored, int fade, float weight, boolean firstPerson) {
            KeyframeAnimation animation = loadAnimation(id);
            if (animation == null) {
                if (MISSING.add(id)) {
                    LOGGER.warn("Missing player animation {}", id);
                }
                return;
            }
            mirror.setEnabled(mirrored);
            this.firstPerson = firstPerson;
            this.bothHands = BOTH_HANDS.contains(id);
            IAnimation player = new KeyframeAnimationPlayer(animation);
            Spin spin = SPINS.get(id);
            if (spin != null) {
                player = new SpinningAnimation(player, spin);
            }
            if (weight < 1) {
                player = new WeightedAnimation(player, weight);
            }
            replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fade, Ease.INOUTSINE), player);
        }

        /** 处理服务端发来的派生技动作 */
        void receive(ResourceLocation animation, boolean mirrored, SkillAnimations.Mode mode) {
            switch (mode) {
                case ONCE -> {
                    // 释放动作接管了蓄力或腾空动作, 不再需要淡出
                    takeOverUsing();
                    airborne = null;
                    falling = false;
                    charging = false;
                    play(animation, mirrored, FADE_IN_RELEASE);
                }
                case UNTIL_LANDING -> {
                    // 跳斩起跳会顶替普通的下落举刀
                    using = null;
                    falling = false;
                    charging = false;
                    airborne = animation;
                    airborneTicks = 0;
                    play(animation, mirrored, FADE_IN_USING);
                }
            }
        }

        /** 玩家出了一招 (打中或挥空) */
        void playMove(AbstractClientPlayer player, WeaponMove move) {
            // 举着武器 (跳斩起跳或较高处下落举刀) 时, 有举刀版本的招式改用举刀版本 (从头顶劈下)
            boolean raised = airborne != null || falling && raiseWeight >= HIGH_RAISE_WEIGHT;
            // 攻击接管了举刀动作, 本次离地不再重新举刀 (落地时自动清除); 也接管右键蓄力的动作 (松开右键)
            takeOverUsing();
            if (charging) {
                usingSuppressed = Math.max(usingSuppressed, CHARGE_RELEASE_GRACE);
            }
            airborne = null;
            falling = false;
            charging = false;
            struck = true;
            play(move.animation(raised), SkillAnimations.isLeftArm(player, InteractionHand.MAIN_HAND), FADE_IN_RELEASE, 1, true);
        }

        /** 开始长按左键蓄力: 接管下落举刀等动作, 循环播放蓄力动作, 第一人称也按动作显示 */
        void startCharge(AbstractClientPlayer player, ResourceLocation animation) {
            using = null;
            airborne = null;
            falling = false;
            charging = true;
            play(animation, SkillAnimations.isLeftArm(player, InteractionHand.MAIN_HAND), FADE_IN_USING, 1, true);
        }

        /** 蓄力取消 (长按左键或右键): 淡出回到原版姿势 (没在蓄力时什么都不做) */
        void stopCharge() {
            if (charging || using != null) {
                charging = false;
                takeOverUsing();
                fadeOut(FADE_OUT);
            }
        }

        /** 使用中动作被接管 (松开或取消), 暂时不再开始使用中动作, 见 {@link #usingSuppressed} */
        private void takeOverUsing() {
            if (using != null) {
                using = null;
                usingSuppressed = RELEASE_GRACE;
            }
        }

        /** 按玩家当前的使用状态开始或结束蓄力动作; 左键蓄力 (架势中长按左键时也在使用物品) 期间不管, 由蓄力自己的开始、松开、取消处理 */
        void updateUsing(AbstractClientPlayer player) {
            if (charging) {
                return;
            }
            ResourceLocation wanted = SkillAnimations.getUsingAnimation(player);
            if (usingSuppressed > 0) {
                usingSuppressed--;
                if (using == null) {
                    return;
                }
            }
            if (wanted != null) {
                if (!wanted.equals(using)) {
                    using = wanted;
                    airborne = null;
                    falling = false;
                    charging = false;
                    // 右键蓄力和架势的姿势第一人称也按动作显示
                    boolean firstPerson = FIRST_PERSON_SKILLS.contains(wanted) || ChargeAttackModule.findUsing(player) != null
                        || StanceModule.isInStance(player);
                    play(wanted, SkillAnimations.isLeftArm(player, player.getUsedItemHand()), FADE_IN_USING, 1, firstPerson);
                }
                grace = RELEASE_GRACE;
            } else if (using != null && --grace <= 0) {
                using = null;
                fadeOut(FADE_OUT);
            }
        }

        /** 保持到落地的动作: 落地 (或落水、滑翔、超时) 后自然放下 */
        void updateAirborne(AbstractClientPlayer player) {
            if (airborne == null) {
                return;
            }
            airborneTicks++;
            boolean landed = airborneTicks > MIN_AIR_TICKS && (player.onGround() || player.isInWater() || player.isFallFlying() || player.isPassenger());
            if (landed || airborneTicks > MAX_AIR_TICKS) {
                airborne = null;
                fadeOut(LAND_FADE);
            }
        }

        /**
         * 跳跃招式有举刀版本的武器 (劈): 离地面足够高且开始下落时逐渐举起武器, 离地越高举得越高, 落地自然放下.
         * 空中攻击时的劈出见 {@link #playMove}
         */
        void updateFalling(AbstractClientPlayer player) {
            if (!SkillAnimations.isAirborne(player)) {
                airTicks = 0;
                struck = false;
                if (falling) {
                    falling = false;
                    fadeOut(LAND_FADE);
                }
                return;
            }
            airTicks++;
            WeaponMoveSet moves = WeaponMoves.get(true, player.getMainHandItem());
            boolean holding = moves != null && moves.raisesWhenFalling();
            if (falling) {
                // 空中换掉了武器
                if (!holding) {
                    falling = false;
                    fadeOut(FADE_OUT);
                }
                return;
            }
            // 跳斩起跳、蓄力等动作进行中, 或本次离地已经攻击过时不触发
            boolean descending = player.getY() < player.yo - 0.01;
            if (holding && descending && airTicks >= FALL_MIN_AIR_TICKS && airborne == null && using == null && !charging && !struck && isHighAbove(player, MIN_RAISE_FALL)) {
                falling = true;
                float progress = (float) ((measureDrop(player) - MIN_RAISE_FALL) / (FULL_RAISE_FALL - MIN_RAISE_FALL));
                raiseWeight = Mth.lerp(progress, MIN_RAISE_WEIGHT, 1f);
                play(CHOP_FALL_RAISE, SkillAnimations.isLeftArm(player, InteractionHand.MAIN_HAND), FADE_IN_USING, raiseWeight, true);
            }
        }

        /** 离地面大约多高 (格), 按 DROP_STEP 向下逐段检测, 范围 MIN_RAISE_FALL ~ FULL_RAISE_FALL. 只在开始举刀时测一次 */
        private static double measureDrop(AbstractClientPlayer player) {
            double drop = MIN_RAISE_FALL;
            while (drop < FULL_RAISE_FALL && isHighAbove(player, drop + DROP_STEP)) {
                drop += DROP_STEP;
            }
            return drop;
        }

        /**
         * 把整个碰撞箱向下扫这么高, 范围内没有可站立的方块、实体或液体, 说明离地面至少这么高.
         * 用整个碰撞箱而不是脚底一条射线, 跑跳擦过方块边缘时不会误判为悬空
         */
        private static boolean isHighAbove(AbstractClientPlayer player, double height) {
            AABB below = player.getBoundingBox().expandTowards(0, -height, 0).deflate(1.0E-3, 0, 1.0E-3);
            return player.level().noCollision(player, below) && !player.level().containsAnyLiquid(below);
        }

        private void fadeOut(int ticks) {
            replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(ticks, Ease.INOUTSINE), null);
        }
    }

    /** 让手持物品绕握把转动, 而不是绕手掌前面的一个点转, 大角度转动时握把始终在手心. 见 {@link FirstPersonRig#gripOffset} */
    private static class GripModifier extends dev.kosmx.playerAnim.api.layered.modifier.AbstractModifier {
        @Override
        public Vec3f get3DTransform(String modelName, TransformType type, float tickDelta, Vec3f value0) {
            Vec3f value = super.get3DTransform(modelName, type, tickDelta, value0);
            if (type != TransformType.POSITION || !modelName.endsWith("Item")) {
                return value;
            }
            Vec3f rotation = super.get3DTransform(modelName, TransformType.ROTATION, tickDelta, Vec3f.ZERO);
            Vector3f offset = FirstPersonRig.gripOffset(rotation.getX(), rotation.getY(), rotation.getZ());
            return value.add(new Vec3f(offset.x, offset.y, offset.z));
        }
    }

    /**
     * 从动作里还原持武器那只手的姿势. 动作的每个数值都是默认值和关键帧值按动作占比的混合 (淡入淡出、
     * 首个关键帧之前、结束后回到默认姿势都是如此), 对默认值是线性的: 用两个不同的默认值各取一次手臂 pitch
     * 就能算出占比, 再从各个数值里去掉默认值那部分, 得到不受淡入淡出影响的动作姿势.
     * 单独放一个类, 离线检查时不需要加载 Minecraft 的类
     */
    private static final class PoseExtractor {
        private PoseExtractor() {}

        @Nullable
        static FirstPersonRig.Pose extract(IAnimation source, boolean left, float tickDelta) {
            String arm = left ? "leftArm" : "rightArm";
            String item = left ? "leftItem" : "rightItem";
            Vec3f armRot = source.get3DTransform(arm, TransformType.ROTATION, tickDelta, Vec3f.ZERO);
            float weight = 1 - (source.get3DTransform(arm, TransformType.ROTATION, tickDelta, new Vec3f(1, 0, 0)).getX() - armRot.getX());
            if (weight < 1.0E-3f) {
                return null;
            }
            weight = Math.min(weight, 1);
            Vec3f pivot = new Vec3f(left ? 5 : -5, 2, 0);
            // 上身弯曲写在 body 上: playerAnimator 只让头和手臂跟着 body 的弯曲走, torso 的弯曲只弯上身这一块
            Vec3f bend = source.get3DTransform("body", TransformType.BEND, tickDelta, Vec3f.ZERO);
            return new FirstPersonRig.Pose(weight, left,
                source.get3DTransform("body", TransformType.ROTATION, tickDelta, Vec3f.ZERO).getY() / weight,
                bend.getX() / weight, bend.getY() / weight,
                unblend(source.get3DTransform(arm, TransformType.POSITION, tickDelta, pivot), pivot, weight),
                unblend(armRot, Vec3f.ZERO, weight),
                unblend(source.get3DTransform(item, TransformType.POSITION, tickDelta, Vec3f.ZERO), Vec3f.ZERO, weight),
                unblend(source.get3DTransform(item, TransformType.ROTATION, tickDelta, Vec3f.ZERO), Vec3f.ZERO, weight));
        }

        /** value = 默认值 * (1 - 占比) + 动作值 * 占比, 求动作值 */
        private static Vector3f unblend(Vec3f value, Vec3f value0, float weight) {
            return new Vector3f(
                (value.getX() - value0.getX() * (1 - weight)) / weight,
                (value.getY() - value0.getY() * (1 - weight)) / weight,
                (value.getZ() - value0.getZ() * (1 - weight)) / weight);
        }
    }

    /**
     * 修正弯曲的镜像. playerAnimator 的镜像把弯曲幅度取反、方向不变, 前弯的上身镜像后会变成后仰;
     * 左右镜像前后方向不变, 正确的做法是弯曲方向 (axis) 取反、幅度不变. 旋转和位置沿用原来的镜像
     */
    private static class BendFixedMirrorModifier extends MirrorModifier {
        @Override
        protected Vec3f transformVector(Vec3f value, TransformType type) {
            if (type == TransformType.BEND) {
                return new Vec3f(-value.getX(), value.getY(), value.getZ());
            }
            return super.transformVector(value, type);
        }
    }

    /**
     * 按比例减弱的动作: 姿势 = 原版姿势 + (动作姿势 - 原版姿势) × weight.
     * 淡出和切换到下一个动作时也从减弱后的姿势过渡, 不会先跳到完整姿势
     */
    private static class WeightedAnimation extends AnimationContainer<IAnimation> {
        private final float weight;

        WeightedAnimation(IAnimation animation, float weight) {
            super(animation);
            this.weight = weight;
        }

        @Override
        public Vec3f get3DTransform(String modelName, TransformType type, float tickDelta, Vec3f value0) {
            Vec3f full = super.get3DTransform(modelName, type, tickDelta, value0);
            return value0.add(full.subtract(value0).scale(weight));
        }
    }

    /** 在动作上叠加一次整圈旋转, 见 {@link Spin} */
    private static class SpinningAnimation extends AnimationContainer<IAnimation> {
        private final Spin spin;
        /** 动作开始后经过的 tick */
        private int ticks;

        SpinningAnimation(IAnimation animation, Spin spin) {
            super(animation);
            this.spin = spin;
        }

        @Override
        public void tick() {
            super.tick();
            ticks++;
        }

        @Override
        public Vec3f get3DTransform(String modelName, TransformType type, float tickDelta, Vec3f value0) {
            Vec3f value = super.get3DTransform(modelName, type, tickDelta, value0);
            if (type != TransformType.ROTATION || !spin.part().equals(modelName) || extractingFirstPerson && !spin.firstPerson()) {
                return value;
            }
            float progress = (ticks + tickDelta - spin.start()) / spin.duration();
            // 还没开始或已经转满一圈, 和没转是同一个姿势
            if (progress <= 0 || progress >= 1) {
                return value;
            }
            double eased = spin.easeOut() ? Math.sin(progress * Math.PI / 2) : (1 - Math.cos(progress * Math.PI)) / 2;
            return value.add(spin.axis().scale((float) (Math.toRadians(spin.degrees()) * eased)));
        }
    }
}
