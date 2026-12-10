package net.qiuyu.tinkersmastermind.combat.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.qiuyu.tinkersmastermind.combat.ActionDispatcher;
import net.qiuyu.tinkersmastermind.combat.InputType;
import slimeknights.mantle.network.packet.IThreadsafePacket;

/**
 * 客户端 -> 服务端: 本地玩家用配了招式的武器出了一招.
 * 在原版的攻击包和挥手包之前发出, 服务端按顺序处理, 收到原版攻击时已经知道这一下是哪一招.
 * @param input    客户端判定的输入, 服务端会复核
 * @param step     客户端预测的连段第几下, 服务端会复核
 * @param targetId 客户端准星对着的实体, 挥空时为 -1
 */
public record SwingPacket(InputType input, int step, int targetId) implements IThreadsafePacket {
    public static final int NO_TARGET = -1;

    public SwingPacket(FriendlyByteBuf buffer) {
        this(buffer.readEnum(InputType.class), buffer.readVarInt(), buffer.readVarInt());
    }

    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeEnum(input);
        buffer.writeVarInt(step);
        buffer.writeVarInt(targetId);
    }

    @Override
    public void handleThreadsafe(NetworkEvent.Context context) {
        ServerPlayer sender = context.getSender();
        if (sender != null) {
            ActionDispatcher.handleSwing(sender, this);
        }
    }
}
