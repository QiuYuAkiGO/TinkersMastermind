package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.qiuyu.tinkersmastermind.particle.SlashArcOptions;

/**
 * 蓄力范围攻击松开时的剑风和刀光 (粒子 {@code tinkersmastermind:slash_arc}, 每道一个粒子, 是一整道弧). 服务端发给附近的玩家, 包括自己.
 * <ul>
 *   <li>剑风: 总是有, 宽的一道风纹, 外沿就是范围的边 (向前 reach 格、左右 side 格), 前沿跟着挥砍扫过去, 扫过的地方边淡出边向外扩.</li>
 *   <li>刀光: {@link ChargeArea#bladeTrail()} 时才有, 窄的一道亮线, 半径是刀尖离身体的距离, 和剑风同时扫.</li>
 * </ul>
 * 角度和时间照着松开的动作定 (0° 为面朝的方向, 正为向左), 换了松开的动作要跟着改:
 * <ul>
 *   <li>只打前方: 居合的 {@code iai_slash}, 第 0 tick 刀在左后方 (约 +95°), 第 3 tick 扫到右边 (约 −85°), 先慢后快.
 *       范围的 angle 不是 180 时按比例放宽: 从 +angle/2 扫到 −angle/2, 每 60° 一 tick (潜行松开的居合 {@code iai_dash_slash} 是 240°, 4 tick).</li>
 *   <li>转一圈: {@code spin_full}, 第 0 tick 斧头在右后方 (约 −100°), 第 2~10 tick 整个人向左转一圈, 第 11 tick 收在左边 (约 +90°),
 *       一共约 540°, 两头慢中间快.</li>
 * </ul>
 */
final class SlashEffects {
    private SlashEffects() {}

    /** 刀光的半径 (格): 手离身体中线约 0.6 格, 大号武器的刃约 1.5 格 */
    private static final float BLADE_REACH = 2.1f;
    private static final int WIND_COLOR = 0xF0F6FF;
    private static final int TRAIL_COLOR = 0xDDF3FF;

    /** 一道弧的扫法: 起点、扫过的角度、用多少 tick、缓动 */
    private record Swing(float start, float sweep, int ticks, int easing) {}

    private static final Swing SPIN = new Swing(-100, 540, 11, SlashArcOptions.EASE_IN_OUT);

    /** 只打前方时的扫法: 从左边 +angle/2 扫到右边 −angle/2 (刀光起点再往左后 5°), 180° 用 3 tick, 每多 60° 多 1 tick */
    private static Swing front(ChargeArea area, boolean trail) {
        float angle = area.angle();
        return new Swing(angle / 2 + (trail ? 5 : 0), -angle, Math.max(1, Math.round(angle / 60)), SlashArcOptions.EASE_IN);
    }

    /** 松开时画剑风 (和刀光), 按玩家现在的朝向 */
    static void play(ServerPlayer player, ChargeArea area) {
        play(player, area, player.getYRot());
    }

    /** 松开时画剑风 (和刀光), 在玩家现在的位置、按给的朝向 (度) 摆 (先冲刺再打的: 松开时的朝向) */
    static void play(ServerPlayer player, ChargeArea area, float yaw) {
        Swing wind = area.around() ? SPIN : front(area, false);
        // 剑风比刀光低一点, 像从刀上落下去的风
        send(player, 0.55, new SlashArcOptions(SlashArcOptions.WIND, yaw, area.reach(), area.side(), 0.45f,
            wind.start(), wind.sweep(), wind.ticks(), area.around() ? 5 : 6, wind.easing(), WIND_COLOR, 0.6f));
        if (area.bladeTrail()) {
            Swing trail = area.around() ? SPIN : front(area, true);
            send(player, 0.7, new SlashArcOptions(SlashArcOptions.TRAIL, yaw, BLADE_REACH, BLADE_REACH, 0.4f,
                trail.start(), trail.sweep(), trail.ticks(), 4, trail.easing(), TRAIL_COLOR, 0.95f));
        }
    }

    /**
     * @param height 弧的高度, 按玩家身高的比例 (潜行时跟着变矮)
     */
    private static void send(ServerPlayer player, double height, SlashArcOptions options) {
        ServerLevel level = player.serverLevel();
        level.sendParticles(options, player.getX(), player.getY() + player.getBbHeight() * height, player.getZ(), 1, 0, 0, 0, 0);
    }
}
