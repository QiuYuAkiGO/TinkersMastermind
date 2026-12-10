package net.qiuyu.tinkersmastermind.combat.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;
import net.qiuyu.tinkersmastermind.client.ShieldGuardOverlay;
import slimeknights.mantle.network.packet.IThreadsafePacket;

/**
 * 服务端 -> 玩家自己: 盾值变了 (挨打、破盾、恢复满、换了盾). 之后客户端按 regen 自己涨, 用来画盾值条
 * @param value  现在的盾值
 * @param max    盾值上限
 * @param regen  每秒恢复多少
 * @param broken 是否在破盾中 (冷却结束前不恢复)
 */
public record ShieldGuardPacket(float value, float max, float regen, boolean broken) implements IThreadsafePacket {
    public ShieldGuardPacket(FriendlyByteBuf buffer) {
        this(buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readBoolean());
    }

    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeFloat(value);
        buffer.writeFloat(max);
        buffer.writeFloat(regen);
        buffer.writeBoolean(broken);
    }

    @Override
    public void handleThreadsafe(NetworkEvent.Context context) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ShieldGuardOverlay.apply(this);
        }
    }
}
