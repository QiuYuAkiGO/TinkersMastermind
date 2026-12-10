package net.qiuyu.tinkersmastermind.register;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.NetworkDirection;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.compat.SkillAnimations;
import net.qiuyu.tinkersmastermind.combat.WeaponMoves;
import net.qiuyu.tinkersmastermind.combat.network.ActionAnimPacket;
import net.qiuyu.tinkersmastermind.combat.network.ActionSyncPacket;
import net.qiuyu.tinkersmastermind.combat.network.ChargePacket;
import net.qiuyu.tinkersmastermind.combat.network.PlayMovePacket;
import net.qiuyu.tinkersmastermind.combat.network.ShieldGuardPacket;
import net.qiuyu.tinkersmastermind.combat.network.SwingPacket;
import net.qiuyu.tinkersmastermind.combat.network.UsingAttackPacket;
import slimeknights.mantle.network.NetworkWrapper;

/** 模组网络通道, 两端必须注册相同的包, 因此在模组构造时无条件注册 */
public final class ModNetwork {
    /**
     * 网络协议版本, 就是模组版本 (gradle.properties 的 mod_version, 打包时写进 jar 的清单).
     * 进服务器时 Forge 会比对两端每个通道的版本, 本模组的通道版本不同就拒绝连接: 客户端和服务端的模组版本必须完全一样.
     * 0.1.0 之前的版本没写协议版本 (Mantle 默认的 "1"), 也进不了新版本的服务器, 新版本也进不了旧服务器.
     * 没装本模组的客户端照旧进不了 (两端都要求通道存在).
     */
    public static final String PROTOCOL_VERSION = ModList.get().getModContainerById(TinkersMastermind.MOD_ID)
        .map(container -> container.getModInfo().getVersion().toString())
        .orElseThrow(() -> new IllegalStateException(TinkersMastermind.MOD_ID + " is not in the mod list"));
    private static final NetworkWrapper NETWORK = new NetworkWrapper(new ResourceLocation(TinkersMastermind.MOD_ID, "network"), PROTOCOL_VERSION);

    private ModNetwork() {}

    public static void register() {
        NETWORK.registerPacket(SkillAnimations.PlayPacket.class, SkillAnimations.PlayPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        NETWORK.registerPacket(WeaponMoves.SyncPacket.class, WeaponMoves.SyncPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        NETWORK.registerPacket(SwingPacket.class, SwingPacket::new, NetworkDirection.PLAY_TO_SERVER);
        NETWORK.registerPacket(PlayMovePacket.class, PlayMovePacket::new, NetworkDirection.PLAY_TO_CLIENT);
        NETWORK.registerPacket(ActionSyncPacket.class, ActionSyncPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        NETWORK.registerPacket(ChargePacket.class, ChargePacket::new, NetworkDirection.PLAY_TO_SERVER);
        NETWORK.registerPacket(UsingAttackPacket.class, UsingAttackPacket::new, NetworkDirection.PLAY_TO_SERVER);
        NETWORK.registerPacket(ActionAnimPacket.class, ActionAnimPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        NETWORK.registerPacket(ShieldGuardPacket.class, ShieldGuardPacket::new, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static NetworkWrapper get() {
        return NETWORK;
    }
}
