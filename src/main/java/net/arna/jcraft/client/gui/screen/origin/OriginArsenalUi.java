package net.arna.jcraft.client.gui.screen.origin;

import net.arna.jcraft.common.entity.stand.OriginEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Shared immutable UI records and rendering helpers for {@link net.arna.jcraft.client.gui.screen.OriginArsenalScreen}.
 */
@Environment(EnvType.CLIENT)
public final class OriginArsenalUi {
    private OriginArsenalUi() {}

    public record PillRect(int x, int y, int w, int h, Runnable action) {
        public boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    public record ChromaBar(int channel, int x, int y, int w, int h) {
        public boolean contains(double mx, double my) {
            return mx >= x - 2 && mx <= x + w + 2 && my >= y - 2 && my <= y + h + 2;
        }
    }

    public record StudioAnimSpec(OriginEntity.State state, String labelKey, int durationTicks) {}

    public static void drawPillButton(GuiGraphicsExtractor gui, Font font, PillRect pill, String text,
                                      int mouseX, int mouseY, int bg, int border, int textColor) {
        boolean hov = pill.contains(mouseX, mouseY);
        gui.fill(pill.x(), pill.y(), pill.x() + pill.w(), pill.y() + pill.h(), hov ? (bg | 0x222222) : bg);
        gui.outline(pill.x(), pill.y(), pill.w(), pill.h(), hov ? 0xFFFDE68A : border);
        drawScaledCenteredText(gui, font, text, pill.x() + pill.w() / 2.0f, pill.y() + (pill.h() - 6) * 0.5f,
                0.74f, Math.max(8, pill.w() - 4), textColor);
    }

    public static void drawScaledCenteredText(GuiGraphicsExtractor gui, Font font, String text, float centerX, float y,
                                              float scale, int maxUnscaledW, int color) {
        String fitted = fitText(font, text, (int) (maxUnscaledW / scale));
        float textW = font.width(fitted) * scale;
        var pose = gui.pose();
        pose.pushMatrix();
        pose.translate(centerX - textW * 0.5f, y);
        pose.scale(scale, scale);
        gui.text(font, fitted, 0, 0, color, false);
        pose.popMatrix();
    }

    public static String fitText(Font font, String text, int maxW) {
        if (font.width(text) <= maxW) {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(8, maxW - 8)) + "...";
    }
}
