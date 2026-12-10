package net.qiuyu.tinkersmastermind.combat;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;

/**
 * 有盾先举盾: 招式文件 using_attack 里写了 prefer_shield 的武器 (如标枪), 副手拿着盾时右键不触发武器自己的使用
 * (标枪的投掷), 改为举盾, 这样才能边防边盾戳. 副手没有盾时照常投掷.
 * <p>
 * 做法: 取消主手的右键使用事件并返回 PASS, 原版接着尝试副手, 副手的盾就举起来了. 两端都会触发这个事件, 两端都要处理.
 * 只拦"对着空气右键使用物品"这一步; 对着方块、实体的右键交互不受影响.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ShieldPriority {
    private ShieldPriority() {}

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Player player = event.getEntity();
        WeaponMoveSet moves = WeaponMoves.get(player, event.getItemStack());
        UsingAttackConfig config = moves == null ? null : moves.usingAttack();
        if (config != null && config.preferShield() && ActionInputs.isShield(player.getOffhandItem())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.PASS);
        }
    }
}
