package net.qiuyu.tinkersmastermind.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.ActionInputs;
import net.qiuyu.tinkersmastermind.combat.ActionState;
import net.qiuyu.tinkersmastermind.combat.ChargeAttackModule;
import net.qiuyu.tinkersmastermind.combat.DualWield;
import net.qiuyu.tinkersmastermind.combat.InputType;
import net.qiuyu.tinkersmastermind.combat.StanceModule;
import net.qiuyu.tinkersmastermind.combat.UsingAttackConfig;
import net.qiuyu.tinkersmastermind.combat.WeaponMove;
import net.qiuyu.tinkersmastermind.combat.WeaponMoveSet;
import net.qiuyu.tinkersmastermind.combat.WeaponMoves;
import net.qiuyu.tinkersmastermind.combat.network.ChargePacket;
import net.qiuyu.tinkersmastermind.combat.network.SwingPacket;
import net.qiuyu.tinkersmastermind.combat.network.UsingAttackPacket;
import net.qiuyu.tinkersmastermind.compat.PlayerAnimatorCompat;
import net.qiuyu.tinkersmastermind.compat.SkillAnimations;
import net.qiuyu.tinkersmastermind.register.ModNetwork;

import javax.annotation.Nullable;

/**
 * 本地玩家的攻击输入, 判定后立即播放动作 (没有网络延迟), 并发给服务端复核. 不 mixin, 只用 Forge 事件:
 * <ul>
 *   <li>普通出招: 按下攻击键时判定输入和连段 ({@link InputEvent.InteractionKeyMappingTriggered}).
 *       服务端复核后触发出招钩子、转发给周围玩家; 预测错了会发包纠正连段状态.</li>
 *   <li>长按左键蓄力 ({@link ChargeAttackModule}): 满足条件 (潜行等) 时按下攻击键不出手, 直接开始蓄力.
 *       蓄力中每 tick 结束时看攻击键是否还按着, 松开就打出 (按下就松开蓄力为 0, 伤害倍率为最低值, 一般是 1 倍, 和普通攻击一样),
 *       打开界面、换武器、开始使用物品、条件不满足、超时则取消.
 *       只在对着空气或生物时进入, 对着方块照常挖掘; 蓄力期间对着方块也不会挖.</li>
 *   <li>架势中长按左键蓄力 ({@link StanceModule}): 摆着架势 (使用物品) 时原版会吞掉点击, 客户端 tick 开始时先读走, 有点击就开始蓄力,
 *       之后和长按左键一样; 松开右键 (架势结束) 就取消.</li>
 *   <li>长按右键蓄力: 走原版的使用物品, 这一 tick 原版要松开右键时先把客户端算的蓄力时长报给服务端;
 *       松开时 (匠魂调用 {@link #onRightChargeReleased}) 立即播放松开的动作.</li>
 *   <li>松开那一刻按着潜行且配了 {@code sneak_release} 时用那种出手的动作; 范围配了冲刺的由 {@link DashClient} 冲.</li>
 *   <li>使用中攻击 ({@link UsingAttackConfig}): 原版在使用物品时会在处理按键时吞掉攻击键的点击, 不触发任何事件.
 *       客户端 tick 开始时 (早于原版处理按键) 先把点击读走, 发给服务端.</li>
 * </ul>
 * 没装 playerAnimator 时自己看不到动作, 但仍然发包, 钩子照常生效, 装了的玩家也能看到.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ActionInputClient {
    /** 上次出招的 tick, 一 tick 内连点多次只算一招 (服务端也是如此) */
    private static int lastSwingTick = Integer.MIN_VALUE;
    /** 正在蓄力: 按下的 tick (蓄力时长从按下算起), 没在蓄力时为 -1 */
    private static int chargeStart = -1;
    /** 蓄力用的武器, 换了就取消 */
    @Nullable
    private static Item chargeItem;
    /** 正在进行的蓄力是长按左键还是架势中长按左键 */
    private static ChargeAttackModule.Input chargeInput = ChargeAttackModule.Input.LEFT;

    private ActionInputClient() {}

    /** 最低优先级: 其他模组取消了这次攻击时不会收到 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClickInput(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) {
            return;
        }
        // 蓄力期间, 原版对着方块时每 tick 都会想挖, 一律拦下
        if (chargeStart >= 0) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || !isSwing(minecraft) || player.tickCount == lastSwingTick) {
            return;
        }
        // 满足蓄力条件时按下就开始蓄力, 不出手
        ChargeAttackModule charge = ChargeAttackModule.find(player.getMainHandItem(), ChargeAttackModule.Input.LEFT);
        if (charge != null && charge.canStart(player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
            lastSwingTick = player.tickCount;
            startCharge(player, charge, ChargeAttackModule.Input.LEFT);
            return;
        }
        // 满足条件但上一次打出后的间隔没过完 (转圈还没转完): 这一下什么都不做, 不打断转圈
        if (charge != null && !player.isUsingItem() && charge.canContinue(player) && ChargeAttackModule.isRecovering(player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        WeaponMoveSet moves = WeaponMoves.get(true, player.getMainHandItem());
        ActionState state = ActionState.get(player);
        if (moves == null || state == null) {
            return;
        }
        lastSwingTick = player.tickCount;
        // 此时攻击冷却还没有重置
        InputType input = ActionInputs.classify(player, moves, player.getAttackStrengthScale(0.5f));
        // 上一招要在记下这一招之前取, 选招钩子 (连段分支) 用
        ActionState.PreviousSwing previous = state.previous(player.tickCount, 0);
        int step = state.advance(input, moves.length(input), player.tickCount, ActionInputs.comboWindow(player, moves));
        ModNetwork.get().sendToServer(new SwingPacket(input, step, targetId(minecraft)));
        WeaponMove move = ActionInputs.selectMove(player, player.getMainHandItem(), input, step, moves.get(input, step), previous);
        // 双持同时打: 副手也进入攻击间隔 (服务端也会做, 本地先做让副手的冷却显示及时)
        if (move.dualStrike()) {
            DualWield.resetCooldown(player);
        }
        // 出招后攻击冷却减少 (如剑花): 原版接着就会重置攻击冷却, 到这个 tick 末尾再补, 见 ActionState#reduceCooldown
        if (move.cooldownReduction() > 0) {
            state.reduceCooldown(move.cooldownReduction(), player.tickCount);
        }
        if (SkillAnimations.isAvailable()) {
            PlayerAnimatorCompat.playMove(player, move);
        }
    }

    /** 原版使用物品时把移动输入乘 0.2 (减速到两成); 这个事件在那之前, 不减速的架势 (keep_speed) 先除回去 */
    private static final float USING_ITEM_SLOWDOWN = 0.2f;

    /** 不减速的架势 (见 {@link StanceModule#keepSpeed}): 架势中 (含架势中的蓄力) 移动输入先放大, 抵消原版使用物品的减速 */
    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        Player player = event.getEntity();
        if (player.isUsingItem() && !player.isPassenger()) {
            StanceModule stance = StanceModule.findUsing(player);
            if (stance != null && stance.keepSpeed()) {
                event.getInput().leftImpulse /= USING_ITEM_SLOWDOWN;
                event.getInput().forwardImpulse /= USING_ITEM_SLOWDOWN;
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        // 暂停时也要检查: 暂停界面打开时蓄力要按取消处理, 不能等关掉界面后当作松开
        if (player == null) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            // 必须在原版处理按键之前, 否则点击已经被吞掉了 / 松开右键的包已经发出去了
            checkStanceCharge(minecraft, player);
            checkUsingAttack(minecraft, player);
            checkRightRelease(minecraft, player);
        } else {
            ActionState state = ActionState.get(player);
            if (state != null) {
                state.applyCooldownFloor(player);
            }
            if (chargeStart >= 0) {
                updateCharge(minecraft, player);
            }
        }
    }

    /** 断开连接时清掉服务端同步来的招式和进行中的输入 */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        WeaponMoves.clearClient();
        lastSwingTick = Integer.MIN_VALUE;
        chargeStart = -1;
        chargeItem = null;
    }

    /** 服务端拒绝或取消了本地玩家的长按左键蓄力: 停下, 不再发包 */
    public static void onChargeCancelledByServer() {
        if (chargeStart >= 0) {
            chargeStart = -1;
            chargeItem = null;
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && SkillAnimations.isAvailable()) {
                PlayerAnimatorCompat.stopCharge(player);
            }
        }
    }

    /** 本地玩家正在蓄力时的蓄力攻击和蓄了多少 tick (含 partialTick), 用来画蓄力条; 没在蓄力时为 null */
    @Nullable
    public static ChargeProgress chargeProgress(LocalPlayer player, float partialTick) {
        if (chargeStart >= 0) {
            ChargeAttackModule charge = ChargeAttackModule.find(player.getMainHandItem(), chargeInput);
            return charge == null ? null : new ChargeProgress(charge, player.tickCount - chargeStart + partialTick);
        }
        ChargeAttackModule charge = ChargeAttackModule.findUsing(player);
        return charge == null ? null : new ChargeProgress(charge, player.getTicksUsingItem() + partialTick);
    }

    /** 蓄力条要显示的: 蓄力攻击和蓄了多少 tick */
    public record ChargeProgress(ChargeAttackModule charge, float ticks) {}

    /* 长按左键蓄力 */

    /** 按下攻击键时开始蓄力: 通知服务端 (服务端按玩家是否摆着架势自己判断是哪种), 播放蓄力动作 */
    private static void startCharge(LocalPlayer player, ChargeAttackModule charge, ChargeAttackModule.Input input) {
        chargeStart = player.tickCount;
        chargeItem = player.getMainHandItem().getItem();
        chargeInput = input;
        ModNetwork.get().sendToServer(new ChargePacket(ChargePacket.Action.START, SwingPacket.NO_TARGET, 0));
        if (SkillAnimations.isAvailable()) {
            PlayerAnimatorCompat.startCharge(player, charge.animation(player));
        }
    }

    /** 每 tick 结束时: 该取消就取消, 攻击键松开了就打出 */
    private static void updateCharge(Minecraft minecraft, LocalPlayer player) {
        ChargeAttackModule charge = ChargeAttackModule.find(player.getMainHandItem(), chargeInput);
        int ticks = player.tickCount - chargeStart;
        // 打开界面时原版会把所有按键置为松开, 要先判断, 当作取消而不是松开. 架势中的蓄力本来就在使用物品, 架势结束由 canContinue 管
        boolean usingOther = chargeInput != ChargeAttackModule.Input.STANCE && player.isUsingItem();
        boolean interrupted = charge == null || minecraft.screen != null || !player.isAlive() || usingOther
            || !player.getMainHandItem().is(chargeItem) || ticks > ChargeAttackModule.MAX_TICKS;
        boolean released = !minecraft.options.keyAttack.isDown();
        if (!interrupted && released && (!charge.requireFull() || charge.isFull(player, ticks))) {
            Item item = chargeItem;
            chargeStart = -1;
            chargeItem = null;
            lastSwingTick = player.tickCount;
            ModNetwork.get().sendToServer(new ChargePacket(ChargePacket.Action.RELEASE, targetId(minecraft), ticks));
            boolean sneak = charge.sneakRelease(player);
            strikeLocally(player, charge.dealsDamage());
            charge.startRecovery(player, item);
            DashClient.start(player, charge.area(sneak));
            if (SkillAnimations.isAvailable()) {
                PlayerAnimatorCompat.playMove(player, releaseMove(player, charge, sneak));
            }
        } else if (interrupted || released || !charge.canContinue(player)) {
            // 松开潜行、副手的盾没了或架势结束才取消, 和松开左键在同一 tick 时上面已经按松开打出; 要求蓄满却没蓄满就松开也取消
            chargeStart = -1;
            chargeItem = null;
            ModNetwork.get().sendToServer(new ChargePacket(ChargePacket.Action.CANCEL, SwingPacket.NO_TARGET, 0));
            if (SkillAnimations.isAvailable()) {
                PlayerAnimatorCompat.stopCharge(player);
            }
        }
    }

    /* 架势中长按左键蓄力 */

    /** 摆着架势、武器有架势中的蓄力时, 读走这一 tick 的攻击键点击 (原版会吞掉), 有点击就开始蓄力 */
    private static void checkStanceCharge(Minecraft minecraft, LocalPlayer player) {
        if (chargeStart >= 0 || minecraft.screen != null || player.isSpectator() || !StanceModule.isInStance(player)) {
            return;
        }
        ChargeAttackModule charge = ChargeAttackModule.find(player.getMainHandItem(), ChargeAttackModule.Input.STANCE);
        if (charge == null || !charge.canStart(player)) {
            return;
        }
        boolean clicked = false;
        while (minecraft.options.keyAttack.consumeClick()) {
            clicked = true;
        }
        if (clicked && player.tickCount != lastSwingTick) {
            lastSwingTick = player.tickCount;
            startCharge(player, charge, ChargeAttackModule.Input.STANCE);
        }
    }

    /* 长按右键蓄力 */

    /** 这一 tick 原版就要松开右键 (使用中、右键已经松开): 先报客户端算的蓄力时长, 在原版的松开包之前到达服务端 */
    private static void checkRightRelease(Minecraft minecraft, LocalPlayer player) {
        if (minecraft.screen == null && !minecraft.options.keyUse.isDown() && ChargeAttackModule.findUsing(player) != null) {
            ModNetwork.get().sendToServer(new ChargePacket(ChargePacket.Action.RIGHT_RELEASE, SwingPacket.NO_TARGET, player.getTicksUsingItem()));
        }
    }

    /** 本地玩家松开右键 (匠魂在客户端调用): 没蓄满且要求蓄满时动作淡出, 否则挥手并播放松开的动作. 伤害由服务端结算 */
    public static void onRightChargeReleased(Player player, ChargeAttackModule charge, int ticks) {
        if (!(player instanceof LocalPlayer local) || local != Minecraft.getInstance().player) {
            return;
        }
        boolean cancelled = charge.requireFull() && !charge.isFull(local, ticks);
        // 松开那一刻按着潜行时用 sneak_release 那种出手 (例如居合先冲 3 格再斩), 服务端在同一时刻看, 结果一致
        boolean sneak = charge.sneakRelease(local);
        if (!cancelled) {
            lastSwingTick = local.tickCount;
            strikeLocally(local, charge.dealsDamage());
            charge.startRecovery(local, local.getMainHandItem().getItem());
            DashClient.start(local, charge.area(sneak));
        }
        if (SkillAnimations.isAvailable()) {
            if (cancelled) {
                PlayerAnimatorCompat.stopCharge(local);
            } else {
                PlayerAnimatorCompat.playMove(local, releaseMove(local, charge, sneak));
            }
        }
    }

    /** 松开时的一招 (只用来播放动作) */
    public static WeaponMove releaseMove(Player player, ChargeAttackModule charge) {
        return releaseMove(player, charge, false);
    }

    /** 松开时的一招 (只用来播放动作); sneak 为用 sneak_release 那种出手 */
    public static WeaponMove releaseMove(Player player, ChargeAttackModule charge, boolean sneak) {
        return new WeaponMove(charge.releaseAnimation(player, sneak), null, 1);
    }

    /* 使用中攻击 */

    /** 正在举盾、武器配了使用中攻击时, 读走这一 tick 的攻击键点击, 有点击就打一下 */
    private static void checkUsingAttack(Minecraft minecraft, LocalPlayer player) {
        if (minecraft.screen != null || player.isSpectator() || !player.isUsingItem()) {
            return;
        }
        WeaponMoveSet moves = WeaponMoves.get(true, player.getMainHandItem());
        UsingAttackConfig config = moves == null ? null : moves.usingAttack();
        ActionState state = ActionState.get(player);
        if (config == null || state == null || !config.canAttack(player)) {
            return;
        }
        boolean clicked = false;
        while (minecraft.options.keyAttack.consumeClick()) {
            clicked = true;
        }
        // 攻击冷却没满的点击直接丢掉 ("有节奏"地点)
        if (!clicked || player.tickCount == lastSwingTick
            || config.fullCharge() && player.getAttackStrengthScale(0.5f) <= ActionInputs.FULL_CHARGE) {
            return;
        }
        lastSwingTick = player.tickCount;
        int step = state.nextUsingStep(config.moves().size(), player.tickCount, ActionInputs.comboWindow(player, moves));
        ModNetwork.get().sendToServer(new UsingAttackPacket(targetId(minecraft)));
        strikeLocally(player, true);
        if (SkillAnimations.isAvailable()) {
            PlayerAnimatorCompat.playMove(player, config.get(step));
        }
    }

    /* 共用 */

    /**
     * 本地玩家打出了一下由服务端执行的攻击 (蓄力松开、使用中攻击): 挥手 (原版挥手包, 服务端转发给周围玩家),
     * 并像原版攻击一样重置攻击冷却
     * @param resetCooldown 是否重置攻击冷却; 不造成伤害的蓄力 (只拉人) 不重置, 和服务端一致
     */
    private static void strikeLocally(LocalPlayer player, boolean resetCooldown) {
        if (resetCooldown) {
            player.swing(InteractionHand.MAIN_HAND);
            player.resetAttackStrengthTicker();
        } else {
            // 只在本地挥手, 不发原版挥手包: 服务端收到挥手包时 (ServerPlayer#swing) 会重置攻击冷却,
            // 客户端的冷却条却还是满的, 拉过来再打就只有冷却没满的伤害. 周围玩家看到的挥手由服务端转发
            player.swing(InteractionHand.MAIN_HAND, false);
        }
    }

    /** 准星对着的实体, 没有时为 -1 */
    private static int targetId(Minecraft minecraft) {
        return minecraft.hitResult instanceof EntityHitResult hit ? hit.getEntity().getId() : SwingPacket.NO_TARGET;
    }

    /** 这次左键是攻击实体或挥空, 而不是开始挖方块 */
    private static boolean isSwing(Minecraft minecraft) {
        HitResult hit = minecraft.hitResult;
        if (hit == null || minecraft.level == null) {
            return false;
        }
        return switch (hit.getType()) {
            case ENTITY, MISS -> true;
            // 原版对着空气方块左键也按挥空处理
            case BLOCK -> minecraft.level.getBlockState(((BlockHitResult) hit).getBlockPos()).isAir();
        };
    }
}
