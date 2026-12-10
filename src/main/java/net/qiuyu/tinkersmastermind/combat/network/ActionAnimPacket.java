package net.qiuyu.tinkersmastermind.combat.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;
import net.qiuyu.tinkersmastermind.client.CombatClientPackets;
import slimeknights.mantle.network.packet.IThreadsafePacket;

/**
 * 服务端 -> 客户端: 某个玩家的蓄力或使用中攻击, 让周围的玩家播放对应的动作 (按这个玩家手里的武器查动作).
 * 出招者自己已经播放过, 一般不发给他; 例外是服务端拒绝或取消了他的蓄力, 这时发 {@link Kind#CHARGE_CANCEL} 给他本人, 让客户端也停下.
 * @param entityId 玩家的实体 id
 * @param kind     发生了什么
 * @param step     使用中攻击的连段第几下; 蓄力时为蓄力输入 ({@link net.qiuyu.tinkersmastermind.combat.ChargeAttackModule.Input}) 的序号
 */
public record ActionAnimPacket(int entityId, Kind kind, int step) implements IThreadsafePacket {
    /** 序号会发给客户端, 只能往后加. CHARGE_RELEASE_SNEAK: 松开那一刻按着潜行, 用蓄力攻击的 sneak_release 那种出手 */
    public enum Kind { CHARGE_START, CHARGE_RELEASE, CHARGE_CANCEL, USING_ATTACK, CHARGE_RELEASE_SNEAK }

    public ActionAnimPacket(FriendlyByteBuf buffer) {
        this(buffer.readVarInt(), buffer.readEnum(Kind.class), buffer.readVarInt());
    }

    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(entityId);
        buffer.writeEnum(kind);
        buffer.writeVarInt(step);
    }

    @Override
    public void handleThreadsafe(NetworkEvent.Context context) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            CombatClientPackets.handleAction(this);
        }
    }
}
