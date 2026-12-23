package com.zottaks.clashcraft.client;

import com.zottaks.clashcraft.ClashCraftMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Clash of Clans-inspired title screen for ClashCraft. */
public final class ClashCraftTitleScreen extends Screen {
    private static final ResourceLocation BACKGROUND = ClashCraftMod.id("textures/gui/title_village_bg.png");
    private static final int BACKGROUND_WIDTH = 1376;
    private static final int BACKGROUND_HEIGHT = 768;

    private static final ItemStack PLAY_ICON = new ItemStack(Items.RED_TERRACOTTA);
    private static final ItemStack MULTIPLAYER_ICON = new ItemStack(Items.IRON_SWORD);
    private static final ItemStack OPTIONS_ICON = new ItemStack(Items.COMPARATOR);
    private static final ItemStack QUIT_ICON = new ItemStack(Items.BARRIER);

    private final List<MenuButton> menuButtons = new ArrayList<>();

    public ClashCraftTitleScreen() {
        super(Component.translatable("gui.clashcraft.title.logo"));
    }

    @Override
    protected void init() {
        super.init();
        menuButtons.clear();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.blit(BACKGROUND, 0, 0, this.width, this.height,
                0.0F, 0.0F, BACKGROUND_WIDTH, BACKGROUND_HEIGHT, BACKGROUND_WIDTH, BACKGROUND_HEIGHT);
        // Keep the village artwork bright and sharp; the custom screen has no vanilla widget layer.
        graphics.fillGradient(0, 0, this.width, this.height, 0x10080E18, 0x3A09100D);

        int centerX = this.width / 2;
        int logoY = Math.max(20, this.height / 9);
        graphics.renderItem(Items.GOLD_INGOT.getDefaultInstance(), centerX - 105, logoY + 13);
        graphics.renderItem(Items.GOLD_INGOT.getDefaultInstance(), centerX + 89, logoY + 13);
        CocUiStyle.drawOutlinedCenteredString(graphics, this.font,
                Component.translatable("gui.clashcraft.title.logo"), centerX, logoY, 0xFFFFE37A);
        CocUiStyle.drawOutlinedCenteredString(graphics, this.font,
                Component.translatable("gui.clashcraft.title.tagline"), centerX, logoY + 30, 0xFFFFFFFF);

        int panelWidth = Math.min(356, this.width - 24);
        int panelHeight = 226;
        int panelX = (this.width - panelWidth) / 2;
        int panelY = Math.min(this.height - panelHeight - 28,
                Math.max(logoY + 64, (this.height - panelHeight) / 2 + 56));
        panelY = Math.max(logoY + 58, panelY);
        CocUiStyle.drawRoundedGradient(graphics, panelX, panelY, panelWidth, panelHeight,
                0xF5755839, 0xF3443020, 0xFF24170D);
        CocUiStyle.drawRoundedGradient(graphics, panelX + 7, panelY + 7, panelWidth - 14, panelHeight - 14,
                0xE52F251A, 0xE51D1914, 0xFF9A713B);
        graphics.fill(panelX + 22, panelY + 37, panelX + panelWidth - 22, panelY + 38, 0xCCDAAA55);
        CocUiStyle.drawOutlinedCenteredString(graphics, this.font,
                Component.translatable("gui.clashcraft.title.prompt"), panelX + panelWidth / 2,
                panelY + 19, 0xFFFFE8A0);

        layoutButtons(panelX, panelY, panelWidth, mouseX, mouseY, graphics);

        Component footer = Component.translatable("gui.clashcraft.title.footer");
        graphics.drawCenteredString(this.font, footer, centerX, this.height - 16, 0xFFE5D9BE);
    }

    private void layoutButtons(int panelX, int panelY, int panelWidth, int mouseX, int mouseY, GuiGraphics graphics) {
        menuButtons.clear();
        int innerX = panelX + 22;
        int innerWidth = panelWidth - 44;
        int buttonY = panelY + 50;
        int buttonHeight = 37;
        int gap = 6;
        addButton("singleplayer", new Rect(innerX, buttonY, innerWidth, buttonHeight),
                Component.translatable("menu.singleplayer"), CocUiStyle.BTN_GREEN, CocUiStyle.BTN_GREEN_HOVER, PLAY_ICON);
        buttonY += buttonHeight + gap;
        addButton("multiplayer", new Rect(innerX, buttonY, innerWidth, 32),
                Component.translatable("menu.multiplayer"), CocUiStyle.BTN_BLUE, CocUiStyle.BTN_BLUE_HOVER, MULTIPLAYER_ICON);
        buttonY += 32 + gap;
        int halfWidth = (innerWidth - gap) / 2;
        addButton("options", new Rect(innerX, buttonY, halfWidth, 29),
                Component.translatable("menu.options"), CocUiStyle.BTN_GOLD, CocUiStyle.BTN_GOLD_HOVER, OPTIONS_ICON);
        addButton("quit", new Rect(innerX + halfWidth + gap, buttonY, innerWidth - halfWidth - gap, 29),
                Component.translatable("menu.quit"), CocUiStyle.BTN_RED, CocUiStyle.BTN_RED_HOVER, QUIT_ICON);

        for (MenuButton button : menuButtons) {
            boolean hovered = button.rect().contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(graphics, button.rect().x(), button.rect().y(),
                    button.rect().width(), button.rect().height(), button.palette(), button.hoverPalette(), hovered, true);
            int iconX = button.rect().x() + 10;
            int iconY = button.rect().y() + (button.rect().height() - 16) / 2;
            graphics.renderItem(button.icon(), iconX, iconY);
            CocUiStyle.drawOutlinedCenteredString(graphics, this.font, button.label(),
                    button.rect().x() + button.rect().width() / 2 + 8,
                    button.rect().y() + Math.max(6, (button.rect().height() - 9) / 2), 0xFFFFFFFF);
        }
    }

    private void addButton(String action, Rect rect, Component label, int[] palette, int[] hoverPalette, ItemStack icon) {
        menuButtons.add(new MenuButton(action, rect, label, palette, hoverPalette, icon));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            for (MenuButton menuButton : menuButtons) {
                if (menuButton.rect().contains(mouseX, mouseY)) {
                    Minecraft minecraft = Minecraft.getInstance();
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    switch (menuButton.action()) {
                        case "singleplayer" -> minecraft.setScreen(new SelectWorldScreen(this));
                        case "multiplayer" -> minecraft.setScreen(new JoinMultiplayerScreen(this));
                        case "options" -> minecraft.setScreen(new OptionsScreen(this, minecraft.options));
                        case "quit" -> minecraft.stop();
                        default -> { }
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        // The title screen is the root menu; Escape does not dismiss it into a blank world view.
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record Rect(int x, int y, int width, int height) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private record MenuButton(String action, Rect rect, Component label,
                              int[] palette, int[] hoverPalette, ItemStack icon) {
    }
}
