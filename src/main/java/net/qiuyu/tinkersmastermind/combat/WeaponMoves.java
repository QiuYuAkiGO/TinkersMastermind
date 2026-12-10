package net.qiuyu.tinkersmastermind.combat;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.register.ModNetwork;
import org.slf4j.Logger;
import slimeknights.mantle.network.packet.IThreadsafePacket;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * 武器招式表: 服务端从数据包的 {@code weapon_moves} 目录读取 (格式见 {@link WeaponMoveSet}),
 * 玩家登录和 /reload 时同步给客户端, 两端用同一份数据判断招式, 客户端据此立即播放动作.
 * 服务端和客户端各存一份, 单人游戏时也互不干扰.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WeaponMoves {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String FOLDER = "weapon_moves";

    /** 服务端: 物品 id -> 招式 */
    private static volatile Map<ResourceLocation, WeaponMoveSet> serverMoves = Map.of();
    /** 服务端: 物品 id -> 招式文件原文, 同步给客户端 */
    private static volatile Map<ResourceLocation, String> serverJson = Map.of();
    /** 客户端: 服务端同步过来的招式 */
    private static volatile Map<ResourceLocation, WeaponMoveSet> clientMoves = Map.of();

    private WeaponMoves() {}

    /** 武器的招式, 没有招式文件时返回 null (保持原版挥手) */
    @Nullable
    public static WeaponMoveSet get(boolean clientSide, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        return (clientSide ? clientMoves : serverMoves).get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** 按玩家所在的一端取武器的招式 */
    @Nullable
    public static WeaponMoveSet get(Player player, ItemStack stack) {
        return get(player.level().isClientSide, stack);
    }

    /** 客户端断开连接时清空同步来的招式 */
    public static void clearClient() {
        clientMoves = Map.of();
    }

    @SubscribeEvent
    public static void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(new Loader());
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        SyncPacket packet = new SyncPacket(serverJson);
        if (event.getPlayer() != null) {
            ModNetwork.get().sendTo(packet, event.getPlayer());
        } else {
            ModNetwork.get().send(PacketDistributor.ALL.noArg(), packet);
        }
    }

    /** 解析一批招式文件, 出错的文件记日志后跳过 */
    private static Map<ResourceLocation, WeaponMoveSet> parse(Map<ResourceLocation, JsonElement> jsons) {
        Map<ResourceLocation, WeaponMoveSet> moves = new HashMap<>();
        jsons.forEach((id, json) -> {
            try {
                moves.put(id, WeaponMoveSet.fromJson(GsonHelper.convertToJsonObject(json, "weapon moves")));
            } catch (RuntimeException e) {
                LOGGER.error("Failed to load weapon moves {}", id, e);
            }
        });
        return Map.copyOf(moves);
    }

    private static class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(new Gson(), FOLDER);
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> jsons, ResourceManager resourceManager, ProfilerFiller profiler) {
            Map<ResourceLocation, WeaponMoveSet> moves = parse(jsons);
            Map<ResourceLocation, String> raw = new HashMap<>();
            for (ResourceLocation id : moves.keySet()) {
                raw.put(id, jsons.get(id).toString());
            }
            serverMoves = moves;
            serverJson = Map.copyOf(raw);
            LOGGER.info("Loaded weapon moves for {} items", moves.size());
        }
    }

    /** 服务端 -> 客户端: 全部招式文件原文, 客户端用同样的方式解析 */
    public record SyncPacket(Map<ResourceLocation, String> json) implements IThreadsafePacket {
        public SyncPacket(FriendlyByteBuf buffer) {
            this(buffer.readMap(FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readUtf));
        }

        @Override
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeMap(json, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeUtf);
        }

        @Override
        public void handleThreadsafe(NetworkEvent.Context context) {
            Map<ResourceLocation, JsonElement> jsons = new HashMap<>();
            json.forEach((id, text) -> jsons.put(id, JsonParser.parseString(text)));
            clientMoves = parse(jsons);
        }
    }
}
