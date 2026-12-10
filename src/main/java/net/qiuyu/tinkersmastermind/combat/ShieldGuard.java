package net.qiuyu.tinkersmastermind.combat;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.ActionState.ActiveHit;
import net.qiuyu.tinkersmastermind.combat.network.ShieldGuardPacket;
import net.qiuyu.tinkersmastermind.register.ModNetwork;
import org.slf4j.Logger;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 盾值 (原版盾、匠魂的盾和其他能格挡的东西都一样):
 * <ul>
 *   <li>每面盾有盾值上限, 随时间恢复 (默认上限 25、每秒 1 点, 按物品在数据包 {@code shield_values} 目录里改, 见 {@link Stats}).</li>
 *   <li>只有写了破盾等级 ({@link ShieldBreak}) 的招式会扣盾值: 挡下的伤害 (算上出招者这一招的伤害倍率) 乘这一招的破盾倍率.
 *       正常破盾的招式不看盾值, 直接破盾. 没写破盾的招式、怪物、箭、爆炸等其他伤害都不扣.</li>
 *   <li>盾值扣到 0 或更少时破盾, 和原版斧头破盾一样: 盾冷却 5 秒并放下. 破盾后不恢复, 冷却结束时一下恢复满.</li>
 *   <li>蓄力攻击的长冷却、碎盾者、拿斧头的怪物 (原版 25% 概率) 等别的原因让盾冷却了, 也按破盾算 (盾值清零, 冷却结束时恢复满).
 *       原版斧头和匠魂的手斧、板斧一样, 不再必定破盾 (见 AxeItemMixin), 按招式的破盾等级.</li>
 * </ul>
 * 盾值记在玩家身上 (只有一份), 上限和恢复速度按现在拿着的盾算: 换成上限更低的盾时盾值也压到上限; 破盾期间换另一面盾, 盾值还是 0,
 * 挨一下就会破. 盾值同步给自己的客户端, 用来画盾值条 ({@code ShieldGuardOverlay}).
 * <p>
 * 扣盾值在格挡事件里, 破盾放到这个 tick 末尾: 在格挡事件里直接放下盾, 原版接下来就扣不到盾的耐久, 还会给空手加冷却.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ShieldGuard {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String FOLDER = "shield_values";
    /** 没有写盾值文件的盾的上限 */
    public static final float DEFAULT_MAX = 25;
    /** 没有写盾值文件的盾每秒恢复多少 */
    public static final float DEFAULT_REGEN = 1;
    /** 破盾后盾冷却多久 (tick), 同原版斧头 */
    public static final int BREAK_COOLDOWN = 100;
    /** 客户端按上次同步的值自己恢复, 和服务端相差超过这么多才再同步 */
    private static final float SYNC_EPSILON = 0.01f;

    private static final TinkerDataCapability.ComputableDataKey<State> KEY =
        TinkerDataCapability.ComputableDataKey.of(new ResourceLocation(TinkersMastermind.MOD_ID, "shield_guard"), State::new);

    /**
     * 一面盾的盾值数值, 文件放在 {@code data/<物品命名空间>/shield_values/<物品路径>.json}, 例如
     * {@code data/tconstruct/shield_values/travelers_shield.json}:
     * <pre>{"max": 15, "regen": 1}</pre>
     * @param max   盾值上限, 必填, 大于 0
     * @param regen 每秒恢复多少, 可选, 默认 1
     */
    public record Stats(float max, float regen) {
        public static final Stats DEFAULT = new Stats(DEFAULT_MAX, DEFAULT_REGEN);
    }

    /** 服务端: 物品 id -> 盾值数值 */
    private static volatile Map<ResourceLocation, Stats> stats = Map.of();
    /** 服务端: 这个 tick 挡下伤害后要破盾的玩家, tick 末尾处理 */
    private static final List<ServerPlayer> PENDING = new ArrayList<>();

    /** 服务端: 一个玩家的盾值 */
    private static final class State {
        /** 现在的盾值; 第一次用到前为 NaN, 那时按上限算 */
        float value = Float.NaN;
        /** 上限和每秒恢复, 按最近拿着的盾 */
        float max = DEFAULT_MAX;
        float regen = DEFAULT_REGEN;
        /** 破盾中: 冷却中的那面盾, 它的冷却结束时盾值恢复满; 没破盾时为 null */
        @Nullable
        Item brokenItem;
        /** 这个 tick 挡下伤害后盾值扣完了, tick 末尾让这面盾破掉; 没有时为 null */
        @Nullable
        Item pendingBreak;
        /** 上次同步给客户端的值, 客户端在这之后按恢复速度自己涨 */
        float syncedValue = Float.NaN;
        float syncedMax;
        float syncedRegen;
        boolean syncedBroken;
        int syncedTick;
    }

    private ShieldGuard() {}

    @Nullable
    private static State state(Player player) {
        TinkerDataCapability.Holder data = TinkerDataCapability.getData(player);
        return data == null ? null : data.computeIfAbsent(KEY);
    }

    /** 盾的盾值数值, 没写文件的用默认值 */
    public static Stats stats(ItemStack shield) {
        return stats.getOrDefault(BuiltInRegistries.ITEM.getKey(shield.getItem()), Stats.DEFAULT);
    }

    /** 玩家现在拿着的盾: 正在举的, 否则副手的, 否则主手的; 都没有时为空 */
    public static ItemStack heldShield(Player player) {
        if (player.isUsingItem() && ActionInputs.isShield(player.getUseItem())) {
            return player.getUseItem();
        }
        if (ActionInputs.isShield(player.getOffhandItem())) {
            return player.getOffhandItem();
        }
        if (ActionInputs.isShield(player.getMainHandItem())) {
            return player.getMainHandItem();
        }
        return ItemStack.EMPTY;
    }

    /** 服务端: 玩家现在的盾值 (测试和调试用); 没有数据时为 NaN */
    public static float value(Player player) {
        State state = state(player);
        return state == null ? Float.NaN : Float.isNaN(state.value) ? state.max : state.value;
    }

    /** 服务端: 玩家是否在破盾中 (测试和调试用) */
    public static boolean isBroken(Player player) {
        State state = state(player);
        return state != null && state.brokenItem != null;
    }

    /** 按拿着的盾更新上限和恢复速度; 盾值还没用过时按上限算 */
    private static void updateStats(State state, ItemStack shield) {
        if (!shield.isEmpty()) {
            Stats stats = stats(shield);
            state.max = stats.max();
            state.regen = stats.regen();
        }
        if (Float.isNaN(state.value)) {
            state.value = state.max;
        }
    }

    /* 恢复和破盾 */

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        State state = state(player);
        if (state == null) {
            return;
        }
        ItemStack shield = heldShield(player);
        updateStats(state, shield);
        ItemCooldowns cooldowns = player.getCooldowns();
        if (state.brokenItem == null && !shield.isEmpty() && cooldowns.isOnCooldown(shield.getItem())) {
            // 别的原因让盾冷却了 (蓄力攻击、碎盾者、拿斧头的怪物等), 也按破盾算
            state.brokenItem = shield.getItem();
            state.value = 0;
        }
        if (state.brokenItem != null) {
            if (!cooldowns.isOnCooldown(state.brokenItem)) {
                state.brokenItem = null;
                state.value = state.max;
            }
        } else {
            state.value = Math.min(state.max, state.value + state.regen / 20f);
        }
        sync(player, state);
    }

    /**
     * 举盾挡下伤害: 写了破盾等级的招式扣盾值, 其他伤害不扣. 最低优先级, 匠魂的盾已经按格挡量改过挡下的伤害 (旅行者盾牌只挡 10 点),
     * 被取消的格挡收不到. 出招者这一下正在结算 (ActiveHit 对着这个目标) 时才有破盾等级, 再算上这一招的伤害倍率 (要到挡完之后的受伤事件才乘)
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onShieldBlock(ShieldBlockEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack shield = player.getUseItem();
        State state = state(player);
        float blocked = event.getBlockedDamage();
        if (state == null || !ActionInputs.isShield(shield) || blocked <= 0 || state.pendingBreak != null) {
            return;
        }
        updateStats(state, shield);
        ShieldBreak level = ShieldBreak.NONE;
        int stagger = 0;
        WeaponMove.MoveEffect hitEffect = null;
        float damage = blocked;
        DamageSource source = event.getDamageSource();
        if (source.getEntity() instanceof ServerPlayer attacker && source.getDirectEntity() == attacker) {
            ActionState attackerState = ActionState.get(attacker);
            ActiveHit hit = attackerState == null ? null : attackerState.active;
            if (hit != null && hit.targetId() == player.getId()) {
                level = hit.shieldBreak();
                stagger = hit.stagger();
                hitEffect = hit.hitEffect();
                damage *= hit.damage();
            }
        }
        if (level == ShieldBreak.NONE) {
            return;
        }
        float cost = damage * level.multiplier();
        state.value -= cost;
        LOGGER.debug("Shield of {} blocked {} ({}): shield value -{}, now {}", player.getScoreboardName(), String.format("%.2f", damage),
            level.name().toLowerCase(java.util.Locale.ROOT), String.format("%.2f", cost), String.format("%.2f", Math.max(state.value, 0)));
        if (state.value <= 0) {
            state.value = 0;
            state.pendingBreak = shield.getItem();
            PENDING.add(player);
            // 这一下破了盾: 配了踉跄、打中效果的招式照样给 (例如匕首的剑柄打击 "破盾&踉跄", 矿脉锤敲头的缓慢)
            Stagger.apply(player, stagger);
            if (hitEffect != null) {
                hitEffect.apply(player, source.getEntity());
            }
        }
        sync(player, state);
    }

    /** 这个 tick 末尾: 盾值扣完的盾破掉 */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) {
            return;
        }
        List<ServerPlayer> players = List.copyOf(PENDING);
        PENDING.clear();
        for (ServerPlayer player : players) {
            State state = state(player);
            if (state != null && state.pendingBreak != null) {
                Item item = state.pendingBreak;
                state.pendingBreak = null;
                breakShield(player, state, item);
            }
        }
    }

    /**
     * 破盾, 同原版斧头: 盾冷却 5 秒, 正在举就放下, 播放盾破的音效.
     * 这一下已经让盾冷却了 (蓄力攻击的长冷却、碎盾者) 时不再改冷却, 免得把更长的冷却改短
     */
    private static void breakShield(ServerPlayer player, State state, Item item) {
        ItemCooldowns cooldowns = player.getCooldowns();
        if (!cooldowns.isOnCooldown(item)) {
            cooldowns.addCooldown(item, BREAK_COOLDOWN);
            player.level().broadcastEntityEvent(player, (byte) 30);
        }
        if (player.isUsingItem() && player.getUseItem().is(item)) {
            player.stopUsingItem();
        }
        state.brokenItem = item;
        state.value = 0;
        LOGGER.debug("Shield of {} broken", player.getScoreboardName());
        sync(player, state);
    }

    /* 同步 */

    /** 客户端按上次同步的值自己恢复; 和服务端对不上 (挨打、破盾、恢复满、换了盾) 时才发 */
    private static void sync(ServerPlayer player, State state) {
        boolean broken = state.brokenItem != null;
        int now = player.tickCount;
        boolean changed = Float.isNaN(state.syncedValue) || broken != state.syncedBroken || state.max != state.syncedMax || state.regen != state.syncedRegen;
        if (!changed) {
            float predicted = broken ? state.syncedValue : Math.min(state.syncedMax, state.syncedValue + state.syncedRegen * (now - state.syncedTick) / 20f);
            changed = Math.abs(predicted - state.value) > SYNC_EPSILON;
        }
        if (changed) {
            state.syncedValue = state.value;
            state.syncedMax = state.max;
            state.syncedRegen = state.regen;
            state.syncedBroken = broken;
            state.syncedTick = now;
            ModNetwork.get().sendTo(new ShieldGuardPacket(state.value, state.max, state.regen, broken), player);
        }
    }

    /* 数据 */

    @SubscribeEvent
    public static void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(new Loader());
    }

    private static Stats parse(JsonObject json) {
        float max = GsonHelper.getAsFloat(json, "max");
        float regen = GsonHelper.getAsFloat(json, "regen", DEFAULT_REGEN);
        if (max <= 0 || regen < 0) {
            throw new JsonSyntaxException("max must be positive and regen must not be negative, got " + max + " and " + regen);
        }
        return new Stats(max, regen);
    }

    private static class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(new Gson(), FOLDER);
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> jsons, ResourceManager resourceManager, ProfilerFiller profiler) {
            Map<ResourceLocation, Stats> loaded = new HashMap<>();
            jsons.forEach((id, json) -> {
                try {
                    loaded.put(id, parse(GsonHelper.convertToJsonObject(json, "shield values")));
                } catch (RuntimeException e) {
                    LOGGER.error("Failed to load shield values {}", id, e);
                }
            });
            stats = Map.copyOf(loaded);
            LOGGER.info("Loaded shield values for {} items", loaded.size());
        }
    }
}
