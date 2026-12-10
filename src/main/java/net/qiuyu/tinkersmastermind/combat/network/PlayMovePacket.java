package net.qiuyu.tinkersmastermind.combat.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;
import net.qiuyu.tinkersmastermind.combat.WeaponMove;
import net.qiuyu.tinkersmastermind.compat.PlayerAnimatorCompat;
import net.qiuyu.tinkersmastermind.compat.SkillAnimations;
import slimeknights.mantle.network.packet.IThreadsafePacket;

/** 服务端 -> 周围的客户端: 某个玩家出了一招 (出招者自己已经播放过, 不发给他) */
public record PlayMovePacket(int entityId, WeaponMove move) implements IThreadsafePacket {
    public PlayMovePacket(FriendlyByteBuf buffer) {
        this(buffer.readVarInt(), WeaponMove.read(buffer));
    }

    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(entityId);
        move.write(buffer);
    }

    @Override
    public void handleThreadsafe(NetworkEvent.Context context) {
        // 只有装了 playerAnimator 的客户端才会加载 PlayerAnimatorCompat
        if (FMLEnvironment.dist == Dist.CLIENT && SkillAnimations.isAvailable()) {
            PlayerAnimatorCompat.playMove(entityId, move);
        }
    }
}
