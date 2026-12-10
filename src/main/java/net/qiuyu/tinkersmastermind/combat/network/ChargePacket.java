package net.qiuyu.tinkersmastermind.combat.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.qiuyu.tinkersmastermind.combat.ActionDispatcher;
import slimeknights.mantle.network.packet.IThreadsafePacket;

/**
 * 客户端 -> 服务端: 本地玩家长按左键蓄力的状态变化. 服务端自己也计时, 客户端报的蓄力时长和它相差不大时才采用.
 * @param action   开始 (按下攻击键时)、松开或取消
 * @param targetId 松开时准星对着的实体, 其他情况和没对着实体时为 -1
 * @param ticks    松开时客户端算的蓄力时长 (从按下算起), 其他情况为 0
 */
public record ChargePacket(Action action, int targetId, int ticks) implements IThreadsafePacket {
    /**
     * START / RELEASE / CANCEL 为长按左键的开始、松开、取消. RIGHT_RELEASE 为长按右键: 这一 tick 原版就要松开右键,
     * 先报客户端算的蓄力时长, 在原版的松开包之前到达
     */
    public enum Action { START, RELEASE, CANCEL, RIGHT_RELEASE }

    public ChargePacket(FriendlyByteBuf buffer) {
        this(buffer.readEnum(Action.class), buffer.readVarInt(), buffer.readVarInt());
    }

    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeEnum(action);
        buffer.writeVarInt(targetId);
        buffer.writeVarInt(ticks);
    }

    @Override
    public void handleThreadsafe(NetworkEvent.Context context) {
        ServerPlayer sender = context.getSender();
        if (sender != null) {
            ActionDispatcher.handleCharge(sender, this);
        }
    }
}
