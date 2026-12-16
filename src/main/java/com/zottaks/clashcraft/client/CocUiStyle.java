package com.zottaks.clashcraft.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Pure GuiGraphics rendering helpers styled after the Clash of Clans 2024 UI:
 * rounded 2px corners, thick dark outlines, glossy top-half sheen, and chunky bottom bevels.
 */
public final class CocUiStyle {
    public static final int OUTLINE_DARK = 0xFF1A120B;
    public static final int OUTLINE_LIGHT = 0x55FFFFFF;
    public static final int SHADOW_DROP = 0x88000000;

    // Glossy button palettes: {top, bottom, lip}
    public static final int[] BTN_GREEN = {0xFF7CE83A, 0xFF3EA817, 0xFF266E0C};
    public static final int[] BTN_GREEN_HOVER = {0xFF93F255, 0xFF4EC221, 0xFF2E8510};

    public static final int[] BTN_ORANGE = {0xFFFFB938, 0xFFE56B12, 0xFF9E3F06};
    public static final int[] BTN_ORANGE_HOVER = {0xFFFFCB61, 0xFFF57E22, 0xFFB84C0A};

    public static final int[] BTN_BLUE = {0xFF4FC3FF, 0xFF1976D2, 0xFF0E498A};
    public static final int[] BTN_BLUE_HOVER = {0xFF72D1FF, 0xFF268CEB, 0xFF145AA8};

    public static final int[] BTN_RED = {0xFFFF5C5C, 0xFFC62828, 0xFF7F1616};
    public static final int[] BTN_RED_HOVER = {0xFFFF7A7A, 0xFFE03535, 0xFF991B1B};

    public static final int[] BTN_GOLD = {0xFFFFE04A, 0xFFD98B0A, 0xFF8C5304};
    public static final int[] BTN_GOLD_HOVER = {0xFFFFEA78, 0xFFEDA014, 0xFFA66408};

    public static final int[] BTN_PURPLE = {0xFFF06BF7, 0xFFA61DC2, 0xFF6B0E80};
    public static final int[] BTN_PURPLE_HOVER = {0xFFF68FFA, 0xFFBE2BDB, 0xFF801299};

    public static final int[] BTN_DISABLED = {0xFF8A857E, 0xFF5D5954, 0xFF3D3A37};

    public static final int[] BTN_TAB_ACTIVE = {0xFFFFF8E8, 0xFFEBDAB8, 0xFFBBA37A};
    public static final int[] BTN_TAB_IDLE = {0xFF8E7354, 0xFF654F38, 0xFF423222};
    public static final int[] BTN_TAB_HOVER = {0xFFA58764, 0xFF785F44, 0xFF4E3B28};

    // Shop parchment / stone colors
    public static final int SHOP_FRAME_TOP = 0xF574583B;
    public static final int SHOP_FRAME_BOT = 0xF54C3824;
    public static final int SHOP_BODY_BG = 0xF5E7DAC0;
    public static final int SHOP_BODY_INNER = 0xFFD8C6A3;
    public static final int CARD_BG_TOP = 0xFFFFFBF0;
    public static final int CARD_BG_BOT = 0xFFEFE3C8;
    public static final int CARD_BG_LOCKED = 0xFFD4CCC0;
    public static final int CARD_STAGE_TOP = 0xFFBFE6FF;
    public static final int CARD_STAGE_BOT = 0xFF7EC4F2;
    public static final int CARD_STAGE_LOCKED = 0xFF9EA6AD;
    public static final int TEXT_DARK = 0xFF2B1F14;
    public static final int TEXT_DARK_MUTED = 0xFF635241;

    private CocUiStyle() {
    }

