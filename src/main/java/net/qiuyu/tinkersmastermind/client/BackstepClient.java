package net.qiuyu.tinkersmastermind.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.BackstepModule;
import net.qiuyu.tinkersmastermind.combat.Stagger;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * 后撤步的客户端部分 ({@link BackstepModule}): 记本地玩家的次数和冷却, 检查 "潜行时按跳跃", 给本地玩家加往后的速度.
 * 次数和冷却按模块分开记 (匕首和短弓各算各的; 数值相同的模块算同一个, 所以换一把同样的匕首不会重置), 主手武器的状态画在蓄力条的位置, 见 {@link #barProgress}.
 * 玩家的移动由客户端决定, 服务端跟着同步位置, 所以不用发包.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class BackstepClient {
    /** 每种后撤步的次数和冷却 */
    private static final Map<BackstepModule, State> STATES = new HashMap<>();
    /** 上一 tick 跳跃键是否按着, 用来认出 "刚按下" */
    private static boolean jumpWasDown;

    /** 一种后撤步的状态 */
    private static final class State {
        /** 这一轮已经用了几次 */
        int used;
        /** 上次后撤的游戏时间 */
        long lastTime = Long.MIN_VALUE / 2;
    }

    /**
     * 蓄力条位置要画的后撤步状态
     * @param progress 条的长度 (0~1)
     * @param cooling  是否在等冷却 (次数用完): 是的话条从空涨到满; 否则是剩余次数, 用了几次就短几格
     */
    public record Bar(float progress, boolean cooling) {}

    private BackstepClient() {}

    /**
     * 能用就后撤: 在地上、没在踉跄、次数没用完、离上次够久. 往身体朝向的反方向加水平速度
     * @param jumping 是不是跟着原版跳跃 (潜行跳跃): 是的话竖直速度由原版跳跃给, 这里只按它算水平速度; 否则用模块的 lift 小跳一下
     * @return 是否后撤了
     */
    public static boolean tryStep(Player player, BackstepModule module, boolean jumping) {
        if (!player.onGround() || player.isPassenger() || player.isInWater() || player.getAbilities().flying || Stagger.isStaggered(player)) {
            return false;
        }
        State state = STATES.computeIfAbsent(module, m -> new State());
        long now = player.level().getGameTime();
        long since = now - state.lastTime;
        if (since < module.interval()) {
            return false;
        }
        if (since >= module.cooldown()) {
            state.used = 0;
        }
        if (state.used >= module.charges()) {
            return false;
        }
        state.used++;
        state.lastTime = now;
        double vertical = jumping ? jumpSpeed(player) : module.lift();
        double speed = module.horizontalSpeed(vertical);
        // 面朝方向为 (-sin, cos), 往后为 (sin, -cos)
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(Mth.sin(yaw) * speed, jumping ? motion.y : vertical, -Mth.cos(yaw) * speed);
        player.hasImpulse = true;
        player.playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 0.6f, 1.4f);
        return true;
    }

    /**
     * 主手武器的后撤步状态, 用完次数时是冷却进度, 用了几次但没用完时是剩余次数; 重新计数后 (或没用过、主手武器没有后撤步) 为 null, 不画
     */
    @Nullable
    public static Bar barProgress(Player player, float partialTick) {
        BackstepModule module = BackstepModule.find(player.getMainHandItem(), BackstepModule.Input.USE);
        if (module == null) {
            module = BackstepModule.find(player.getMainHandItem(), BackstepModule.Input.SNEAK_JUMP);
        }
        State state = module == null ? null : STATES.get(module);
        if (state == null || module.cooldown() <= 0) {
            return null;
        }
        float since = player.level().getGameTime() - state.lastTime + partialTick;
        if (since >= module.cooldown() || state.used <= 0) {
            return null;
        }
        if (state.used >= module.charges()) {
            return new Bar(since / module.cooldown(), true);
        }
        return new Bar((module.charges() - state.used) / (float) module.charges(), false);
    }

    /** 原版跳跃的竖直初速度, 算上跳跃提升 */
    private static double jumpSpeed(Player player) {
        double speed = BackstepModule.JUMP_SPEED;
        if (player.hasEffect(MobEffects.JUMP)) {
            speed += 0.1 * (player.getEffect(MobEffects.JUMP).getAmplifier() + 1);
        }
        return speed;
    }

    /** 潜行时刚按下跳跃: 在原版处理跳跃之前加上往后的速度 (原版跳跃只改竖直速度) */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean down = minecraft.options.keyJump.isDown();
        boolean pressed = down && !jumpWasDown;
        jumpWasDown = down;
        if (!pressed || player == null || minecraft.screen != null || player.isSpectator() || !player.isShiftKeyDown()) {
            return;
        }
        BackstepModule module = BackstepModule.find(player.getMainHandItem(), BackstepModule.Input.SNEAK_JUMP);
        if (module != null) {
            tryStep(player, module, true);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        STATES.clear();
        jumpWasDown = false;
    }
}
