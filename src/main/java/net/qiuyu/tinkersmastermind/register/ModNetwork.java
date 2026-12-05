package net.qiuyu.tinkersmastermind.register;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.compat.SkillAnimations;
import net.qiuyu.tinkersmastermind.compat.WeaponAttacks;
import slimeknights.mantle.network.NetworkWrapper;

/** 模组网络通道, 两端必须注册相同的包, 因此在模组构造时无条件注册 */
public final class ModNetwork {
    private static final NetworkWrapper NETWORK = new NetworkWrapper(new ResourceLocation(TinkersMastermind.MOD_ID, "network"));

    private ModNetwork() {}

    public static void register() {
        NETWORK.registerPacket(SkillAnimations.PlayPacket.class, SkillAnimations.PlayPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        NETWORK.registerPacket(WeaponAttacks.AttackPacket.class, WeaponAttacks.AttackPacket::new, NetworkDirection.PLAY_TO_SERVER);
        NETWORK.registerPacket(WeaponAttacks.PlayAttackPacket.class, WeaponAttacks.PlayAttackPacket::new, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static NetworkWrapper get() {
        return NETWORK;
    }
}
