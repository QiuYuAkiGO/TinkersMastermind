package net.qiuyu.tinkersmastermind.combat.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.qiuyu.tinkersmastermind.combat.ActionDispatcher;
import slimeknights.mantle.network.packet.IThreadsafePacket;

/**
 * 客户端 -> 服务端: 本地玩家在使用物品 (举盾) 期间按了左键. 原版客户端这时会吞掉攻击键, 所以由本模组抢先读走点击后发出.
 * @param targetId 准星对着的实体, 挥空时为 -1
 */
public record UsingAttackPacket(int targetId) implements IThreadsafePacket {
    public UsingAttackPacket(FriendlyByteBuf buffer) {
        this(buffer.readVarInt());
    }

    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(targetId);
    }

    @Override
    public void handleThreadsafe(NetworkEvent.Context context) {
        ServerPlayer sender = context.getSender();
        if (sender != null) {
            ActionDispatcher.handleUsingAttack(sender, this);
        }
    }
}
