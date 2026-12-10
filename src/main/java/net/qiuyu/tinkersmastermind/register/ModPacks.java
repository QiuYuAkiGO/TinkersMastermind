package net.qiuyu.tinkersmastermind.register;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.resource.PathPackResources;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import org.slf4j.Logger;

import java.nio.file.Path;

/**
 * 模组自带的内置数据包 ({@code builtin/<名字>}), 和模组本身的数据 (数据包 {@code mod:tinkersmastermind}) 分开.
 * <p>
 * 覆盖其他模组的数据文件时要排在它们后面才生效, 但存档会记住数据包的顺序: 已有的存档按记下的顺序加载,
 * 后装的模组排在后面, 模组之间谁先谁后不固定. 新出现的数据包会加到最后 (优先级最高), 所以把覆盖的文件单独成包,
 * 在已有存档里第一次加载时就排在所有已装模组之后, 新存档里也排在模组的数据之后. 可以用 {@code /datapack disable} 关掉.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModPacks {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** 给匠魂和武士刀的武器加上自带的动作词条 (蓄力攻击、连段分支): 覆盖它们的工具定义, 在特性 (traits) 末尾加上词条 */
    public static final String TOOL_TRAITS = "tool_traits";

    private ModPacks() {}

    @SubscribeEvent
    public static void addPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.SERVER_DATA) {
            addBuiltinPack(event, TOOL_TRAITS);
        }
    }

    /** 加一个内置数据包, 数据包 id 为 {@code tinkersmastermind:<名字>}, 名字的翻译键为 {@code pack.tinkersmastermind.<名字>} */
    private static void addBuiltinPack(AddPackFindersEvent event, String name) {
        Path path = ModList.get().getModFileById(TinkersMastermind.MOD_ID).getFile().findResource("builtin", name);
        Pack pack = Pack.readMetaAndCreate(TinkersMastermind.MOD_ID + ":" + name,
            Component.translatable("pack." + TinkersMastermind.MOD_ID + "." + name), false,
            id -> new PathPackResources(id, true, path), PackType.SERVER_DATA, Pack.Position.TOP, PackSource.BUILT_IN);
        if (pack == null) {
            LOGGER.error("Failed to load the built-in data pack {} from {}", name, path);
            return;
        }
        event.addRepositorySource(consumer -> consumer.accept(pack));
    }
}
