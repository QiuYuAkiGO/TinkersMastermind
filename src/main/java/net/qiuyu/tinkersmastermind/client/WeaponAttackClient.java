package net.qiuyu.tinkersmastermind.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.compat.PlayerAnimatorCompat;
import net.qiuyu.tinkersmastermind.compat.SkillAnimations;
import net.qiuyu.tinkersmastermind.compat.WeaponAttacks;

/**
 * 本地玩家按下攻击键时判断攻击类型, 立即播放武器动作 (没有网络延迟), 并发给服务端转发给周围玩家.
 * 没装 playerAnimator 时自己看不到动作, 但仍然发包, 让装了的玩家能看到.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class WeaponAttackClient {
    private WeaponAttackClient() {}

    /** 最低优先级: 其他模组取消了这次攻击时不会收到 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClickInput(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || !isSwing(minecraft) || WeaponAttacks.get(player.getMainHandItem()) == null) {
            return;
        }
        // 此时攻击冷却还没有重置
        WeaponAttacks.AttackType type = WeaponAttacks.classify(player);
        WeaponAttacks.sendAttack(type);
        if (SkillAnimations.isAvailable()) {
            PlayerAnimatorCompat.attack(player, type);
        }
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
