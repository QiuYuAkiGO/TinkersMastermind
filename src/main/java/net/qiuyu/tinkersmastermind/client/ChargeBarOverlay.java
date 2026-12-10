package net.qiuyu.tinkersmastermind.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.combat.ChargeAttackModule;

import javax.annotation.Nullable;

/**
 * 蓄力条: 蓄力攻击蓄力时, 在经验条的位置画原版骑马跳跃的蓄力条 (这时不画经验条). 满值保持期间换成经验条的绿色, 提示这时松开;
 * 之后蓄力值往下掉, 条也跟着缩短. 要求蓄满的 (居合) 蓄满后一直是绿色.
 * 没在蓄力时, 主手武器的后撤步用过之后也画在这里 ({@link BackstepClient#barProgress}): 还有次数时是绿色的剩余次数,
 * 用完次数后是跳跃条颜色的冷却进度, 涨满 (重新计数) 后消失. 换武器就换成那把武器的状态.
 * 在 {@link TinkersMastermindClient} 里注册到经验条上面.
 */
@Mod.EventBusSubscriber(modid = TinkersMastermind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ChargeBarOverlay {
    public static final String ID = "charge_bar";
    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");
    private static final int WIDTH = 182;
    private static final int HEIGHT = 5;
    /** 原版图标贴图里的位置: 跳跃条底、跳跃条满、经验条满 */
    private static final int BACKGROUND_V = 84;
    private static final int FILL_V = 89;
    private static final int PEAK_V = 69;

    private ChargeBarOverlay() {}

    /** 画蓄力条时不画经验条, 让出位置 */
    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay().id().equals(VanillaGuiOverlay.EXPERIENCE_BAR.id())) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && (ActionInputClient.chargeProgress(player, event.getPartialTick()) != null || backstepBar(player, event.getPartialTick()) != null)) {
                event.setCanceled(true);
            }
        }
    }

    /** 要画的后撤步状态; 骑着能跳的坐骑时原版在这里画跳跃条, 不画 */
    @Nullable
    private static BackstepClient.Bar backstepBar(LocalPlayer player, float partialTick) {
        return player.jumpableVehicle() != null ? null : BackstepClient.barProgress(player, partialTick);
    }

    /** 注册的界面层, 和原版的跳跃条一样画在快捷栏上方 */
    public static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isSpectator()) {
            return;
        }
        float fill;
        boolean green;
        ActionInputClient.ChargeProgress progress = ActionInputClient.chargeProgress(player, partialTick);
        if (progress != null) {
            ChargeAttackModule charge = progress.charge();
            float ticks = progress.ticks();
            fill = charge.charge(player, ticks);
            green = charge.requireFull() ? charge.isFull(player, ticks) : charge.isPeak(player, ticks);
        } else {
            BackstepClient.Bar backstep = backstepBar(player, partialTick);
            if (backstep == null) {
                return;
            }
            fill = backstep.progress();
            green = !backstep.cooling();
        }
        int filled = (int) (Math.min(fill, 1f) * WIDTH);
        int x = screenWidth / 2 - WIDTH / 2;
        int y = screenHeight - 29;
        graphics.blit(ICONS, x, y, 0, BACKGROUND_V, WIDTH, HEIGHT);
        if (filled > 0) {
            graphics.blit(ICONS, x, y, 0, green ? PEAK_V : FILL_V, filled, HEIGHT);
        }
    }
}
