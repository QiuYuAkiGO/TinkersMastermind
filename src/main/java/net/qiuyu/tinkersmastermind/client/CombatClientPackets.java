package net.qiuyu.tinkersmastermind.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.qiuyu.tinkersmastermind.combat.ActionState;
import net.qiuyu.tinkersmastermind.combat.network.ActionAnimPacket;
import net.qiuyu.tinkersmastermind.combat.network.ActionSyncPacket;
import net.qiuyu.tinkersmastermind.compat.PlayerAnimatorCompat;
import net.qiuyu.tinkersmastermind.compat.SkillAnimations;

/** 客户端处理动作相关的包, 单独放一个类, 服务端不会加载 */
public final class CombatClientPackets {
    private CombatClientPackets() {}

    public static void applySync(ActionSyncPacket packet) {
        LocalPlayer player = Minecraft.getInstance().player;
        ActionState state = player == null ? null : ActionState.get(player);
        if (state != null) {
            state.sync(packet.input(), packet.step(), player.tickCount + packet.remaining());
        }
    }

    /** 某个玩家蓄力或使用中攻击: 播放动作; 是本地玩家的蓄力被服务端取消时, 本地也停下 */
    public static void handleAction(ActionAnimPacket packet) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && packet.entityId() == player.getId() && packet.kind() == ActionAnimPacket.Kind.CHARGE_CANCEL) {
            ActionInputClient.onChargeCancelledByServer();
            return;
        }
        // 只有装了 playerAnimator 的客户端才会加载 PlayerAnimatorCompat
        if (SkillAnimations.isAvailable()) {
            PlayerAnimatorCompat.playAction(packet.entityId(), packet.kind(), packet.step());
        }
    }
}
