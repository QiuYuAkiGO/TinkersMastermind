package net.qiuyu.tinkersmastermind.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.qiuyu.tinkersmastermind.combat.ShieldGuard;
import net.qiuyu.tinkersmastermind.combat.network.ShieldGuardPacket;

/**
 * 盾值条: 拿着盾、盾值没满 (或正在举盾、破盾中) 时, 在准星下方画一根细条. 平时是白色的盾值;
 * 破盾中是红色的冷却进度, 涨满时盾值恢复满. 数值由服务端同步 ({@link ShieldGuardPacket}), 两次同步之间按恢复速度自己涨.
 * 在 {@link TinkersMastermindClient} 里注册到准星上面.
 */
public final class ShieldGuardOverlay {
    public static final String ID = "shield_guard";
    private static final int WIDTH = 16;
    private static final int HEIGHT = 2;
    /** 准星中心往下多少 (原版攻击冷却指示画在 +9 ~ +13) */
    private static final int OFFSET_Y = 15;
    private static final int BACKGROUND = 0x80000000;
    private static final int FILL = 0xFFE8E8E8;
    private static final int BROKEN = 0xFFE04848;

    /** 上次同步的数值和收到时本地玩家的 tick */
    private static float value = Float.NaN;
    private static float max = ShieldGuard.DEFAULT_MAX;
    private static float regen = ShieldGuard.DEFAULT_REGEN;
    private static boolean broken;
    private static int syncedTick;

    private ShieldGuardOverlay() {}

    public static void apply(ShieldGuardPacket packet) {
        LocalPlayer player = Minecraft.getInstance().player;
        value = packet.value();
        max = packet.max();
        regen = packet.regen();
        broken = packet.broken();
        syncedTick = player == null ? 0 : player.tickCount;
    }

    /** 现在的盾值 (按上次同步的值和恢复速度推算) */
    private static float currentValue(LocalPlayer player, float partialTick) {
        if (broken) {
            return 0;
        }
        return Math.min(max, value + regen * (player.tickCount + partialTick - syncedTick) / 20f);
    }

    public static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isSpectator() || Float.isNaN(value)) {
            return;
        }
        ItemStack shield = ShieldGuard.heldShield(player);
        if (shield.isEmpty()) {
            return;
        }
        float fill;
        int color;
        if (broken) {
            // 冷却进度; 拿着的不是破掉的那面盾时它没在冷却, 画成空的
            float cooldown = player.getCooldowns().getCooldownPercent(shield.getItem(), partialTick);
            fill = cooldown > 0 ? 1 - cooldown : 0;
            color = BROKEN;
        } else {
            float current = currentValue(player, partialTick);
            if (current >= max && !player.isBlocking()) {
                return;
            }
            fill = max > 0 ? current / max : 0;
            color = FILL;
        }
        int x = screenWidth / 2 - WIDTH / 2;
        int y = screenHeight / 2 + OFFSET_Y;
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, BACKGROUND);
        int filled = Math.round(Math.max(0, Math.min(1, fill)) * WIDTH);
        if (filled > 0) {
            graphics.fill(x, y, x + filled, y + HEIGHT, color);
        }
    }
}
