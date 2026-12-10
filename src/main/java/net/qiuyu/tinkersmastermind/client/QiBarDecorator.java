package net.qiuyu.tinkersmastermind.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.IItemDecorator;
import net.qiuyu.tinkersmastermind.combat.QiEnergyModule;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * 物品栏里带储气的武器 ({@link QiEnergyModule}) 在耐久条下面画一排气格: 攒了的亮青色, 没攒的暗色.
 * 原版耐久条在格子第 13~14 行 (第 13 行是颜色, 第 14 行是黑底), 气格画在第 15 行, 和耐久条一样宽 (13 像素);
 * 耐久条没显示 (满耐久) 时第 14 行补一条黑底. 上限超过 7 格时画成一整条按比例填充.
 */
public final class QiBarDecorator implements IItemDecorator {
    public static final QiBarDecorator INSTANCE = new QiBarDecorator();

    private static final int WIDTH = 13;
    private static final int BACKGROUND = 0xFF000000;
    private static final int FILLED = 0xFF7FE9FF;
    private static final int EMPTY = 0xFF1F3A44;
    /** 超过这么多格画成一整条 */
    private static final int MAX_SEGMENTS = 7;

    private QiBarDecorator() {}

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        if (!stack.hasTag()) {
            return false;
        }
        ToolStack tool = ToolStack.from(stack);
        int capacity = QiEnergyModule.capacity(tool);
        if (capacity <= 0) {
            return false;
        }
        int qi = QiEnergyModule.get(tool);
        int left = x + 2;
        int row = y + 15;
        if (!stack.isBarVisible()) {
            graphics.fill(RenderType.guiOverlay(), left, row - 1, left + WIDTH, row, BACKGROUND);
        }
        graphics.fill(RenderType.guiOverlay(), left, row, left + WIDTH, row + 1, BACKGROUND);
        if (capacity > MAX_SEGMENTS) {
            int filled = Math.round((float) WIDTH * qi / capacity);
            graphics.fill(RenderType.guiOverlay(), left, row, left + WIDTH, row + 1, EMPTY);
            if (filled > 0) {
                graphics.fill(RenderType.guiOverlay(), left, row, left + filled, row + 1, FILLED);
            }
            return false;
        }
        // 每格一样宽, 剩下的像素均匀分给格子之间的空隙 (3 格: 3 像素一格, 空 2 像素)
        int segment = Math.max(1, (WIDTH - (capacity - 1)) / capacity);
        for (int i = 0; i < capacity; i++) {
            int start = capacity == 1 ? 0 : Math.round((float) i * (WIDTH - segment) / (capacity - 1));
            graphics.fill(RenderType.guiOverlay(), left + start, row, left + start + segment, row + 1, i < qi ? FILLED : EMPTY);
        }
        return false;
    }
}
