package net.qiuyu.tinkersmastermind.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.AreaTargets;
import net.qiuyu.tinkersmastermind.combat.ChargeArea;

import javax.annotation.Nullable;

/**
 * 蓄力范围攻击的冲刺 ({@link ChargeArea#dash()}, 例如潜行松开的居合先冲 3 格再斩): 本地玩家松开时开始, 之后 {@link ChargeArea#DASH_TICKS} 个
 * 玩家 tick 每 tick 开头把水平速度设成 "距离 / tick 数" (方向是松开时的朝向), 再下一 tick 把水平速度清零, 一共正好冲出那么远 (方块照常挡住).
 * 冲刺期间不吃移动按键 (不会多走), 跳跃照常. 路线上有敌人时冲到它跟前就停, 见 {@link AreaTargets#dashDistance}.
 * 玩家的移动由客户端决定, 服务端跟着同步位置, 冲完以后在玩家那时的位置打 (见 combat.ActionDispatcher), 所以不用发包.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class DashClient {
    /** 还要设速度的 tick 数 */
    private static int movesLeft;
    /** 冲完以后还要把水平速度清零 */
    private static boolean stopPending;
    /** 每 tick 的水平速度 */
    private static Vec3 velocity = Vec3.ZERO;

    private DashClient() {}

    /** 本地玩家松开了蓄力攻击: 范围配了冲刺就开始冲. 骑乘、在水里、飞行时不冲 */
    public static void start(LocalPlayer player, @Nullable ChargeArea area) {
        if (area == null || area.dash() <= 0 || player.isPassenger() || player.isInWater() || player.getAbilities().flying) {
            return;
        }
        Vec3 facing = AreaTargets.facing(player);
        double distance = AreaTargets.dashDistance(player, facing, area.dash());
        if (distance < 0.05) {
            return;
        }
        velocity = facing.scale(distance / ChargeArea.DASH_TICKS);
        movesLeft = ChargeArea.DASH_TICKS;
        stopPending = true;
    }

    /** 玩家 tick 开头 (在移动之前) 设速度 */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.START || event.side != LogicalSide.CLIENT || !(event.player instanceof LocalPlayer player)
            || player != Minecraft.getInstance().player || (movesLeft <= 0 && !stopPending)) {
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        if (movesLeft > 0) {
            movesLeft--;
            player.setDeltaMovement(velocity.x, motion.y, velocity.z);
        } else {
            stopPending = false;
            player.setDeltaMovement(0, motion.y, 0);
        }
    }

    /**
     * 冲刺期间不吃前后左右的移动按键, 冲出去的距离不会因为按着 W 变长. 这个事件在 tick 开头之后, 最后一次设速度的那个 tick movesLeft 已经是 0,
     * 所以看 stopPending (清零那一 tick 的开头才清掉)
     */
    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (stopPending && event.getEntity() == Minecraft.getInstance().player) {
            event.getInput().forwardImpulse = 0;
            event.getInput().leftImpulse = 0;
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        movesLeft = 0;
        stopPending = false;
    }
}
