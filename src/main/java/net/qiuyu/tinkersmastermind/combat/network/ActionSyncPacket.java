package net.qiuyu.tinkersmastermind.combat.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;
import net.qiuyu.tinkersmastermind.client.CombatClientPackets;
import net.qiuyu.tinkersmastermind.combat.InputType;
import slimeknights.mantle.network.packet.IThreadsafePacket;

/**
 * 服务端 -> 出招者: 客户端预测的输入或连段步和服务端不一致, 按服务端的改正, 下一招就对上了
 * @param remaining 连段窗口还剩多少 tick
 */
public record ActionSyncPacket(InputType input, int step, int remaining) implements IThreadsafePacket {
    public ActionSyncPacket(FriendlyByteBuf buffer) {
        this(buffer.readEnum(InputType.class), buffer.readVarInt(), buffer.readVarInt());
    }

    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeEnum(input);
        buffer.writeVarInt(step);
        buffer.writeVarInt(remaining);
    }

    @Override
    public void handleThreadsafe(NetworkEvent.Context context) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            CombatClientPackets.applySync(this);
        }
    }
}