    public static void drawRoundedBox(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        if (w < 4 || h < 4) {
            g.fill(x, y, x + w, y + h, fill);
            return;
        }
        // Soft drop shadow
        g.fill(x + 2, y + h, x + w - 1, y + h + 2, SHADOW_DROP);
        // Outer rounded border (1px notched corners)
        g.fill(x + 1, y, x + w - 1, y + 1, border);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        g.fill(x, y + 1, x + 1, y + h - 1, border);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
        // Interior
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    public static void drawRoundedGradient(GuiGraphics g, int x, int y, int w, int h, int topColor, int botColor, int border) {
        if (w < 4 || h < 4) {
            g.fill(x, y, x + w, y + h, topColor);
            return;
        }
        g.fill(x + 2, y + h, x + w - 1, y + h + 2, SHADOW_DROP);
        g.fill(x + 2, y, x + w - 2, y + 1, border);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, border);
        g.fill(x, y + 2, x + 1, y + h - 2, border);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, border);
        // Corner bevel pixels
        g.fill(x + 1, y + 1, x + 2, y + 2, border);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 2, border);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, border);
        g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, border);

        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, topColor, botColor);
        // Restore crisp corner outline pixels over gradient
        g.fill(x + 1, y + 1, x + 2, y + 2, border);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 2, border);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, border);
        g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, border);
    }

    public static void drawGlossyButton(GuiGraphics g, int x, int y, int w, int h, int[] palette, int[] hoverPalette, boolean hovered, boolean enabled) {
        int[] p = !enabled ? BTN_DISABLED : (hovered ? hoverPalette : palette);
        int lipH = Math.min(4, Math.max(2, h / 10));
        // Outer drop shadow
        g.fill(x + 2, y + h, x + w - 1, y + h + 2, 0x99000000);
        // Main rounded body
        drawRoundedGradient(g, x, y, w, h, p[0], p[1], OUTLINE_DARK);
        // Bottom 3D bevel lip
        if (h > lipH + 4) {
            g.fill(x + 2, y + h - 1 - lipH, x + w - 2, y + h - 1, p[2]);
        }
        // Bright glossy top half highlight (signature Clash of Clans look)
        int glossH = Math.max(2, (h - lipH - 3) / 2);
        if (w > 6 && glossH >= 2) {
            g.fillGradient(x + 2, y + 2, x + w - 2, y + 2 + glossH,
                    enabled ? 0x55FFFFFF : 0x26FFFFFF,
                    enabled ? 0x16FFFFFF : 0x08FFFFFF);
        }
        // Crisp 1px bright specular edge at very top
        if (w > 8) {
            g.fill(x + 3, y + 1, x + w - 3, y + 2, enabled ? 0x77FFFFFF : 0x33FFFFFF);
        }
    }

    public static void drawResourceMeter(
            GuiGraphics g, Font font,
            int x, int y, int w, int h,
            long value, long max,
            int fillTop, int fillBot,
            int crestBg,
            ItemStack icon
    ) {
        // Dark recessed CoC bar
        drawRoundedGradient(g, x, y, w, h, 0xD9201B17, 0xE6312923, OUTLINE_DARK);
        // Inner border highlight
        g.fill(x + 2, y + 1, x + w - 2, y + 2, 0x33FFFFFF);

        float ratio = Math.max(0.0F, Math.min(1.0F, (float) value / (float) Math.max(1L, max)));
        int innerW = w - 4;
        int fillW = Math.round(innerW * ratio);
        if (fillW > 0) {
            // Right-aligned fill (like CoC top-right resource bars!)
            int fx0 = x + 2 + (innerW - fillW);
            int fx1 = x + w - 2;
            g.fillGradient(fx0, y + 2, fx1, y + h - 2, fillTop, fillBot);
            // Gloss strip on the fill
            int glossH = Math.max(2, (h - 4) / 2);
            g.fill(fx0, y + 2, fx1, y + 2 + glossH, 0x44FFFFFF);
        }

        // Bold value aligned cleanly inside bar to the left of the overlapping icon crest
        String valStr = String.valueOf(value);
        int textX = x + w - 22 - font.width(valStr);
        drawOutlinedString(g, font, valStr, Math.max(x + 5, textX), y + (h - 8) / 2 + 1, 0xFFFFFFFF);

        // Overlapping icon emblem on right end
        int crestSize = h + 6;
        int crestX = x + w - crestSize + 4;
        int crestY = y - 3;
        drawRoundedGradient(g, crestX, crestY, crestSize, crestSize, crestBg, darken(crestBg, 0.72F), OUTLINE_DARK);
        g.fill(crestX + 2, crestY + 1, crestX + crestSize - 2, crestY + 2, 0x66FFFFFF);
        g.renderItem(icon, crestX + (crestSize - 16) / 2, crestY + (crestSize - 16) / 2);
    }

    public static void drawEmeraldCounter(GuiGraphics g, Font font, int x, int y, int w, int h, long value, ItemStack icon) {
        drawRoundedGradient(g, x, y, w, h, 0xD9122419, 0xE60B1810, OUTLINE_DARK);
        g.fill(x + 2, y + 1, x + w - 2, y + 2, 0x4486EFAC);
        g.fillGradient(x + 2, y + 2, x + w - 2, y + h - 2, 0x3310B981, 0x11059669);

        String valStr = String.valueOf(value);
        int textX = x + w - 22 - font.width(valStr);
        drawOutlinedString(g, font, valStr, Math.max(x + 5, textX), y + (h - 8) / 2 + 1, 0xFF6EE7B7);

        int crestSize = h + 6;
        int crestX = x + w - crestSize + 4;
        int crestY = y - 3;
        drawRoundedGradient(g, crestX, crestY, crestSize, crestSize, 0xFF10B981, 0xFF047857, OUTLINE_DARK);
        g.fill(crestX + 2, crestY + 1, crestX + crestSize - 2, crestY + 2, 0x77FFFFFF);
        g.renderItem(icon, crestX + (crestSize - 16) / 2, crestY + (crestSize - 16) / 2);
    }

    public static void drawBadge(GuiGraphics g, Font font, int centerX, int centerY, String text, int bgTop, int bgBot) {
        int tw = font.width(text);
        int bw = Math.max(15, tw + 7);
        int bh = 14;
        int bx = centerX - bw / 2;
        int by = centerY - bh / 2;
        drawRoundedGradient(g, bx, by, bw, bh, bgTop, bgBot, OUTLINE_DARK);
        g.fill(bx + 2, by + 1, bx + bw - 2, by + 2, 0x66FFFFFF);
        g.drawCenteredString(font, text, centerX, by + 3, 0xFFFFFFFF);
    }

    public static void drawScaledItem(GuiGraphics g, ItemStack stack, int x, int y, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    public static void drawOutlinedString(GuiGraphics g, Font font, String text, int x, int y, int color) {
        int shadow = 0xEE140E08;
        g.drawString(font, text, x - 1, y, shadow, false);
        g.drawString(font, text, x + 1, y, shadow, false);
        g.drawString(font, text, x, y - 1, shadow, false);
        g.drawString(font, text, x, y + 1, shadow, false);
        g.drawString(font, text, x, y + 2, 0xAA000000, false);
        g.drawString(font, text, x, y, color, false);
    }

    public static void drawOutlinedCenteredString(GuiGraphics g, Font font, Component text, int cx, int y, int color) {
        String s = text.getString();
        drawOutlinedString(g, font, s, cx - font.width(s) / 2, y, color);
    }

    public static void drawOutlinedCenteredString(GuiGraphics g, Font font, String text, int cx, int y, int color) {
        drawOutlinedString(g, font, text, cx - font.width(text) / 2, y, color);
    }

    private static int darken(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.max(0, Math.round(((argb >>> 16) & 0xFF) * factor));
        int g = Math.max(0, Math.round(((argb >>> 8) & 0xFF) * factor));
        int b = Math.max(0, Math.round((argb & 0xFF) * factor));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
