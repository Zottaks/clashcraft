package com.zottaks.clashcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.zottaks.clashcraft.army.TroopLevelStats;
import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.battle.BattleBuilding;
import com.zottaks.clashcraft.battle.BattlePhase;
import com.zottaks.clashcraft.building.BuildingBuilder;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingLevelStats;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.building.ShopCategory;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import com.zottaks.clashcraft.network.CancelTrainPayload;
import com.zottaks.clashcraft.network.ClaimAchievementPayload;
import com.zottaks.clashcraft.network.CollectAllPayload;
import com.zottaks.clashcraft.network.CollectResourcePayload;
import com.zottaks.clashcraft.network.DemolishBuildingPayload;
import com.zottaks.clashcraft.network.DeployTroopPayload;
import com.zottaks.clashcraft.network.DismissTroopPayload;
import com.zottaks.clashcraft.network.EndBattlePayload;
import com.zottaks.clashcraft.network.FindBattlePayload;
import com.zottaks.clashcraft.network.PlaceBuildingPayload;
import com.zottaks.clashcraft.network.MoveBuildingPayload;
import com.zottaks.clashcraft.network.PlaceWallLinePayload;
import com.zottaks.clashcraft.network.ReturnHomePayload;
import com.zottaks.clashcraft.network.RotateBuildingPayload;
import com.zottaks.clashcraft.network.SelectBaseSkinPayload;
import com.zottaks.clashcraft.network.StartRaidPayload;
import com.zottaks.clashcraft.network.StartResearchPayload;
import com.zottaks.clashcraft.network.TrainTroopPayload;
import com.zottaks.clashcraft.network.UpgradeBuildingPayload;
import com.zottaks.clashcraft.network.UpgradeWallsPayload;
import com.zottaks.clashcraft.village.BaseSkin;
import com.zottaks.clashcraft.village.VillageAchievement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class RtsScreen extends Screen {
    private static final int COL_GOLD = 0xFFFFE04A;
    private static final int COL_ELIXIR = 0xFFF06BF7;
    private static final int COL_EMERALD = 0xFF6EE7B7;

    private static final ItemStack ICON_GOLD = new ItemStack(Items.GOLD_INGOT);
    private static final ItemStack ICON_ELIXIR = new ItemStack(Items.AMETHYST_SHARD);
    private static final ItemStack ICON_DARK_ELIXIR = new ItemStack(Items.CRYING_OBSIDIAN);
    private static final ItemStack ICON_EMERALD = new ItemStack(Items.EMERALD);
    private static final ItemStack ICON_BUILDER = new ItemStack(Items.MACE);
    private static final ItemStack ICON_SHOP = new ItemStack(Items.CHEST);
    private static final ItemStack ICON_TH = new ItemStack(Items.RED_TERRACOTTA);
    private static final ItemStack ICON_COMPASS = new ItemStack(Items.COMPASS);

    private static final ItemStack ICON_SWORD = new ItemStack(Items.IRON_SWORD);
    private static final ItemStack ICON_STAR = new ItemStack(Items.NETHER_STAR);
    private static final ItemStack ICON_INFO = new ItemStack(Items.BOOK);
    private static final ItemStack ICON_UPGRADE = new ItemStack(Items.ANVIL);
    private static final ItemStack ICON_REMOVE = new ItemStack(Items.BARRIER);
    private static final ItemStack ICON_CAMPFIRE = new ItemStack(Items.CAMPFIRE);
    private static final ItemStack ICON_LAB = new ItemStack(Items.BREWING_STAND);
    private static final ItemStack ICON_ATTACK = new ItemStack(Items.GOLDEN_SWORD);
    private static final ItemStack ICON_WALL = new ItemStack(Items.STONE_BRICK_WALL);

    private static final int SHOP_CARD_W = 110;
    private static final int SHOP_CARD_H = 154;
    private static final int SHOP_CARD_GAP = 8;
    private static final int ACH_ROW_H = 40;
    private static final int ACH_ROW_GAP = 5;

    private boolean shopOpen = false;
    private ShopCategory shopCategory = ShopCategory.ALL;
    private int shopScroll = 0;
    private int shopMaxScroll = 0;
    private Rect shopPanelRect = null;

    private boolean achievementsOpen = false;
    private int achScroll = 0;
    private int achMaxScroll = 0;
    private Rect achPanelRect = null;

    private boolean armyOpen = false;
    private boolean armyHeroesTab = false;
    private Rect armyPanelRect = null;

    private boolean labOpen = false;
    private Rect labPanelRect = null;

    private BuildingType placingType = null;
    private BlockPos ghostOrigin = null;
    private String ghostErrorKey = null;

    private UUID selectedBuildingId = null;
    private UUID buildingDragCandidateId = null;
    private UUID movingBuildingId = null;
    private double buildingDragStartX;
    private double buildingDragStartY;
    private final LinkedHashSet<UUID> selectedWallIds = new LinkedHashSet<>();
    private int selectedWallRowAxis = 0; // 0 = custom/none, 1 = X row, 2 = Z row
    private UUID hoveredBuildingId = null;
    private boolean showInfoPopup = false;

    private UUID demolishConfirmId = null;
    private long demolishConfirmExpiresMs = 0L;

    private boolean middleDragging = false;
    private boolean rightDragging = false;
    private boolean rightDraggedDistance = false;
    private double rightPressX;
    private double rightPressY;

    private boolean wallDragging = false;
    private BlockPos wallDragStart = null;
    private final List<BlockPos> wallPreviewPositions = new ArrayList<>();
    private final List<Boolean> wallPreviewValid = new ArrayList<>();
    private int wallPreviewPlaceableCount = 0;

    private final List<ClickRegion> dynamicButtons = new ArrayList<>();
    private final List<Rect> uiBounds = new ArrayList<>();
    private List<Component> pendingTooltip = null;
    private int lastMouseX;
    private int lastMouseY;

    // Battle mode client state
    private TroopType selectedBattleTroop = null;
    private Vec3 battleHoverGround = null;
    private boolean battleDeployHolding = false;
    private int battleDeployCooldownTicks = 0;
    private boolean battleEndConfirm = false;
    private long battleEndConfirmExpiresMs = 0L;

    public TroopType getSelectedBattleTroop() {
        return selectedBattleTroop;
    }

    public Vec3 getBattleHoverGround() {
        return battleHoverGround;
    }

    private record Rect(int x, int y, int w, int h) {
        boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private record ClickRegion(Rect rect, boolean enabled, Runnable action) {
    }

    public RtsScreen() {
        super(Component.translatable("gui.clashcraft.rts_title"));
    }

    private boolean isModalOpen() {
        return shopOpen || achievementsOpen || armyOpen || labOpen;
    }

    private void closeAllModals() {
        shopOpen = false;
        achievementsOpen = false;
        armyOpen = false;
        labOpen = false;
    }

    public BuildingType getPlacingType() {
        return isModalOpen() ? null : placingType;
    }

    public BuildingType getMovingBuildingType() {
        BuildingInstance moving = isModalOpen() ? null : ClientVillageData.findBuilding(movingBuildingId);
        return moving == null ? null : moving.getType();
    }

    public BlockPos getGhostOrigin() {
        return isModalOpen() ? null : ghostOrigin;
    }

    public boolean isGhostValid() {
        return !isModalOpen() && ghostOrigin != null && ghostErrorKey == null;
    }

    public boolean isWallDragging() {
        return !isModalOpen() && wallDragging;
    }

    public List<BlockPos> getWallPreviewPositions() {
        return wallPreviewPositions;
    }

    public List<Boolean> getWallPreviewValid() {
        return wallPreviewValid;
    }

    public UUID getSelectedBuildingId() {
        return isModalOpen() ? null : selectedBuildingId;
    }

    public Set<UUID> getSelectedWallIds() {
        return isModalOpen() ? Set.of() : Collections.unmodifiableSet(selectedWallIds);
    }

    private void clearWallSelection() {
        selectedWallIds.clear();
        selectedWallRowAxis = 0;
    }

    public UUID getHoveredBuildingId() {
        return isModalOpen() ? null : hoveredBuildingId;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Keep the orthographic 3D world crisp and unblurred.
    }

    @Override
    public void tick() {
        super.tick();
        Minecraft mc = Minecraft.getInstance();
        long window = mc.getWindow().getWindow();

        if (!isModalOpen()) {
            boolean forward = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_W) || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_UP);
            boolean back = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_S) || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_DOWN);
            boolean left = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_A) || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT);
            boolean right = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_D) || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT);
            boolean rotLeft = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_Q);
            boolean rotRight = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_E);

            if (ClashCraftConfig.CLIENT_SPEC.isLoaded() && ClashCraftConfig.CLIENT.edgePanning.get() && !middleDragging && !rightDragging) {
                int margin = 10;
                if (lastMouseX <= margin) left = true;
                if (lastMouseX >= this.width - margin) right = true;
                if (lastMouseY <= margin) forward = true;
                if (lastMouseY >= this.height - margin) back = true;
            }

            RtsCameraController.tick(forward, back, left, right, rotLeft, rotRight);
        } else {
            RtsCameraController.tick(false, false, false, false, false, false);
        }

        if (ClientBattleData.isActive()) {
            closeAllModals();
            cancelPlacement();
            ensureValidBattleTroopSelection();
            if (battleEndConfirm && System.currentTimeMillis() > battleEndConfirmExpiresMs) {
                battleEndConfirm = false;
            }
            if (battleDeployCooldownTicks > 0) {
                battleDeployCooldownTicks--;
            }
            if (battleDeployHolding && battleDeployCooldownTicks == 0
                    && !isOverUi(lastMouseX, lastMouseY)
                    && selectedBattleTroop != null) {
                tryDeploySelectedTroopAtCursor();
                battleDeployCooldownTicks = 4;
            }
            return;
        }
        battleDeployHolding = false;
        battleEndConfirm = false;

        if (ClientVillageData.isSynced() && ClientVillageData.getTownHall() == null) {
            RtsCameraController.disable();
            return;
        }
        if (selectedBuildingId != null && ClientVillageData.findBuilding(selectedBuildingId) == null) {
            selectedBuildingId = null;
            clearWallSelection();
            showInfoPopup = false;
        }
        reconcileWallSelection();
        if (demolishConfirmId != null && System.currentTimeMillis() > demolishConfirmExpiresMs) {
            demolishConfirmId = null;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        this.dynamicButtons.clear();
        this.uiBounds.clear();
        this.pendingTooltip = null;
        this.shopPanelRect = null;
        this.achPanelRect = null;
        this.armyPanelRect = null;
        this.labPanelRect = null;
        this.battleHoverGround = null;

        if (ClientBattleData.isActive()) {
            renderBattleHud(g, mouseX, mouseY);
            renderBanner(g);
            if (pendingTooltip != null && !pendingTooltip.isEmpty()) {
                g.renderComponentTooltip(this.font, pendingTooltip, mouseX, mouseY);
            }
            return;
        }

        // 1. Floating world badges (hidden while modal is open)
        if (!isModalOpen()) {
            renderWorldBadges(g, mouseX, mouseY);
        }

        // 2. Clash of Clans 2024 HUD perimeter
        renderTopLeftProfile(g, mouseX, mouseY);
        renderTopCenterBuilders(g, mouseX, mouseY);
        renderTopRightResources(g, mouseX, mouseY);
        renderBottomLeftControls(g, mouseX, mouseY);
        renderBottomRightShopButton(g, mouseX, mouseY);

        // 3. Context bottom-center bar (placement or selected building)
        BuildingInstance selected = ClientVillageData.findBuilding(selectedBuildingId);
        if (!isModalOpen()) {
            if (placingType != null) {
                renderPlacementBar(g, mouseX, mouseY);
            } else if (selected != null) {
                renderSelectedBuildingBar(g, selected, mouseX, mouseY);
                if (showInfoPopup) {
                    renderInfoPopup(g, selected, mouseX, mouseY);
                }
            }
        }

        // 4. Shop / Achievements / Army / Laboratory modal overlay
        if (shopOpen) {
            renderShopModal(g, mouseX, mouseY);
        } else if (achievementsOpen) {
            renderAchievementsModal(g, mouseX, mouseY);
        } else if (armyOpen) {
            renderArmyModal(g, mouseX, mouseY);
        } else if (labOpen) {
            renderLabModal(g, mouseX, mouseY);
        }

        // 5. Top-center toast / hint banner (rendered above backdrop so feedback is visible)
        renderBanner(g);
        if (movingBuildingId != null) {
            Component hint = Component.translatable("gui.clashcraft.move_hint");
            g.drawCenteredString(this.font, hint, this.width / 2, 38, 0xFFFFE58A);
        }

        // 6. Update world raycast target
        if (isModalOpen() || showInfoPopup || isOverUi(mouseX, mouseY)) {
            hoveredBuildingId = null;
            ghostOrigin = null;
            ghostErrorKey = null;
        } else {
            updateWorldCursor(mouseX, mouseY);
        }

        // 7. Tooltip on top
        if (pendingTooltip != null && !pendingTooltip.isEmpty()) {
            g.renderComponentTooltip(this.font, pendingTooltip, mouseX, mouseY);
        }
    }

    // =========================================================================
    // TOP HUD (Clash of Clans 2024 layout)
    // =========================================================================
    private void renderTopLeftProfile(GuiGraphics g, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        String playerName = mc.player != null ? mc.player.getName().getString() : "Chief";
        int thLevel = ClientVillageData.getTownHallLevel();
        int unclaimed = ClientVillageData.getUnclaimedAchievementsCount();

        int x = 8;
        int y = 8;
        int shieldSize = 30;
        int boxW = Math.min(168, Math.max(126, shieldSize + this.font.width(playerName) + 18));
        int boxH = 28;
        Rect profileRect = new Rect(x, y, boxW, shieldSize);
        boolean profHover = !isModalOpen() && profileRect.contains(mouseX, mouseY);

        // Nameplate backing
        CocUiStyle.drawRoundedGradient(g, x + 12, y + 2, boxW - 12, boxH,
                profHover ? 0xDD283444 : 0xCC1E2630,
                profHover ? 0xEE1A222E : 0xDE131820,
                profHover ? 0xFFFFD54F : CocUiStyle.OUTLINE_DARK);
        g.fill(x + 26, y + 3, x + boxW - 2, y + 4, 0x33FFFFFF);

        // Blue/gold CoC shield crest
        CocUiStyle.drawGlossyButton(g, x, y, shieldSize, shieldSize,
                CocUiStyle.BTN_BLUE, CocUiStyle.BTN_BLUE_HOVER, profHover, true);
        if (thLevel > 0) {
            CocUiStyle.drawOutlinedCenteredString(g, this.font, String.valueOf(thLevel), x + shieldSize / 2, y + 11, 0xFFFFF59D);
        } else {
            g.renderItem(ICON_TH, x + (shieldSize - 16) / 2, y + (shieldSize - 16) / 2);
        }

        // Player name + TH level subtitle
        String clippedName = this.font.width(playerName) > boxW - 40
                ? this.font.plainSubstrByWidth(playerName, boxW - 46) + "…"
                : playerName;
        CocUiStyle.drawOutlinedString(g, this.font, clippedName, x + shieldSize + 4, y + 6, 0xFFFFFFFF);
        Component sub = thLevel > 0
                ? Component.translatable("gui.clashcraft.th_short", thLevel)
                : Component.translatable("gui.clashcraft.no_th_short");
        g.drawString(this.font, sub, x + shieldSize + 4, y + 18, thLevel > 0 ? 0xFFFDE68A : 0xFFFCA5A5, true);
        if (!isModalOpen()) {
            dynamicButtons.add(new ClickRegion(profileRect, true, () -> {
                playClick();
                openAchievements();
            }));
        }
        uiBounds.add(profileRect);

        // Compact clickable Achievements button below profile (with red badge when rewards are ready)
        Component achLabel = Component.translatable("gui.clashcraft.achievements");
        int aw = Math.max(96, 22 + this.font.width(achLabel) + 12);
        Rect achRect = new Rect(x + 4, y + shieldSize + 4, aw, 20);
        boolean achHover = !isModalOpen() && achRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, achRect.x, achRect.y, achRect.w, achRect.h,
                unclaimed > 0 ? CocUiStyle.BTN_GOLD : CocUiStyle.BTN_TAB_IDLE,
                unclaimed > 0 ? CocUiStyle.BTN_GOLD_HOVER : CocUiStyle.BTN_TAB_HOVER,
                achHover, true);
        g.renderItem(ICON_STAR, achRect.x + 3, achRect.y + 2);
        CocUiStyle.drawOutlinedString(g, this.font, achLabel.getString(), achRect.x + 21, achRect.y + 6, 0xFFFFFFFF);
        if (unclaimed > 0) {
            CocUiStyle.drawBadge(g, this.font, achRect.x + achRect.w - 2, achRect.y + 2,
                    String.valueOf(unclaimed), 0xFFFF4B4B, 0xFFB91C1C);
        }
        if (!isModalOpen()) {
            dynamicButtons.add(new ClickRegion(achRect, true, () -> {
                playClick();
                openAchievements();
            }));
            if (achHover || profHover) {
                pendingTooltip = List.of(
                        Component.translatable("gui.clashcraft.achievements").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                                .append(Component.literal(" (J)").withStyle(ChatFormatting.GRAY)),
                        Component.translatable("gui.clashcraft.achievements.progress_tip",
                                ClientVillageData.getClaimedAchievementsCount(), VillageAchievement.values().length).withStyle(ChatFormatting.GREEN)
                );
            }
        }
        uiBounds.add(achRect);
    }

    private void renderTopCenterBuilders(GuiGraphics g, int mouseX, int mouseY) {
        int free = ClientVillageData.getBuildersFree();
        int total = ClientVillageData.getBuildersTotal();
        String countStr = free + "/" + total;
        int w = 98;
        int h = 24;
        int x = (this.width - w) / 2;
        int y = 9;

        // Pill body
        CocUiStyle.drawRoundedGradient(g, x + 8, y, w - 8, h, 0xD9241E1A, 0xE615110E, CocUiStyle.OUTLINE_DARK);
        g.fill(x + 12, y + 1, x + w - 4, y + 2, 0x33FFFFFF);

        // Overlapping hammer crest on left
        int crest = 28;
        CocUiStyle.drawGlossyButton(g, x - 4, y - 2, crest, crest, CocUiStyle.BTN_GOLD, CocUiStyle.BTN_GOLD, false, true);
        g.renderItem(ICON_BUILDER, x - 4 + (crest - 16) / 2, y - 2 + (crest - 16) / 2);

        // Label + numeric count
        int textColor = free > 0 ? 0xFFFFFFFF : 0xFFFCA5A5;
        CocUiStyle.drawOutlinedCenteredString(g, this.font, countStr, x + w / 2 + 1, y + 8, textColor);

        // Green "+" button on right edge (opens Shop to Builder's Hut)
        int plusSize = 20;
        Rect plusRect = new Rect(x + w - plusSize - 2, y + 2, plusSize, plusSize);
        boolean plusHover = !isModalOpen() && plusRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, plusRect.x, plusRect.y, plusRect.w, plusRect.h,
                CocUiStyle.BTN_GREEN, CocUiStyle.BTN_GREEN_HOVER, plusHover, true);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, "+", plusRect.x + plusSize / 2, plusRect.y + 6, 0xFFFFFFFF);
        if (!isModalOpen()) {
            dynamicButtons.add(new ClickRegion(plusRect, true, () -> {
                playClick();
                openShopFocused(ShopCategory.RESOURCES, BuildingType.BUILDER_HUT);
            }));
        }
        uiBounds.add(new Rect(x - 4, y - 2, w + 6, crest));

        if (!isModalOpen() && new Rect(x - 4, y - 2, w - plusSize + 2, crest).contains(mouseX, mouseY)) {
            pendingTooltip = List.of(
                    Component.translatable("gui.clashcraft.builders").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal(countStr).withStyle(free > 0 ? ChatFormatting.GREEN : ChatFormatting.RED)
            );
        }
    }

    private void renderTopRightResources(GuiGraphics g, int mouseX, int mouseY) {
        int barW = 128;
        int barH = 18;
        int x = this.width - barW - 12;
        int y = 9;

        // Gold meter
        CocUiStyle.drawResourceMeter(
                g, this.font, x, y, barW, barH,
                ClientVillageData.getGold(), ClientVillageData.getGoldCapacity(),
                0xFFFFE54F, 0xFFD98B0A, 0xFFF5B81D, ICON_GOLD
        );
        Component goldMax = Component.translatable("gui.clashcraft.max_short", ClientVillageData.getGoldCapacity());
        g.drawString(this.font, goldMax, x + 4, y + barH + 1, 0xCCFFF2B2, true);
        uiBounds.add(new Rect(x, y - 3, barW + 6, barH + 11));

        // Elixir meter
        int ey = y + barH + 14;
        CocUiStyle.drawResourceMeter(
                g, this.font, x, ey, barW, barH,
                ClientVillageData.getElixir(), ClientVillageData.getElixirCapacity(),
                0xFFF472F8, 0xFFA21CAF, 0xFFD946EF, ICON_ELIXIR
        );
        Component elixirMax = Component.translatable("gui.clashcraft.max_short", ClientVillageData.getElixirCapacity());
        g.drawString(this.font, elixirMax, x + 4, ey + barH + 1, 0xCCF5D0FE, true);
        uiBounds.add(new Rect(x, ey - 3, barW + 6, barH + 11));

        // Dark elixir is deliberately gated behind its dedicated storage building.
        int dy = ey + barH + 14;
        if (ClientVillageData.getDarkElixirCapacity() > 0L) {
            CocUiStyle.drawResourceMeter(g, this.font, x, dy, barW, barH,
                    ClientVillageData.getDarkElixir(), ClientVillageData.getDarkElixirCapacity(),
                    0xFFB66AE2, 0xFF4A145F, 0xFF742C91, ICON_DARK_ELIXIR);
            Component darkMax = Component.translatable("gui.clashcraft.max_short", ClientVillageData.getDarkElixirCapacity());
            g.drawString(this.font, darkMax, x + 4, dy + barH + 1, 0xFFD9B3F2, true);
            uiBounds.add(new Rect(x, dy - 3, barW + 6, barH + 11));
        }

        // Emeralds counter (CoC gem-style bar, uncapped, earned via achievements)
        int emy = (ClientVillageData.getDarkElixirCapacity() > 0L ? dy : ey) + barH + 15;
        int emW = 94;
        int emX = this.width - emW - 12;
        CocUiStyle.drawEmeraldCounter(g, this.font, emX, emy, emW, 18, ClientVillageData.getEmeralds(), ICON_EMERALD);
        Rect emRect = new Rect(emX, emy - 3, emW + 6, 24);
        if (!isModalOpen() && emRect.contains(mouseX, mouseY)) {
            pendingTooltip = List.of(
                    Component.translatable("gui.clashcraft.emeralds").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    Component.translatable("gui.clashcraft.emeralds.tip").withStyle(ChatFormatting.GRAY)
            );
        }
        uiBounds.add(emRect);

        // Collect all button (when collectors hold resources)
        int collectable = ClientVillageData.getTotalCollectable();
        if (!isModalOpen() && collectable > 0) {
            Component label = Component.translatable("gui.clashcraft.collect_all", collectable);
            int cw = Math.max(106, this.font.width(label) + 18);
            int ch = 22;
            Rect colRect = new Rect(this.width - cw - 10, emy + 24, cw, ch);
            boolean hover = colRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, colRect.x, colRect.y, colRect.w, colRect.h,
                    CocUiStyle.BTN_GREEN, CocUiStyle.BTN_GREEN_HOVER, hover, true);
            CocUiStyle.drawOutlinedCenteredString(g, this.font, label, colRect.x + cw / 2, colRect.y + 6, 0xFFFFFFFF);
            dynamicButtons.add(new ClickRegion(colRect, true, () -> {
                playClick();
                PacketDistributor.sendToServer(CollectAllPayload.INSTANCE);
            }));
            uiBounds.add(colRect);
        }
    }

    // =========================================================================
    // BOTTOM CORNERS (Exit, Center, Help, big CoC 2024 Shop button)
    // =========================================================================
    private void renderBottomLeftControls(GuiGraphics g, int mouseX, int mouseY) {
        int y = this.height - 38;
        int x = 10;

        // Exit button (crimson CoC button)
        Component exitLabel = Component.translatable("gui.clashcraft.exit");
        int ew = Math.max(58, this.font.width(exitLabel) + 16);
        Rect exitRect = new Rect(x, y, ew, 28);
        boolean exitHover = !isModalOpen() && exitRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, exitRect.x, exitRect.y, exitRect.w, exitRect.h,
                CocUiStyle.BTN_RED, CocUiStyle.BTN_RED_HOVER, exitHover, true);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, exitLabel, exitRect.x + ew / 2, exitRect.y + 9, 0xFFFFFFFF);
        if (!isModalOpen()) {
            dynamicButtons.add(new ClickRegion(exitRect, true, () -> {
                playClick();
                onClose();
            }));
        }
        uiBounds.add(exitRect);
        x += ew + 5;

        // Center camera on Town Hall button
        Rect centerRect = new Rect(x, y, 28, 28);
        boolean centerHover = !isModalOpen() && centerRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, centerRect.x, centerRect.y, centerRect.w, centerRect.h,
                CocUiStyle.BTN_BLUE, CocUiStyle.BTN_BLUE_HOVER, centerHover, true);
        g.renderItem(ICON_COMPASS, centerRect.x + 6, centerRect.y + 5);
        if (!isModalOpen()) {
            dynamicButtons.add(new ClickRegion(centerRect, true, () -> {
                playClick();
                RtsCameraController.centerOnVillageOrPlayer(false);
            }));
            if (centerHover) {
                pendingTooltip = List.of(Component.translatable("gui.clashcraft.center").append(" (Space)"));
            }
        }
        uiBounds.add(centerRect);
        x += 33;

        // Compact "Army" training button (once a Barracks or Army Camp is built)
        if (ClientVillageData.hasArmyBuilding()) {
            Component armyLabel = Component.translatable("gui.clashcraft.army");
            int aw = Math.max(66, 24 + this.font.width(armyLabel) + 10);
            Rect armyRect = new Rect(x, y, aw, 28);
            boolean armyHover = !isModalOpen() && armyRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, armyRect.x, armyRect.y, armyRect.w, armyRect.h,
                    CocUiStyle.BTN_PURPLE, CocUiStyle.BTN_PURPLE_HOVER, armyHover, true);
            g.renderItem(ICON_CAMPFIRE, armyRect.x + 5, armyRect.y + 5);
            CocUiStyle.drawOutlinedString(g, this.font, armyLabel.getString(), armyRect.x + 23, armyRect.y + 9, 0xFFFFFFFF);
            String capBadge = ClientVillageData.getArmyUsed() + "/" + ClientVillageData.getArmyCapacity();
            CocUiStyle.drawBadge(g, this.font, armyRect.x + armyRect.w - 4, armyRect.y + 2, capBadge, 0xFF38BDF8, 0xFF0369A1);
            if (!isModalOpen()) {
                dynamicButtons.add(new ClickRegion(armyRect, true, () -> {
                    playClick();
                    openArmy();
                }));
                if (armyHover) {
                    pendingTooltip = List.of(
                            Component.translatable("gui.clashcraft.army").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                                    .append(Component.literal(" (T)").withStyle(ChatFormatting.GRAY)),
                            Component.translatable("gui.clashcraft.army.capacity",
                                    ClientVillageData.getArmyUsed(), ClientVillageData.getArmyCapacity()).withStyle(ChatFormatting.AQUA)
                    );
                }
            }
            uiBounds.add(armyRect);
            x += aw + 5;
        }

        // Compact "Attack!" matchmaking button (once Town Hall exists)
        if (ClientVillageData.getTownHallLevel() >= 1) {
            int armyCount = ClientVillageData.getTotalArmyCount();
            Component atkLabel = Component.translatable("gui.clashcraft.attack");
            int kw = Math.max(68, 24 + this.font.width(atkLabel) + 10);
            Rect atkRect = new Rect(x, y, kw, 28);
            boolean atkHover = !isModalOpen() && atkRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, atkRect.x, atkRect.y, atkRect.w, atkRect.h,
                    CocUiStyle.BTN_ORANGE, CocUiStyle.BTN_ORANGE_HOVER, atkHover, true);
            g.renderItem(ICON_ATTACK, atkRect.x + 5, atkRect.y + 5);
            CocUiStyle.drawOutlinedString(g, this.font, atkLabel.getString(), atkRect.x + 23, atkRect.y + 9, 0xFFFFFFFF);
            if (armyCount > 0) {
                CocUiStyle.drawBadge(g, this.font, atkRect.x + atkRect.w - 4, atkRect.y + 2,
                        String.valueOf(armyCount), 0xFFFACC15, 0xFFB45309);
            }
            if (!isModalOpen()) {
                dynamicButtons.add(new ClickRegion(atkRect, true, () -> {
                    playClick();
                    PacketDistributor.sendToServer(FindBattlePayload.INSTANCE);
                }));
                if (atkHover) {
                    List<Component> tip = new ArrayList<>();
                    tip.add(Component.translatable("gui.clashcraft.attack").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                            .append(Component.literal(" (G)").withStyle(ChatFormatting.GRAY)));
                    tip.add(Component.translatable("gui.clashcraft.attack.tip").withStyle(ChatFormatting.GRAY));
                    if (armyCount <= 0) {
                        tip.add(Component.translatable("msg.clashcraft.err.no_army").withStyle(ChatFormatting.RED));
                    }
                    pendingTooltip = tip;
                }
            }
            uiBounds.add(atkRect);
            x += kw + 5;

            // Compact "Raid" wave trigger button so players can test defenses & CoC mobs
            Rect raidRect = new Rect(x, y, 28, 28);
            boolean raidHover = !isModalOpen() && raidRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, raidRect.x, raidRect.y, 28, 28,
                    CocUiStyle.BTN_ORANGE, CocUiStyle.BTN_ORANGE_HOVER, raidHover, true);
            g.renderItem(ICON_SWORD, raidRect.x + 6, raidRect.y + 5);
            if (!isModalOpen()) {
                dynamicButtons.add(new ClickRegion(raidRect, true, () -> {
                    playClick();
                    PacketDistributor.sendToServer(new StartRaidPayload(0));
                }));
                if (raidHover) {
                    pendingTooltip = List.of(
                            Component.translatable("gui.clashcraft.raid").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                            Component.translatable("gui.clashcraft.raid.tip").withStyle(ChatFormatting.GRAY)
                    );
                }
            }
            uiBounds.add(raidRect);
            x += 33;
        }

        // Subtle "?" help button
        Rect helpRect = new Rect(x, y, 22, 28);
        boolean helpHover = !isModalOpen() && helpRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, helpRect.x, helpRect.y, helpRect.w, helpRect.h,
                CocUiStyle.BTN_TAB_IDLE, CocUiStyle.BTN_TAB_HOVER, helpHover, true);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, "?", helpRect.x + 11, helpRect.y + 9, 0xFFFFFFFF);
        if (helpHover) {
            pendingTooltip = List.of(Component.translatable("gui.clashcraft.hint_controls"));
        }
        uiBounds.add(helpRect);
    }

    private void renderBottomRightShopButton(GuiGraphics g, int mouseX, int mouseY) {
        int w = 82;
        int h = 50;
        int x = this.width - w - 10;
        int y = this.height - h - 10;
        Rect rect = new Rect(x, y, w, h);
        boolean hover = !isModalOpen() && rect.contains(mouseX, mouseY);

        CocUiStyle.drawGlossyButton(g, x, y, w, h, CocUiStyle.BTN_ORANGE, CocUiStyle.BTN_ORANGE_HOVER, hover, true);
        // Large centered chest icon
        CocUiStyle.drawScaledItem(g, ICON_SHOP, x + (w - 24) / 2, y + 6, 1.5F);
        // Bold label
        CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.shop"), x + w / 2, y + h - 15, 0xFFFFFFFF);

        // Red notification badge showing available building types
        int available = ClientVillageData.getAvailableShopCount();
        if (available > 0) {
            CocUiStyle.drawBadge(g, this.font, x + w - 4, y + 3, String.valueOf(available), 0xFFFF4B4B, 0xFFB91C1C);
        }

        if (!isModalOpen()) {
            dynamicButtons.add(new ClickRegion(rect, true, () -> {
                playClick();
                openShop(shopCategory);
            }));
        }
        uiBounds.add(rect);
    }

    // =========================================================================
    // BOTTOM-CENTER: SELECTED BUILDING BAR & INFO POPUP (CoC 2024 style)
    // =========================================================================
    private void renderSelectedBuildingBar(GuiGraphics g, BuildingInstance b, int mouseX, int mouseY) {
        BuildingType type = b.getType();
        int centerX = this.width / 2;
        int btnW = 74;
        int btnH = 44;
        int gap = 6;
        int btnY = this.height - btnH - 12;

        // Floating building title right above the action bar
        List<BuildingInstance> wallBatch = type.isWall() ? getActiveSelectedWalls(b) : List.of();
        boolean multiWall = wallBatch.size() > 1;
        Component title = multiWall
                ? Component.empty()
                        .append(type.getDisplayName())
                        .append(Component.literal(" ×" + wallBatch.size()).withStyle(ChatFormatting.GOLD))
                        .append(" (")
                        .append(Component.translatable("gui.clashcraft.level", b.getLevel()))
                        .append(")")
                : (type.isUpgradeable()
                ? Component.empty()
                        .append(type.getDisplayName())
                        .append(" (")
                        .append(Component.translatable("gui.clashcraft.level", b.getLevel()))
                        .append(")")
                : type.getDisplayName());
        int titleY = btnY - (b.isBusy() ? 32 : 16);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, title, centerX, titleY, 0xFFFFFFFF);


        // If constructing/upgrading, show crisp CoC progress bar
        if (b.isBusy()) {
            long nowTick = ClientVillageData.getEstimatedServerTick();
            float progress = b.getProgress(nowTick);
            int remSec = (int) Math.ceil(b.getRemainingTicks(nowTick) / 20.0);
            int pw = 176;
            int ph = 15;
            int px = centerX - pw / 2;
            int py = btnY - 19;
            CocUiStyle.drawRoundedGradient(g, px, py, pw, ph, 0xDD1F1A15, 0xEE120F0C, CocUiStyle.OUTLINE_DARK);
            int fillW = Math.round((pw - 4) * progress);
            if (fillW > 0) {
                g.fillGradient(px + 2, py + 2, px + 2 + fillW, py + ph - 2, 0xFF7CE83A, 0xFF2E9910);
                g.fill(px + 2, py + 2, px + 2 + fillW, py + 6, 0x44FFFFFF);
            }
            Component status = b.isInitialConstruction()
                    ? Component.translatable("gui.clashcraft.building_status", ClientVillageData.formatDuration(remSec))
                    : Component.translatable("gui.clashcraft.upgrading_status", b.getTargetLevel(), ClientVillageData.formatDuration(remSec));
            CocUiStyle.drawOutlinedCenteredString(g, this.font, status, centerX, py + 4, 0xFFFFFFFF);
            uiBounds.add(new Rect(px, py, pw, ph));
        }

        boolean showCollect = !b.isBusy() && type.isCollector() && b.getStoredWhole() > 0;
        boolean showArmyBtn = !b.isBusy() && b.getLevel() > 0 && (type.isBarracks() || type.isArmyCamp());
        boolean showLabBtn = !b.isBusy() && b.getLevel() > 0 && type.isLaboratory();
        boolean showWallRow = !b.isBusy() && type.isWall() && b.getLevel() > 0;
        List<BuildingInstance> allSameLevelWalls = showWallRow ? findAllWallsOfLevel(b.getLevel()) : List.of();
        boolean showWallAll = showWallRow && multiWall && allSameLevelWalls.size() > wallBatch.size();
        boolean showRotate = !b.isBusy() && b.getLevel() > 0 && BuildingBuilder.isManuallyRotatable(type);
        boolean showUpgrade = !b.isBusy() && type.isUpgradeable();
        boolean showDemolish = !multiWall;
        int count = 1 + (showCollect ? 1 : 0) + (showArmyBtn ? 1 : 0) + (showLabBtn ? 1 : 0)
                + (showWallRow ? 1 : 0) + (showWallAll ? 1 : 0) + (showRotate ? 1 : 0)
                + (showUpgrade ? 1 : 0) + (showDemolish ? 1 : 0);
        int totalW = count * btnW + (count - 1) * gap;
        int startX = centerX - totalW / 2;
        int bx = startX;

        // 1. Info button
        Rect infoRect = new Rect(bx, btnY, btnW, btnH);
        boolean infoHover = !showInfoPopup && infoRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, infoRect.x, infoRect.y, btnW, btnH,
                CocUiStyle.BTN_BLUE, CocUiStyle.BTN_BLUE_HOVER, infoHover, true);
        g.renderItem(ICON_INFO, infoRect.x + (btnW - 16) / 2, infoRect.y + 6);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.info"),
                infoRect.x + btnW / 2, infoRect.y + btnH - 15, 0xFFFFFFFF);
        if (!showInfoPopup) {
            dynamicButtons.add(new ClickRegion(infoRect, true, () -> {
                playClick();
                showInfoPopup = true;
            }));
        }
        uiBounds.add(infoRect);
        bx += btnW + gap;

        if (showRotate) {
            Rect rotateRect = new Rect(bx, btnY, btnW, btnH);
            boolean rotateHover = !showInfoPopup && rotateRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, rotateRect.x, rotateRect.y, btnW, btnH,
                    CocUiStyle.BTN_BLUE, CocUiStyle.BTN_BLUE_HOVER, rotateHover, true);
            g.renderItem(ICON_COMPASS, rotateRect.x + (btnW - 16) / 2, rotateRect.y + 5);
            CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.rotate"),
                    rotateRect.x + btnW / 2, rotateRect.y + btnH - 13, 0xFFFFFFFF);
            UUID rotateId = b.getId();
            if (!showInfoPopup) {
                dynamicButtons.add(new ClickRegion(rotateRect, true, () -> {
                    playClick();
                    PacketDistributor.sendToServer(new RotateBuildingPayload(rotateId, (b.getRotation() + 1) & 3));
                }));
            }
            if (rotateHover) {
                pendingTooltip = List.of(Component.translatable("gui.clashcraft.rotate_building_tip")
                        .withStyle(ChatFormatting.AQUA));
            }
            uiBounds.add(rotateRect);
            bx += btnW + gap;
        }

        // 2. Collect button
        if (showCollect) {
            int stored = b.getStoredWhole();
            boolean isGold = type.producesGold();
            boolean isDark = type.producesDarkElixir();
            Rect colRect = new Rect(bx, btnY, btnW, btnH);
            boolean colHover = !showInfoPopup && colRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, colRect.x, colRect.y, btnW, btnH,
                    isGold ? CocUiStyle.BTN_GOLD : CocUiStyle.BTN_PURPLE,
                    isGold ? CocUiStyle.BTN_GOLD_HOVER : CocUiStyle.BTN_PURPLE_HOVER,
                    colHover, true);
            g.renderItem(isGold ? ICON_GOLD : (isDark ? ICON_DARK_ELIXIR : ICON_ELIXIR), colRect.x + (btnW - 16) / 2, colRect.y + 5);
            CocUiStyle.drawOutlinedCenteredString(g, this.font, "+" + stored, colRect.x + btnW / 2, colRect.y + 22, 0xFFFFFFFF);
            g.drawCenteredString(this.font, Component.translatable("gui.clashcraft.collect_short"),
                    colRect.x + btnW / 2, colRect.y + btnH - 12, 0xFFF5F5F5);
            UUID id = b.getId();
            if (!showInfoPopup) {
                dynamicButtons.add(new ClickRegion(colRect, true, () -> {
                    playClick();
                    PacketDistributor.sendToServer(new CollectResourcePayload(id));
                }));
            }
            uiBounds.add(colRect);
            bx += btnW + gap;
        }

        // 2b. Train / Army / Research action button for army buildings
        if (showArmyBtn) {
            Rect trainRect = new Rect(bx, btnY, btnW, btnH);
            boolean trainHover = !showInfoPopup && trainRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, trainRect.x, trainRect.y, btnW, btnH,
                    CocUiStyle.BTN_PURPLE, CocUiStyle.BTN_PURPLE_HOVER, trainHover, true);
            g.renderItem(type.isBarracks() ? ICON_SWORD : ICON_CAMPFIRE, trainRect.x + (btnW - 16) / 2, trainRect.y + 6);
            CocUiStyle.drawOutlinedCenteredString(g, this.font,
                    Component.translatable(type.isBarracks() ? "gui.clashcraft.train" : "gui.clashcraft.army"),
                    trainRect.x + btnW / 2, trainRect.y + btnH - 15, 0xFFFFFFFF);
            if (!showInfoPopup) {
                dynamicButtons.add(new ClickRegion(trainRect, true, () -> {
                    playClick();
                    openArmy();
                }));
            }
            uiBounds.add(trainRect);
            bx += btnW + gap;
        }
        if (showLabBtn) {
            Rect labRect = new Rect(bx, btnY, btnW, btnH);
            boolean labHover = !showInfoPopup && labRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, labRect.x, labRect.y, btnW, btnH,
                    CocUiStyle.BTN_PURPLE, CocUiStyle.BTN_PURPLE_HOVER, labHover, true);
            g.renderItem(ICON_LAB, labRect.x + (btnW - 16) / 2, labRect.y + 6);
            CocUiStyle.drawOutlinedCenteredString(g, this.font,
                    Component.translatable("gui.clashcraft.research"),
                    labRect.x + btnW / 2, labRect.y + btnH - 15, 0xFFFFFFFF);
            if (!showInfoPopup) {
                dynamicButtons.add(new ClickRegion(labRect, true, () -> {
                    playClick();
                    openLab();
                }));
            }
            uiBounds.add(labRect);
            bx += btnW + gap;
        }

        // 2c. Clash of Clans-style "Select Row" / "Switch Row" / "Select All" buttons for Walls
        if (showWallRow) {
            List<BuildingInstance> rowX = findContiguousWallRow(b, 1, 0);
            List<BuildingInstance> rowZ = findContiguousWallRow(b, 0, 1);
            boolean hasCornerSwitch = multiWall && selectedWallRowAxis != 0 && rowX.size() > 1 && rowZ.size() > 1;
            boolean hasAnyRow = rowX.size() > 1 || rowZ.size() > 1;

            String labelKey = !multiWall
                    ? "gui.clashcraft.wall.select_row"
                    : (hasCornerSwitch ? "gui.clashcraft.wall.switch_row" : "gui.clashcraft.wall.select_one");
            boolean rowBtnEnabled = multiWall || hasAnyRow || allSameLevelWalls.size() > 1;
            int[] rowPal = multiWall ? CocUiStyle.BTN_BLUE : CocUiStyle.BTN_GOLD;
            int[] rowHoverPal = multiWall ? CocUiStyle.BTN_BLUE_HOVER : CocUiStyle.BTN_GOLD_HOVER;

            Rect rowRect = new Rect(bx, btnY, btnW, btnH);
            boolean rowHover = !showInfoPopup && rowRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, rowRect.x, rowRect.y, btnW, btnH,
                    rowPal, rowHoverPal, rowHover && rowBtnEnabled, rowBtnEnabled);
            g.renderItem(ICON_WALL, rowRect.x + (btnW - 16) / 2, rowRect.y + 5);
            CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable(labelKey),
                    rowRect.x + btnW / 2, rowRect.y + btnH - 15, rowBtnEnabled ? 0xFFFFFFFF : 0xFFD4CFC7);
            if (!multiWall && Math.max(rowX.size(), rowZ.size()) > 1) {
                CocUiStyle.drawBadge(g, this.font, rowRect.x + btnW - 4, rowRect.y + 2,
                        "×" + Math.max(rowX.size(), rowZ.size()), 0xFFFACC15, 0xFFB45309);
            }
            if (!showInfoPopup) {
                dynamicButtons.add(new ClickRegion(rowRect, rowBtnEnabled, () -> {
                    playClick();
                    if (!multiWall) {
                        if (hasAnyRow) {
                            boolean pickX = rowX.size() >= rowZ.size();
                            selectWallList(pickX ? rowX : rowZ, b, pickX ? 1 : 2);
                        } else {
                            selectWallList(allSameLevelWalls, b, 0);
                        }
                    } else if (hasCornerSwitch) {
                        boolean nextX = selectedWallRowAxis == 2;
                        selectWallList(nextX ? rowX : rowZ, b, nextX ? 1 : 2);
                    } else {
                        clearWallSelection();
                        selectedWallIds.add(b.getId());
                    }
                }));
                if (rowHover) {
                    List<Component> tip = new ArrayList<>();
                    tip.add(Component.translatable("gui.clashcraft.wall.select_row_tip").withStyle(ChatFormatting.GOLD));
                    tip.add(Component.translatable("gui.clashcraft.wall.shift_tip").withStyle(ChatFormatting.GRAY));
                    pendingTooltip = tip;
                }
            }
            uiBounds.add(rowRect);
            bx += btnW + gap;

            if (showWallAll) {
                Rect allRect = new Rect(bx, btnY, btnW, btnH);
                boolean allHover = !showInfoPopup && allRect.contains(mouseX, mouseY);
                CocUiStyle.drawGlossyButton(g, allRect.x, allRect.y, btnW, btnH,
                        CocUiStyle.BTN_GOLD, CocUiStyle.BTN_GOLD_HOVER, allHover, true);
                g.renderItem(ICON_WALL, allRect.x + (btnW - 16) / 2, allRect.y + 5);
                CocUiStyle.drawOutlinedCenteredString(g, this.font,
                        Component.translatable("gui.clashcraft.wall.select_all", allSameLevelWalls.size()),
                        allRect.x + btnW / 2, allRect.y + btnH - 15, 0xFFFFFFFF);
                if (!showInfoPopup) {
                    dynamicButtons.add(new ClickRegion(allRect, true, () -> {
                        playClick();
                        selectWallList(allSameLevelWalls, b, 0);
                    }));
                    if (allHover) {
                        pendingTooltip = List.of(
                                Component.translatable("gui.clashcraft.wall.select_all_tip", b.getLevel(), allSameLevelWalls.size())
                                        .withStyle(ChatFormatting.YELLOW)
                        );
                    }
                }
                uiBounds.add(allRect);
                bx += btnW + gap;
            }
        }

        // 3. Upgrade button
        if (showUpgrade) {
            Rect upRect = new Rect(bx, btnY, btnW, btnH);
            BuildingLevelStats next = b.getNextStats();
            if (next == null) {
                CocUiStyle.drawGlossyButton(g, upRect.x, upRect.y, btnW, btnH,
                        CocUiStyle.BTN_DISABLED, CocUiStyle.BTN_DISABLED, false, false);
                CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.max_level"),
                        upRect.x + btnW / 2, upRect.y + 17, 0xFFFFE04A);
            } else if (multiWall) {
                int totalSel = wallBatch.size();
                long perG = next.goldCost();
                long perE = next.elixirCost();
                long maxByG = perG > 0 ? ClientVillageData.getGold() / perG : totalSel;
                long maxByE = perE > 0 ? ClientVillageData.getElixir() / perE : totalSel;
                int affordableCount = (int) Math.min(totalSel, Math.min(maxByG, maxByE));
                int batchCount = affordableCount > 0 ? affordableCount : totalSel;
                boolean partial = affordableCount > 0 && affordableCount < totalSel;
                long batchG = perG * batchCount;
                long batchE = perE * batchCount;

                int thLevel = ClientVillageData.getTownHallLevel();
                boolean thOk = thLevel >= next.requiredTownHallLevel();
                boolean builderOk = ClientVillageData.getBuildersFree() > 0;
                boolean afford = affordableCount > 0;
                boolean canUpgrade = thOk && builderOk && afford;
                boolean upHover = !showInfoPopup && upRect.contains(mouseX, mouseY);

                int[] pal = partial ? CocUiStyle.BTN_ORANGE : CocUiStyle.BTN_GREEN;
                int[] hoverPal = partial ? CocUiStyle.BTN_ORANGE_HOVER : CocUiStyle.BTN_GREEN_HOVER;
                CocUiStyle.drawGlossyButton(g, upRect.x, upRect.y, btnW, btnH,
                        pal, hoverPal, upHover && canUpgrade, canUpgrade);
                g.renderItem(ICON_UPGRADE, upRect.x + (btnW - 16) / 2, upRect.y + 4);

                Component topLine = !thOk
                        ? Component.translatable("gui.clashcraft.requires_th", next.requiredTownHallLevel())
                        : formatCompactCost(batchG, batchE);
                int topColor = !thOk ? 0xFFFCA5A5 : (!afford ? 0xFFFF9B9B : (batchG > 0 && batchE == 0 ? COL_GOLD : (batchE > 0 && batchG == 0 ? COL_ELIXIR : 0xFFFFFFFF)));
                CocUiStyle.drawOutlinedCenteredString(g, this.font, topLine, upRect.x + btnW / 2, upRect.y + 21, topColor);
                String sub = partial ? ("×" + affordableCount + " / " + totalSel)
                        : Component.translatable("gui.clashcraft.upgrade_short").getString() + " ×" + totalSel;
                g.drawCenteredString(this.font, sub,
                        upRect.x + btnW / 2, upRect.y + btnH - 12, canUpgrade ? 0xFFFFFFFF : 0xFFD4CFC7);

                if (upHover && !showInfoPopup) {
                    List<Component> tip = new ArrayList<>();
                    tip.add(Component.translatable("gui.clashcraft.wall.upgrade_batch", batchCount, next.level())
                            .withStyle(partial ? ChatFormatting.GOLD : ChatFormatting.GREEN, ChatFormatting.BOLD));
                    tip.add(formatCost(batchG, batchE).copy().withStyle(afford ? ChatFormatting.YELLOW : ChatFormatting.RED)
                            .append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY))
                            .append(Component.translatable("gui.clashcraft.shop.instant").withStyle(ChatFormatting.AQUA)));
                    if (partial) {
                        tip.add(Component.translatable("gui.clashcraft.wall.partial_tip", affordableCount, totalSel)
                                .withStyle(ChatFormatting.GRAY));
                    } else if (!builderOk) {
                        tip.add(Component.translatable("gui.clashcraft.place_invalid_builders").withStyle(ChatFormatting.RED));
                    }
                    pendingTooltip = tip;
                }

                List<UUID> idsToUpgrade = new ArrayList<>(batchCount);
                for (int i = 0; i < batchCount; i++) {
                    idsToUpgrade.add(wallBatch.get(i).getId());
                }
                if (!showInfoPopup) {
                    dynamicButtons.add(new ClickRegion(upRect, true, () -> {
                        playClick();
                        PacketDistributor.sendToServer(new UpgradeWallsPayload(idsToUpgrade));
                    }));
                }
            } else {
                int thLevel = ClientVillageData.getTownHallLevel();
                boolean thOk = thLevel >= next.requiredTownHallLevel();
                boolean builderOk = ClientVillageData.getBuildersFree() > 0;
                boolean afford = ClientVillageData.canAfford(next.goldCost(), next.elixirCost(), 0L, next.darkElixirCost());
                boolean canUpgrade = thOk && builderOk && afford;
                boolean upHover = !showInfoPopup && upRect.contains(mouseX, mouseY);

                CocUiStyle.drawGlossyButton(g, upRect.x, upRect.y, btnW, btnH,
                        CocUiStyle.BTN_GREEN, CocUiStyle.BTN_GREEN_HOVER, upHover && canUpgrade, canUpgrade);
                g.renderItem(ICON_UPGRADE, upRect.x + (btnW - 16) / 2, upRect.y + 4);

                Component topLine = !thOk
                        ? Component.translatable("gui.clashcraft.requires_th", next.requiredTownHallLevel())
                        : formatCompactCost(next.goldCost(), next.elixirCost(), next.darkElixirCost());
                int topColor = !thOk ? 0xFFFCA5A5 : (!afford ? 0xFFFF9B9B
                        : (next.darkElixirCost() > 0 ? 0xFFC084FC
                        : (next.goldCost() > 0 && next.elixirCost() == 0 ? COL_GOLD
                        : (next.elixirCost() > 0 && next.goldCost() == 0 ? COL_ELIXIR : 0xFFFFFFFF))));
                CocUiStyle.drawOutlinedCenteredString(g, this.font, topLine, upRect.x + btnW / 2, upRect.y + 21, topColor);
                g.drawCenteredString(this.font, Component.translatable("gui.clashcraft.upgrade_short"),
                        upRect.x + btnW / 2, upRect.y + btnH - 12, canUpgrade ? 0xFFFFFFFF : 0xFFD4CFC7);

                if (upHover && !showInfoPopup) {
                    int scaledTicks = ClashCraftConfig.scaledBuildTicks(next.buildSeconds());
                    Component timeComp = scaledTicks <= 0
                            ? Component.translatable("gui.clashcraft.shop.instant")
                            : ClientVillageData.formatDuration(Math.max(1, (scaledTicks + 19) / 20));
                    pendingTooltip = List.of(
                            Component.translatable("gui.clashcraft.upgrade", next.level()).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                            formatCost(next.goldCost(), next.elixirCost(), 0L, next.darkElixirCost()).copy().withStyle(afford ? ChatFormatting.YELLOW : ChatFormatting.RED)
                                    .append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY))
                                    .append(timeComp.copy().withStyle(ChatFormatting.AQUA))
                    );
                }

                UUID id = b.getId();
                if (!showInfoPopup) {
                    dynamicButtons.add(new ClickRegion(upRect, true, () -> {
                        playClick();
                        PacketDistributor.sendToServer(new UpgradeBuildingPayload(id));
                    }));
                }
            }
            uiBounds.add(upRect);
            bx += btnW + gap;
        }

        // 4. Demolish / Remove button (hidden during multi-wall selection to prevent accidental mass removal)
        if (showDemolish) {
        boolean confirming = b.getId().equals(demolishConfirmId);
        Rect demRect = new Rect(bx, btnY, btnW, btnH);
        boolean demHover = !showInfoPopup && demRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, demRect.x, demRect.y, btnW, btnH,
                confirming ? CocUiStyle.BTN_RED_HOVER : CocUiStyle.BTN_RED,
                CocUiStyle.BTN_RED_HOVER, demHover, true);
        g.renderItem(ICON_REMOVE, demRect.x + (btnW - 16) / 2, demRect.y + 6);
        CocUiStyle.drawOutlinedCenteredString(g, this.font,
                Component.translatable(confirming ? "gui.clashcraft.demolish_confirm" : "gui.clashcraft.demolish"),
                demRect.x + btnW / 2, demRect.y + btnH - 15, confirming ? 0xFFFFF59D : 0xFFFFFFFF);
        UUID id = b.getId();
        if (!showInfoPopup) {
            dynamicButtons.add(new ClickRegion(demRect, true, () -> {
                playClick();
                if (id.equals(demolishConfirmId)) {
                    demolishConfirmId = null;
                    PacketDistributor.sendToServer(new DemolishBuildingPayload(id));
                } else {
                    demolishConfirmId = id;
                    demolishConfirmExpiresMs = System.currentTimeMillis() + 3200L;
                }
            }));
        }
        uiBounds.add(demRect);
        }
    }

    private void renderInfoPopup(GuiGraphics g, BuildingInstance b, int mouseX, int mouseY) {
        g.fill(0, 0, this.width, this.height, 0x66000000);
        BuildingType type = b.getType();
        int pw = Math.min(270, this.width - 30);
        int innerW = pw - 24;
        List<FormattedCharSequence> desc = this.font.split(type.getDescription(), innerW);
        int extraH = type.isCollector() ? 22 : (type.isDefense() ? 26 : 0);
        int ph = 136 + desc.size() * 10 + extraH;
        int px = (this.width - pw) / 2;
        int py = (this.height - ph) / 2;

        CocUiStyle.drawRoundedGradient(g, px, py, pw, ph, CocUiStyle.SHOP_FRAME_TOP, CocUiStyle.SHOP_FRAME_BOT, CocUiStyle.OUTLINE_DARK);
        CocUiStyle.drawRoundedBox(g, px + 6, py + 28, pw - 12, ph - 34, CocUiStyle.SHOP_BODY_BG, 0xFF3E2D1C);

        Component header = type.isUpgradeable()
                ? Component.empty().append(type.getDisplayName()).append(" • ")
                        .append(Component.translatable("gui.clashcraft.level_of", b.getLevel(), type.getMaxLevel()))
                : type.getDisplayName();
        CocUiStyle.drawOutlinedCenteredString(g, this.font, header, px + pw / 2 - 6, py + 10, 0xFFFFFFFF);

        Rect closeRect = new Rect(px + pw - 24, py + 5, 18, 18);
        boolean closeHover = closeRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, closeRect.x, closeRect.y, 18, 18, CocUiStyle.BTN_RED, CocUiStyle.BTN_RED_HOVER, closeHover, true);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, "×", closeRect.x + 9, closeRect.y + 4, 0xFFFFFFFF);
        dynamicButtons.add(new ClickRegion(closeRect, true, () -> {
            playClick();
            showInfoPopup = false;
        }));

        // Icon stage + stats
        int stageX = px + 14;
        int stageY = py + 36;
        CocUiStyle.drawRoundedGradient(g, stageX, stageY, 44, 44, CocUiStyle.CARD_STAGE_TOP, CocUiStyle.CARD_STAGE_BOT, 0xFF4A7CA5);
        CocUiStyle.drawScaledItem(g, type.getIcon(), stageX + 6, stageY + 6, 2.0F);

        int sx = stageX + 54;
        int sy = stageY + 4;
        BuildingLevelStats stats = b.getCurrentStats();
        g.drawString(this.font, Component.translatable("gui.clashcraft.size", type.getSizeX(), type.getSizeZ()), sx, sy, CocUiStyle.TEXT_DARK_MUTED, false);
        sy += 14;
        if (type == BuildingType.TOWN_HALL) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.th_capacity", stats.goldCapacityBonus()), sx, sy, CocUiStyle.TEXT_DARK, false);
        } else if (type == BuildingType.GOLD_STORAGE) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.capacity_bonus", stats.goldCapacityBonus()), sx, sy, 0xFF8A5A00, false);
        } else if (type == BuildingType.ELIXIR_STORAGE) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.capacity_bonus", stats.elixirCapacityBonus()), sx, sy, 0xFF7E1594, false);
        } else if (type == BuildingType.DARK_ELIXIR_STORAGE) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.capacity_bonus", stats.darkElixirCapacityBonus()), sx, sy, 0xFF742C91, false);
        } else if (type == BuildingType.DARK_ELIXIR_DRILL) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.production", stats.productionPerMinute()), sx, sy, 0xFF742C91, false);
        } else if (type.isBuilderHut()) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.builder_bonus"), sx, sy, 0xFF0E5A8A, false);
            g.drawString(this.font, Component.translatable("gui.clashcraft.no_upgrade"), sx, sy + 13, CocUiStyle.TEXT_DARK_MUTED, false);
        } else if (type.isWall()) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.wall_bonus", Math.max(1, b.getLevel())), sx, sy, CocUiStyle.TEXT_DARK, false);
        } else if (type.isArmyCamp()) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.camp_bonus", stats.housingCapacity()), sx, sy, 0xFF7E1594, false);
        } else if (type.isBarracks()) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.barracks_bonus",
                    TroopType.countUnlockedAt(Math.max(1, b.getLevel())), TroopType.values().length - 2), sx, sy, 0xFF8A5A00, false);
        } else if (type.isLaboratory()) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.lab_bonus", Math.max(1, b.getLevel()) + 1), sx, sy, 0xFF0E5A8A, false);
        } else if (type.isDefense()) {
            Component defensePower = type == BuildingType.AIR_SWEEPER
                    ? Component.translatable("gui.clashcraft.defense_push", String.format(java.util.Locale.ROOT, "%.1f", stats.attackDamage()))
                    : Component.translatable("gui.clashcraft.defense_dmg", Math.round(stats.attackDamage()));
            g.drawString(this.font, defensePower, sx, sy, type == BuildingType.AIR_SWEEPER ? 0xFF0E7490 : 0xFF991B1B, false);
            Component rangeText = stats.minAttackRange() > 0.0
                    ? Component.translatable("gui.clashcraft.defense_range_min",
                            String.format(java.util.Locale.ROOT, "%.1f", stats.minAttackRange()),
                            Math.round(stats.attackRange()))
                    : Component.translatable("gui.clashcraft.defense_range", Math.round(stats.attackRange()));
            g.drawString(this.font, rangeText, sx, sy + 12, 0xFF0E5A8A, false);
            Component targetText = Component.translatable(type.targetsOnlyAir() ? "gui.clashcraft.target_air"
                    : (stats.targetsAir() ? "gui.clashcraft.target_both" : "gui.clashcraft.target_ground"));
            g.drawString(this.font, targetText, sx, sy + 24, CocUiStyle.TEXT_DARK_MUTED, false);
            if (stats.splashRadius() > 0.0) {
                g.drawString(this.font, Component.translatable("gui.clashcraft.defense_splash"), sx, sy + 36, 0xFF7E1594, false);
            }
        } else if (type.isCollector()) {
            int prodPerMin = (int) Math.round(ClashCraftConfig.scaledProductionPerMinute(stats.productionPerMinute()));
            g.drawString(this.font, Component.translatable("gui.clashcraft.production", prodPerMin), sx, sy, CocUiStyle.TEXT_DARK, false);
            sy += 13;
            g.drawString(this.font, Component.translatable("gui.clashcraft.stored", b.getStoredWhole(), stats.internalStorage()),
                    sx, sy, type.producesGold() ? 0xFF8A5A00 : 0xFF7E1594, false);
            float fill = Math.max(0.0F, Math.min(1.0F, (float) b.getStoredWhole() / (float) Math.max(1, stats.internalStorage())));
            int bw = pw - (sx - px) - 14;
            g.fill(sx, sy + 12, sx + bw, sy + 17, 0xFF8A7A63);
            g.fill(sx, sy + 12, sx + Math.round(bw * fill), sy + 17, type.producesGold() ? 0xFFD98B0A : 0xFFA21CAF);
        }

        int dy = stageY + 54 + (type.isCollector() ? 10 : (type.isDefense() ? 14 : 0));
        for (FormattedCharSequence line : desc) {
            g.drawString(this.font, line, px + 14, dy, CocUiStyle.TEXT_DARK_MUTED, false);
            dy += 10;
        }
        uiBounds.add(new Rect(0, 0, this.width, this.height));
    }

    // =========================================================================
    // BOTTOM-CENTER: PLACEMENT BAR
    // =========================================================================
    private void renderPlacementBar(GuiGraphics g, int mouseX, int mouseY) {
        int count = ClientVillageData.countByType(placingType);
        int max = placingType.getMaxCount(ClientVillageData.getTownHallLevel());
        Component label = Component.empty()
                .append(placingType.getDisplayName())
                .append(" (" + count + "/" + max + ")");
        Component btnText = Component.translatable(placingType.isWall() ? "gui.clashcraft.done" : "gui.clashcraft.cancel");

        int cancelW = Math.max(66, this.font.width(btnText) + 18);
        int barW = Math.max(190, 36 + this.font.width(label) + cancelW + 14);
        int barH = 34;
        int bx = (this.width - barW) / 2;
        int by = this.height - barH - 18;

        CocUiStyle.drawRoundedGradient(g, bx, by, barW, barH, 0xE62E2419, 0xF01C150E, CocUiStyle.OUTLINE_DARK);
        g.renderItem(placingType.getIcon(), bx + 8, by + 9);
        CocUiStyle.drawOutlinedString(g, this.font, label.getString(), bx + 28, by + 13, 0xFFFFFFFF);

        Rect cancelRect = new Rect(bx + barW - cancelW - 6, by + 5, cancelW, 24);
        boolean hover = cancelRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, cancelRect.x, cancelRect.y, cancelW, 24,
                CocUiStyle.BTN_RED, CocUiStyle.BTN_RED_HOVER, hover, true);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, btnText, cancelRect.x + cancelW / 2, cancelRect.y + 7, 0xFFFFFFFF);
        dynamicButtons.add(new ClickRegion(cancelRect, true, () -> {
            playClick();
            cancelPlacement();
        }));
        uiBounds.add(new Rect(bx, by, barW, barH));

        Component hint = Component.translatable(placingType.isWall() ? "gui.clashcraft.hint_placing_wall" : "gui.clashcraft.hint_placing");
        CocUiStyle.drawOutlinedCenteredString(g, this.font, hint, this.width / 2, by + barH + 4, 0xFFE6DDD0);
    }

    // =========================================================================
    // CLASH OF CLANS 2024 SHOP MODAL
    // =========================================================================
    private void renderShopModal(GuiGraphics g, int mouseX, int mouseY) {
        // Soft backdrop dim
        g.fill(0, 0, this.width, this.height, 0x7A000000);

        int pw = Math.min(this.width - 20, 610);
        int ph = Math.min(this.height - 56, 250);
        int px = (this.width - pw) / 2;
        int py = (this.height - ph) / 2 + 14;
        this.shopPanelRect = new Rect(px, py, pw, ph);
        uiBounds.add(new Rect(0, 0, this.width, this.height));

        // Outer wooden CoC frame
        CocUiStyle.drawRoundedGradient(g, px, py, pw, ph, CocUiStyle.SHOP_FRAME_TOP, CocUiStyle.SHOP_FRAME_BOT, CocUiStyle.OUTLINE_DARK);
        g.fill(px + 3, py + 1, px + pw - 3, py + 2, 0x44FFFFFF);

        // Header title
        CocUiStyle.drawOutlinedString(g, this.font, Component.translatable("gui.clashcraft.shop.title").getString(), px + 14, py + 10, 0xFFFFE57F);

        // Compact resource pills inside Shop header
        int resRight = px + pw - 36;
        String emStr = String.valueOf(ClientVillageData.getEmeralds());
        int emW = 24 + this.font.width(emStr);
        CocUiStyle.drawRoundedBox(g, resRight - emW, py + 6, emW, 18, 0xAA0F2418, CocUiStyle.OUTLINE_DARK);
        g.renderItem(ICON_EMERALD, resRight - emW + 2, py + 7);
        g.drawString(this.font, emStr, resRight - emW + 19, py + 11, COL_EMERALD, true);

        int elRight = resRight - emW - 5;
        if (ClientVillageData.getDarkElixirCapacity() > 0L) {
            String darkStr = String.valueOf(ClientVillageData.getDarkElixir());
            int darkW = 24 + this.font.width(darkStr);
            CocUiStyle.drawRoundedBox(g, elRight - darkW, py + 6, darkW, 18, 0xAA21112A, CocUiStyle.OUTLINE_DARK);
            g.renderItem(ICON_DARK_ELIXIR, elRight - darkW + 2, py + 7);
            g.drawString(this.font, darkStr, elRight - darkW + 19, py + 11, 0xFFC58BE8, true);
            elRight -= darkW + 5;
        }
        String elStr = String.valueOf(ClientVillageData.getElixir());
        int elW = 24 + this.font.width(elStr);
        CocUiStyle.drawRoundedBox(g, elRight - elW, py + 6, elW, 18, 0xAA1F161D, CocUiStyle.OUTLINE_DARK);
        g.renderItem(ICON_ELIXIR, elRight - elW + 2, py + 7);
        g.drawString(this.font, elStr, elRight - elW + 19, py + 11, COL_ELIXIR, true);

        int goRight = elRight - elW - 5;
        String goStr = String.valueOf(ClientVillageData.getGold());
        int goW = 24 + this.font.width(goStr);
        CocUiStyle.drawRoundedBox(g, goRight - goW, py + 6, goW, 18, 0xAA211B0F, CocUiStyle.OUTLINE_DARK);
        g.renderItem(ICON_GOLD, goRight - goW + 2, py + 7);
        g.drawString(this.font, goStr, goRight - goW + 19, py + 11, COL_GOLD, true);

        // Red glossy close button
        Rect closeRect = new Rect(px + pw - 28, py + 5, 22, 20);
        boolean closeHover = closeRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, closeRect.x, closeRect.y, 22, 20, CocUiStyle.BTN_RED, CocUiStyle.BTN_RED_HOVER, closeHover, true);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, "×", closeRect.x + 11, closeRect.y + 5, 0xFFFFFFFF);
        dynamicButtons.add(new ClickRegion(closeRect, true, () -> {
            playClick();
            shopOpen = false;
        }));

        // Category tabs
        int tabY = py + 30;
        int tabX = px + 12;
        int tabH = 22;
        for (ShopCategory cat : ShopCategory.values()) {
            Component label = cat.getDisplayName();
            int avail = ClientVillageData.getAvailableShopCount(cat);
            int tw = Math.max(68, this.font.width(label) + (avail > 0 ? 30 : 20));
            Rect tabRect = new Rect(tabX, tabY, tw, tabH);
            boolean active = cat == shopCategory;
            boolean hover = !active && tabRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, tabRect.x, tabRect.y, tw, tabH,
                    active ? CocUiStyle.BTN_TAB_ACTIVE : CocUiStyle.BTN_TAB_IDLE,
                    CocUiStyle.BTN_TAB_HOVER, hover, true);
            if (active) {
                g.drawString(this.font, label, tabRect.x + 10, tabRect.y + 7, CocUiStyle.TEXT_DARK, false);
            } else {
                CocUiStyle.drawOutlinedString(g, this.font, label.getString(), tabRect.x + 10, tabRect.y + 6, 0xFFF5EFE6);
            }
            if (avail > 0) {
                CocUiStyle.drawBadge(g, this.font, tabRect.x + tw - 10, tabRect.y + tabH / 2, String.valueOf(avail), 0xFFFF4B4B, 0xFFB91C1C);
            }
            ShopCategory targetCat = cat;
            dynamicButtons.add(new ClickRegion(tabRect, true, () -> {
                playClick();
                shopCategory = targetCat;
                shopScroll = 0;
            }));
            tabX += tw + 5;
        }

        // Warm parchment body tray
        int bodyX = px + 8;
        int bodyY = tabY + tabH - 2;
        int bodyW = pw - 16;
        int bodyH = ph - (bodyY - py) - 20;
        CocUiStyle.drawRoundedBox(g, bodyX, bodyY, bodyW, bodyH, CocUiStyle.SHOP_BODY_BG, 0xFF3A2918);
        g.fill(bodyX + 4, bodyY + 4, bodyX + bodyW - 4, bodyY + bodyH - 4, CocUiStyle.SHOP_BODY_INNER);

        if (shopCategory == ShopCategory.SKINS) {
            renderBaseSkinCards(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
            g.drawCenteredString(this.font, Component.translatable("gui.clashcraft.skins.footer"),
                    px + pw / 2, py + ph - 14, 0xE6F0E4CE);
            return;
        }

        // Build filtered + sorted card list (available first, maxed/locked last)
        List<BuildingType> items = getSortedShopItems(shopCategory);
        int totalCardsW = items.size() * SHOP_CARD_W + Math.max(0, items.size() - 1) * SHOP_CARD_GAP;
        int viewPad = 14;
        int viewX = bodyX + viewPad;
        int viewY = bodyY + 6;
        int viewW = bodyW - viewPad * 2;
        int viewH = bodyH - 12;
        this.shopMaxScroll = Math.max(0, totalCardsW - viewW);
        this.shopScroll = Mth.clamp(this.shopScroll, 0, this.shopMaxScroll);

        int cardY = viewY + Math.max(0, (viewH - SHOP_CARD_H) / 2);
        int cardH = Math.min(SHOP_CARD_H, viewH);
        int thLevel = ClientVillageData.getTownHallLevel();

        g.enableScissor(viewX, viewY, viewX + viewW, viewY + viewH);
        try {
            int startX = viewX - shopScroll + (totalCardsW < viewW ? (viewW - totalCardsW) / 2 : 0);
            for (int i = 0; i < items.size(); i++) {
                BuildingType type = items.get(i);
                int cx = startX + i * (SHOP_CARD_W + SHOP_CARD_GAP);
                if (cx + SHOP_CARD_W < viewX || cx > viewX + viewW) {
                    continue;
                }
                renderShopCard(g, type, cx, cardY, SHOP_CARD_W, cardH, thLevel, viewX, viewX + viewW, mouseX, mouseY);
            }
        } finally {
            g.disableScissor();
        }

        // Left / Right scroll arrows when overflowing
        if (shopMaxScroll > 0) {
            int arrowW = 18;
            int arrowH = 44;
            int arrowY = bodyY + (bodyH - arrowH) / 2;
            if (shopScroll > 0) {
                Rect leftRect = new Rect(bodyX + 2, arrowY, arrowW, arrowH);
                boolean lh = leftRect.contains(mouseX, mouseY);
                CocUiStyle.drawGlossyButton(g, leftRect.x, leftRect.y, arrowW, arrowH,
                        CocUiStyle.BTN_ORANGE, CocUiStyle.BTN_ORANGE_HOVER, lh, true);
                CocUiStyle.drawOutlinedCenteredString(g, this.font, "<", leftRect.x + arrowW / 2, leftRect.y + 17, 0xFFFFFFFF);
                dynamicButtons.add(new ClickRegion(leftRect, true, () -> {
                    playClick();
                    shopScroll = Math.max(0, shopScroll - (SHOP_CARD_W + SHOP_CARD_GAP));
                }));
            }
            if (shopScroll < shopMaxScroll) {
                Rect rightRect = new Rect(bodyX + bodyW - arrowW - 2, arrowY, arrowW, arrowH);
                boolean rh = rightRect.contains(mouseX, mouseY);
                CocUiStyle.drawGlossyButton(g, rightRect.x, rightRect.y, arrowW, arrowH,
                        CocUiStyle.BTN_ORANGE, CocUiStyle.BTN_ORANGE_HOVER, rh, true);
                CocUiStyle.drawOutlinedCenteredString(g, this.font, ">", rightRect.x + arrowW / 2, rightRect.y + 17, 0xFFFFFFFF);
                dynamicButtons.add(new ClickRegion(rightRect, true, () -> {
                    playClick();
                    shopScroll = Math.min(shopMaxScroll, shopScroll + (SHOP_CARD_W + SHOP_CARD_GAP));
                }));
            }
        }

        // Footer hint
        g.drawCenteredString(this.font, Component.translatable("gui.clashcraft.shop.footer"),
                px + pw / 2, py + ph - 14, 0xE6F0E4CE);
    }

    private void renderBaseSkinCards(GuiGraphics g, int bodyX, int bodyY, int bodyW, int bodyH, int mouseX, int mouseY) {
        int viewX = bodyX + 14;
        int viewY = bodyY + 6;
        int viewW = bodyW - 28;
        int viewH = bodyH - 12;
        int cardW = 110;
        int cardH = Math.min(SHOP_CARD_H, viewH);
        int gap = SHOP_CARD_GAP;
        int totalW = BaseSkin.values().length * cardW + (BaseSkin.values().length - 1) * gap;
        shopMaxScroll = Math.max(0, totalW - viewW);
        shopScroll = Mth.clamp(shopScroll, 0, shopMaxScroll);
        int startX = viewX - shopScroll + (totalW < viewW ? (viewW - totalW) / 2 : 0);
        int cardY = viewY + Math.max(0, (viewH - cardH) / 2);

        g.enableScissor(viewX, viewY, viewX + viewW, viewY + viewH);
        try {
            for (int i = 0; i < BaseSkin.values().length; i++) {
                BaseSkin skin = BaseSkin.values()[i];
                int x = startX + i * (cardW + gap);
                if (x + cardW < viewX || x > viewX + viewW) continue;
                boolean unlocked = ClientVillageData.hasBaseSkin(skin.getId());
                boolean active = ClientVillageData.getBaseSkin() == skin;
                Rect card = new Rect(x, cardY, cardW, cardH);
                boolean hover = card.contains(mouseX, mouseY);
                CocUiStyle.drawRoundedGradient(g, x, cardY, cardW, cardH,
                        hover ? 0xFFFFF9E8 : CocUiStyle.CARD_BG_TOP, CocUiStyle.CARD_BG_BOT,
                        active ? 0xFF47A96B : (hover ? 0xFFD98B0A : 0xFF4A3621));
                g.drawCenteredString(this.font, Component.translatable("gui.clashcraft.skin." + skin.getId()),
                        x + cardW / 2, cardY + 8, CocUiStyle.TEXT_DARK);

                int previewX = x + 19;
                int previewY = cardY + 29;
                int tile = 17;
                g.fill(previewX, previewY, previewX + tile, previewY + tile, skin.getPreviewA());
                g.fill(previewX + tile, previewY, previewX + tile * 2, previewY + tile, skin.getPreviewB());
                g.fill(previewX, previewY + tile, previewX + tile, previewY + tile * 2, skin.getPreviewB());
                g.fill(previewX + tile, previewY + tile, previewX + tile * 2, previewY + tile * 2, skin.getPreviewA());
                g.fill(previewX - 3, previewY + tile * 2, previewX + tile * 2 + 3, previewY + tile * 2 + 5, skin.getPreviewB());
                g.fill(previewX - 3, previewY - 3, previewX + tile * 2 + 3, previewY, 0xFF56483B);
                g.fill(previewX - 3, previewY, previewX, previewY + tile * 2, 0xFF56483B);
                g.fill(previewX + tile * 2, previewY, previewX + tile * 2 + 3, previewY + tile * 2, 0xFF56483B);

                List<net.minecraft.util.FormattedCharSequence> desc = this.font.split(
                        Component.translatable("gui.clashcraft.skin." + skin.getId() + ".desc"), cardW - 12);
                int dy = cardY + 70;
                for (int line = 0; line < Math.min(2, desc.size()); line++) {
                    g.drawCenteredString(this.font, desc.get(line), x + cardW / 2, dy + line * 10, 0xFF5E5142);
                }

                String buttonLabel;
                boolean canClick = true;
                if (active) {
                    buttonLabel = Component.translatable("gui.clashcraft.skin.active").getString();
                } else if (unlocked) {
                    buttonLabel = Component.translatable("gui.clashcraft.skin.apply").getString();
                } else {
                    buttonLabel = "◆ " + skin.getEmeraldCost();
                    canClick = ClientVillageData.getEmeralds() >= skin.getEmeraldCost();
                }
                int btnY = cardY + cardH - 31;
                Rect btn = new Rect(x + 7, btnY, cardW - 14, 23);
                CocUiStyle.drawGlossyButton(g, btn.x, btn.y, btn.w, btn.h,
                        canClick ? CocUiStyle.BTN_ORANGE : CocUiStyle.BTN_TAB_IDLE,
                        CocUiStyle.BTN_ORANGE_HOVER, hover && canClick, true);
                CocUiStyle.drawOutlinedCenteredString(g, this.font, buttonLabel, btn.x + btn.w / 2, btn.y + 7,
                        0xFFFFFFFF);
                if (canClick && !active) {
                    dynamicButtons.add(new ClickRegion(btn, true, () -> {
                        playClick();
                        PacketDistributor.sendToServer(new SelectBaseSkinPayload(skin.getId()));
                    }));
                }
            }
        } finally {
            g.disableScissor();
        }
        if (shopMaxScroll > 0) {
            int arrowY = bodyY + (bodyH - 34) / 2;
            if (shopScroll > 0) {
                Rect left = new Rect(bodyX + 2, arrowY, 18, 34);
                CocUiStyle.drawGlossyButton(g, left.x, left.y, left.w, left.h, CocUiStyle.BTN_ORANGE, CocUiStyle.BTN_ORANGE_HOVER,
                        left.contains(mouseX, mouseY), true);
                CocUiStyle.drawOutlinedCenteredString(g, this.font, "<", left.x + 9, left.y + 12, 0xFFFFFFFF);
                dynamicButtons.add(new ClickRegion(left, true, () -> shopScroll = Math.max(0, shopScroll - cardW - gap)));
            }
            if (shopScroll < shopMaxScroll) {
                Rect right = new Rect(bodyX + bodyW - 20, arrowY, 18, 34);
                CocUiStyle.drawGlossyButton(g, right.x, right.y, right.w, right.h, CocUiStyle.BTN_ORANGE, CocUiStyle.BTN_ORANGE_HOVER,
                        right.contains(mouseX, mouseY), true);
                CocUiStyle.drawOutlinedCenteredString(g, this.font, ">", right.x + 9, right.y + 12, 0xFFFFFFFF);
                dynamicButtons.add(new ClickRegion(right, true, () -> shopScroll = Math.min(shopMaxScroll, shopScroll + cardW + gap)));
            }
        }
    }

    private void renderShopCard(
            GuiGraphics g, BuildingType type,
            int x, int y, int w, int h,
            int thLevel, int clipLeft, int clipRight,
            int mouseX, int mouseY
    ) {
        int count = ClientVillageData.countByType(type);
        int max = type.getMaxCount(thLevel);
        boolean needsTh = type != BuildingType.TOWN_HALL && thLevel < 1;
        boolean atLimit = !needsTh && count >= max;
        boolean available = !needsTh && !atLimit;
        long gCost = type.getBuildGoldCost(count);
        long eCost = type.getBuildElixirCost(count);
        long emCost = type.getBuildEmeraldCost(count);
        long darkCost = type.getBuildDarkElixirCost(count);
        boolean afford = ClientVillageData.canAfford(gCost, eCost, emCost, darkCost);
        boolean builderOk = !type.requiresFreeBuilderToPlace() || ClientVillageData.getBuildersFree() > 0;
        BuildingLevelStats lv1 = type.getStats(1);

        int rx0 = Math.max(x, clipLeft);
        int rx1 = Math.min(x + w, clipRight);
        Rect clippedRect = new Rect(rx0, y, Math.max(0, rx1 - rx0), h);
        boolean hover = available && clippedRect.contains(mouseX, mouseY);

        // Card shell
        int bgTop = available ? (hover ? 0xFFFFFFFF : CocUiStyle.CARD_BG_TOP) : CocUiStyle.CARD_BG_LOCKED;
        int bgBot = available ? CocUiStyle.CARD_BG_BOT : 0xFFB8B0A4;
        CocUiStyle.drawRoundedGradient(g, x, y, w, h, bgTop, bgBot, hover ? 0xFFD98B0A : 0xFF4A3621);

        // Sky-blue showcase box
        int stageH = Math.max(46, h - 84);
        int stageX = x + 6;
        int stageY = y + 6;
        int stageW = w - 12;
        CocUiStyle.drawRoundedGradient(g, stageX, stageY, stageW, stageH,
                available ? CocUiStyle.CARD_STAGE_TOP : CocUiStyle.CARD_STAGE_LOCKED,
                available ? CocUiStyle.CARD_STAGE_BOT : 0xFF7B838A,
                0xFF4F7594);

        // Big 2x scaled item icon centered on stage
        CocUiStyle.drawScaledItem(g, type.getIcon(), stageX + (stageW - 32) / 2, stageY + (stageH - 32) / 2 + 2, 2.0F);

        // Build time pill in top-left of showcase
        int scaledTicks = ClashCraftConfig.scaledBuildTicks(lv1.buildSeconds());
        Component timeComp = scaledTicks <= 0
                ? Component.translatable("gui.clashcraft.shop.instant")
                : ClientVillageData.formatDuration(Math.max(1, (scaledTicks + 19) / 20));
        int tw = this.font.width(timeComp) + 6;
        g.fill(stageX + 2, stageY + 2, stageX + 2 + tw, stageY + 12, 0xB818222B);
        g.drawString(this.font, timeComp, stageX + 5, stageY + 3, scaledTicks <= 0 ? 0xFF86EFAC : 0xFFFFFFFF, false);

        // Name
        String name = type.getDisplayName().getString();
        if (this.font.width(name) > w - 10) {
            name = this.font.plainSubstrByWidth(name, w - 16) + "…";
        }
        int nameY = stageY + stageH + 6;
        g.drawString(this.font, name, x + (w - this.font.width(name)) / 2, nameY, CocUiStyle.TEXT_DARK, false);

        // Built counter
        Component builtComp = Component.translatable("gui.clashcraft.shop.built", count, max);
        g.drawString(this.font, builtComp, x + (w - this.font.width(builtComp)) / 2, nameY + 12,
                atLimit ? 0xFF991B1B : CocUiStyle.TEXT_DARK_MUTED, false);

        // Bottom glossy Buy / Price / Status button
        int btnX = x + 6;
        int btnY = y + h - 30;
        int btnW = w - 12;
        int btnH = 24;
        boolean canClickBuy = available && afford && builderOk;
        CocUiStyle.drawGlossyButton(g, btnX, btnY, btnW, btnH,
                available ? (afford ? CocUiStyle.BTN_GREEN : CocUiStyle.BTN_DISABLED) : CocUiStyle.BTN_DISABLED,
                CocUiStyle.BTN_GREEN_HOVER, hover && canClickBuy, available && afford);

        if (needsTh) {
            CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.need_th_first"),
                    x + w / 2, btnY + 7, 0xFFFCA5A5);
        } else if (max <= 0) {
            CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.requires_th", type.getUnlockTownHallLevel()),
                    x + w / 2, btnY + 7, 0xFFFCA5A5);
        } else if (atLimit) {
            CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.shop.maxed"),
                    x + w / 2, btnY + 7, 0xFFE5E0D8);
        } else if (gCost <= 0 && eCost <= 0 && emCost <= 0 && darkCost <= 0) {
            CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.free"),
                    x + w / 2, btnY + 7, 0xFFFFFFFF);
        } else {
            Component price = formatCost(gCost, eCost, emCost, darkCost);
            int pColor = !afford ? 0xFFFF8A8A
                    : (emCost > 0 ? COL_EMERALD
                    : (darkCost > 0 ? 0xFFC084FC
                    : (gCost > 0 && eCost == 0 ? 0xFFFFF59D
                    : (eCost > 0 && gCost == 0 ? 0xFFF5D0FE : 0xFFFFFFFF))));
            CocUiStyle.drawOutlinedCenteredString(g, this.font, price, x + w / 2, btnY + 7, pColor);
        }

        if (clippedRect.w > 0) {
            dynamicButtons.add(new ClickRegion(clippedRect, true, () -> onShopCardClicked(type)));
            if (clippedRect.contains(mouseX, mouseY)) {
                List<Component> tip = new ArrayList<>();
                tip.add(type.getDisplayName().copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                tip.add(type.getDescription().copy().withStyle(ChatFormatting.GRAY));
                tip.add(Component.translatable("gui.clashcraft.size", type.getSizeX(), type.getSizeZ()).withStyle(ChatFormatting.DARK_GRAY));
                if (type.isBuilderHut()) {
                    tip.add(Component.translatable("gui.clashcraft.builder_bonus").withStyle(ChatFormatting.AQUA));
                    if (emCost > 0 && !afford) {
                        tip.add(Component.translatable("gui.clashcraft.emeralds.tip").withStyle(ChatFormatting.GREEN));
                    }
                } else if (type.isDefense()) {
                    Component rangeComp = lv1.minAttackRange() > 0.0
                            ? Component.translatable("gui.clashcraft.defense_range_min",
                                    String.format(java.util.Locale.ROOT, "%.1f", lv1.minAttackRange()),
                                    Math.round(lv1.attackRange()))
                            : Component.translatable("gui.clashcraft.defense_range", Math.round(lv1.attackRange()));
                    Component power = type == BuildingType.AIR_SWEEPER
                            ? Component.translatable("gui.clashcraft.defense_push", String.format(java.util.Locale.ROOT, "%.1f", lv1.attackDamage()))
                            : Component.translatable("gui.clashcraft.defense_dmg", Math.round(lv1.attackDamage()));
                    tip.add(power.withStyle(type == BuildingType.AIR_SWEEPER ? ChatFormatting.AQUA : ChatFormatting.RED)
                            .append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY))
                            .append(rangeComp.copy().withStyle(ChatFormatting.AQUA)));
                    String targetKey = type.targetsOnlyAir() ? "gui.clashcraft.target_air"
                            : (lv1.targetsAir() ? "gui.clashcraft.target_both" : "gui.clashcraft.target_ground");
                    tip.add(Component.translatable(targetKey).withStyle(ChatFormatting.YELLOW));
                    if (lv1.splashRadius() > 0.0) {
                        tip.add(Component.translatable("gui.clashcraft.defense_splash").withStyle(ChatFormatting.LIGHT_PURPLE));
                    }
                }
                if (available && !builderOk) {
                    tip.add(Component.translatable("gui.clashcraft.place_invalid_builders").withStyle(ChatFormatting.RED));
                }
                pendingTooltip = tip;
            }
        }
    }

    private void onShopCardClicked(BuildingType type) {
        int thLevel = ClientVillageData.getTownHallLevel();
        int count = ClientVillageData.countByType(type);
        int max = type.getMaxCount(thLevel);
        if (type != BuildingType.TOWN_HALL && thLevel < 1) {
            ClientVillageData.pushFeedback("msg.clashcraft.err.need_th", List.of(), true);
            return;
        }
        if (max <= 0) {
            ClientVillageData.pushFeedback("msg.clashcraft.err.th_level", List.of(String.valueOf(type.getUnlockTownHallLevel())), true);
            return;
        }
        if (count >= max) {
            ClientVillageData.pushFeedback("msg.clashcraft.err.limit", List.of("key:building.clashcraft." + type.getId()), true);
            return;
        }
        long gCost = type.getBuildGoldCost(count);
        long eCost = type.getBuildElixirCost(count);
        long emCost = type.getBuildEmeraldCost(count);
        long darkCost = type.getBuildDarkElixirCost(count);
        if (!ClientVillageData.canAfford(gCost, eCost, emCost, darkCost)) {
            ClientVillageData.pushFeedback(emCost > 0 ? "msg.clashcraft.err.no_emeralds" : "msg.clashcraft.err.no_resources", List.of(), true);
            return;
        }
        if (type.requiresFreeBuilderToPlace() && ClientVillageData.getBuildersFree() <= 0) {
            ClientVillageData.pushFeedback("msg.clashcraft.err.no_builder", List.of(
                    String.valueOf(ClientVillageData.getBuildersBusy()),
                    String.valueOf(ClientVillageData.getBuildersTotal())
            ), true);
            return;
        }
        playClick();
        shopOpen = false;
        showInfoPopup = false;
        selectedBuildingId = null;
        clearWallSelection();
        demolishConfirmId = null;
        placingType = type;
    }

    private List<BuildingType> getSortedShopItems(ShopCategory filter) {
        int thLevel = ClientVillageData.getTownHallLevel();
        List<BuildingType> list = new ArrayList<>();
        for (BuildingType t : BuildingType.values()) {
            if (t == BuildingType.TOWN_HALL) {
                continue; // Town Hall is crafted and placed directly in the world
            }
            if (t.matchesCategory(filter)) {
                list.add(t);
            }
        }
        list.sort(Comparator.comparingInt((BuildingType t) -> {
            boolean needsTh = t != BuildingType.TOWN_HALL && thLevel < 1;
            boolean atLimit = !needsTh && ClientVillageData.countByType(t) >= t.getMaxCount(thLevel);
            if (t == BuildingType.TOWN_HALL && !atLimit) return 0;
            if (!needsTh && !atLimit) return 1;
            if (needsTh) return 2;
            return 3;
        }).thenComparingInt(Enum::ordinal));
        return list;
    }

    private void openShop(ShopCategory category) {
        closeAllModals();
        this.shopCategory = category;
        this.shopScroll = 0;
        this.shopOpen = true;
        this.showInfoPopup = false;
        cancelPlacement();
    }

    private void openAchievements() {
        closeAllModals();
        this.achScroll = 0;
        this.achievementsOpen = true;
        this.showInfoPopup = false;
        cancelPlacement();
    }

    private void openArmy() {
        closeAllModals();
        this.armyHeroesTab = false;
        this.armyOpen = true;
        this.showInfoPopup = false;
        cancelPlacement();
    }

    private void openLab() {
        closeAllModals();
        this.labOpen = true;
        this.showInfoPopup = false;
        cancelPlacement();
    }

    // =========================================================================
    // ARMY (BARRACKS TRAINING & CAMP OVERVIEW) MODAL
    // =========================================================================
    private void renderArmyModal(GuiGraphics g, int mouseX, int mouseY) {
        g.fill(0, 0, this.width, this.height, 0x88000000);
        long nowTick = ClientVillageData.getEstimatedServerTick();
        TroopType[] allTroops = TroopType.values();
        TroopType[] troops = java.util.Arrays.stream(allTroops)
                .filter(t -> t.isHero() == armyHeroesTab)
                .toArray(TroopType[]::new);
        int cardGap = troops.length > 4 ? 6 : 8;
        int availW = Math.max(240, this.width - 44);
        int maxCardW = armyHeroesTab ? 180 : 112;
        int cardW = Math.max(60, Math.min(maxCardW, (availW - 24 - cardGap * (troops.length - 1)) / troops.length));
        int pw = Math.min(this.width - 16, cardW * troops.length + cardGap * (troops.length - 1) + 24);
        int ph = Math.min(this.height - 28, 294);
        int px = (this.width - pw) / 2;
        int py = (this.height - ph) / 2;
        this.armyPanelRect = new Rect(px, py, pw, ph);

        CocUiStyle.drawRoundedGradient(g, px, py, pw, ph, CocUiStyle.SHOP_FRAME_TOP, CocUiStyle.SHOP_FRAME_BOT, CocUiStyle.OUTLINE_DARK);
        CocUiStyle.drawRoundedBox(g, px + 8, py + 32, pw - 16, ph - 40, CocUiStyle.SHOP_BODY_BG, 0xFF3E2D1C);

        int used = ClientVillageData.getArmyUsed();
        int cap = ClientVillageData.getArmyCapacity();
        int qSpace = ClientVillageData.getQueueHousing();
        int barracksCount = ClientVillageData.getCompletedBarracksCount();
        Component title = qSpace > 0
                ? Component.translatable("gui.clashcraft.army.title_queue", used, cap, qSpace)
                : Component.translatable("gui.clashcraft.army.title", used, cap);
        CocUiStyle.drawOutlinedString(g, this.font, title.getString(), px + 14, py + 11, 0xFFFFFFFF);
        if (barracksCount > 1) {
            String spd = String.format("×%.1f", 1.0 + 0.5 * (barracksCount - 1));
            Component spdComp = Component.translatable("gui.clashcraft.army.speed", spd);
            g.drawString(this.font, spdComp, px + pw - 36 - this.font.width(spdComp), py + 12, 0xFF86EFAC, true);
        }

        Rect closeRect = new Rect(px + pw - 28, py + 6, 20, 20);
        boolean closeHover = closeRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, closeRect.x, closeRect.y, 20, 20, CocUiStyle.BTN_RED, CocUiStyle.BTN_RED_HOVER, closeHover, true);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, "X", closeRect.x + 10, closeRect.y + 6, 0xFFFFFFFF);
        dynamicButtons.add(new ClickRegion(closeRect, true, () -> {
            playClick();
            armyOpen = false;
        }));

        int qx = px + 14;
        int qw = pw - 28;
        Rect troopsTab = new Rect(qx, py + 33, 96, 20);
        Rect heroesTab = new Rect(qx + 101, py + 33, 96, 20);
        boolean troopsTabHover = troopsTab.contains(mouseX, mouseY);
        boolean heroesTabHover = heroesTab.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, troopsTab.x, troopsTab.y, troopsTab.w, troopsTab.h,
                armyHeroesTab ? CocUiStyle.BTN_DISABLED : CocUiStyle.BTN_GREEN,
                CocUiStyle.BTN_GREEN_HOVER, troopsTabHover && !armyHeroesTab, !armyHeroesTab);
        CocUiStyle.drawOutlinedCenteredString(g, this.font,
                Component.translatable("gui.clashcraft.army.tab_troops"),
                troopsTab.x + troopsTab.w / 2, troopsTab.y + 6, 0xFFFFFFFF);
        CocUiStyle.drawGlossyButton(g, heroesTab.x, heroesTab.y, heroesTab.w, heroesTab.h,
                armyHeroesTab ? CocUiStyle.BTN_GREEN : CocUiStyle.BTN_DISABLED,
                CocUiStyle.BTN_GREEN_HOVER, heroesTabHover && armyHeroesTab, armyHeroesTab);
        CocUiStyle.drawOutlinedCenteredString(g, this.font,
                Component.translatable("gui.clashcraft.army.tab_heroes"),
                heroesTab.x + heroesTab.w / 2, heroesTab.y + 6, 0xFFFFFFFF);
        dynamicButtons.add(new ClickRegion(troopsTab, true, () -> {
            playClick();
            armyHeroesTab = false;
        }));
        dynamicButtons.add(new ClickRegion(heroesTab, true, () -> {
            playClick();
            armyHeroesTab = true;
        }));

        // 1. Active training queue bar
        int qy = py + 58;
        int qh = 30;
        CocUiStyle.drawRoundedBox(g, qx, qy, qw, qh, CocUiStyle.SHOP_BODY_INNER, 0xFF7D6B52);
        List<TroopType> queue = ClientVillageData.getTrainingQueue();
        if (queue.isEmpty()) {
            Component empty = Component.translatable("gui.clashcraft.army.queue_empty");
            g.drawString(this.font, empty, qx + (qw - this.font.width(empty)) / 2, qy + 13, CocUiStyle.TEXT_DARK_MUTED, false);
        } else {
            TroopType head = queue.get(0);
            float prog = ClientVillageData.getTrainingProgress(nowTick);
            int remSec = (int) Math.ceil(ClientVillageData.getTrainingRemainingTicks(nowTick) / 20.0);
            int cx = qx + 6;
            for (TroopType t : allTroops) {
                int qc = ClientVillageData.getQueuedCount(t);
                if (qc <= 0) continue;
                String label = "×" + qc + (t == head ? " " + remSec + "s" : "");
                int chipW = Math.max(46, 24 + this.font.width(label) + 6);
                Rect chip = new Rect(cx, qy + 5, chipW, 24);
                boolean ch = chip.contains(mouseX, mouseY);
                CocUiStyle.drawRoundedGradient(g, chip.x, chip.y, chip.w, chip.h,
                        ch ? 0xFFFEE2E2 : 0xFFFFF8E8, ch ? 0xFFFCA5A5 : 0xFFE6D5B8,
                        ch ? 0xFFB91C1C : CocUiStyle.OUTLINE_DARK);
                if (t == head && prog > 0.0F) {
                    int fw = Math.round((chip.w - 4) * prog);
                    g.fill(chip.x + 2, chip.y + chip.h - 4, chip.x + 2 + fw, chip.y + chip.h - 2, 0xFFC026D3);
                }
                g.renderItem(t.getIcon(), chip.x + 3, chip.y + 4);
                g.drawString(this.font, label, chip.x + 21, chip.y + 8, CocUiStyle.TEXT_DARK, false);
                TroopType cancelTarget = t;
                dynamicButtons.add(new ClickRegion(chip, true, () -> {
                    playClick();
                    PacketDistributor.sendToServer(new CancelTrainPayload(cancelTarget));
                }));
                if (ch) {
                    pendingTooltip = List.of(Component.translatable("gui.clashcraft.army.cancel_tip").withStyle(ChatFormatting.YELLOW));
                }
                cx += chipW + 5;
            }
        }

        // 2. Four troop train cards
        int cardY = qy + qh + 8;
        int cardH = ph - (cardY - py) - 52;
        int totalCardsW = cardW * troops.length + cardGap * (troops.length - 1);
        int startX = px + (pw - totalCardsW) / 2;
        int maxBarracks = ClientVillageData.getHighestBarracksLevel();
        for (int i = 0; i < troops.length; i++) {
            TroopType t = troops[i];
            int cx = startX + i * (cardW + cardGap);
            int lv = ClientVillageData.getTroopLevel(t);
            TroopLevelStats st = t.getStats(lv);
            BuildingType altarType = t == TroopType.BARBARIAN_KING
                    ? BuildingType.BARBARIAN_KING_ALTAR : BuildingType.ARCHER_QUEEN_ALTAR;
            BuildingInstance heroAltar = t.isHero() ? ClientVillageData.getBuildings().stream()
                    .filter(building -> building.getType() == altarType).findFirst().orElse(null) : null;
            BuildingLevelStats heroAltarNext = heroAltar != null ? heroAltar.getNextStats() : null;
            boolean unlocked = t.isHero()
                    ? heroAltar != null && heroAltar.getLevel() > 0
                    : maxBarracks >= t.getRequiredBarracksLevel();
            boolean hasRoom = used + qSpace + t.getHousingSpace() <= cap;
            long darkCost = t.getDarkElixirTrainCost();
            boolean afford = ClientVillageData.canAfford(0L, st.trainElixirCost(), 0L, darkCost);
            boolean canTrain = !t.isHero() && unlocked && barracksCount > 0 && hasRoom && afford;
            boolean heroCanUpgrade = t.isHero() && heroAltar != null && !heroAltar.isBusy()
                    && heroAltarNext != null
                    && ClientVillageData.getTownHallLevel() >= heroAltarNext.requiredTownHallLevel()
                    && ClientVillageData.getBuildersFree() > 0
                    && ClientVillageData.canAfford(heroAltarNext.goldCost(), heroAltarNext.elixirCost(),
                            0L, heroAltarNext.darkElixirCost());
            boolean canAction = t.isHero() ? heroCanUpgrade : canTrain;

            Rect cardRect = new Rect(cx, cardY, cardW, cardH);
            boolean hover = cardRect.contains(mouseX, mouseY);
            CocUiStyle.drawRoundedGradient(g, cx, cardY, cardW, cardH,
                    unlocked ? (hover ? 0xFFFFFFFF : CocUiStyle.CARD_BG_TOP) : CocUiStyle.CARD_BG_LOCKED,
                    unlocked ? CocUiStyle.CARD_BG_BOT : 0xFFB8B0A4,
                    hover && canAction ? 0xFFD98B0A : 0xFF4A3621);

            int stageH = Math.max(44, cardH - 86);
            CocUiStyle.drawRoundedGradient(g, cx + 6, cardY + 6, cardW - 12, stageH,
                    unlocked ? CocUiStyle.CARD_STAGE_TOP : CocUiStyle.CARD_STAGE_LOCKED,
                    unlocked ? CocUiStyle.CARD_STAGE_BOT : 0xFF7B838A, 0xFF4F7594);
            float iconScale = cardW < 82 ? 1.5F : 2.0F;
            int iconPx = Math.round(16 * iconScale);
            CocUiStyle.drawScaledItem(g, t.getIcon(), cx + (cardW - iconPx) / 2, cardY + 6 + (stageH - iconPx) / 2, iconScale);

            // Level badge (top-left) & housing space (top-right)
            String lvTxt = String.valueOf(lv);
            g.fill(cx + 8, cardY + 8, cx + 20, cardY + 19, 0xCC1E1B18);
            g.drawString(this.font, lvTxt, cx + 11, cardY + 10, 0xFFFFE04A, false);
            String spTxt = t.isHero() ? "★" : String.valueOf(t.getHousingSpace());
            g.fill(cx + cardW - 21, cardY + 8, cx + cardW - 8, cardY + 19, 0xCC1E1B18);
            g.drawString(this.font, spTxt, cx + cardW - 17, cardY + 10, 0xFF7DD3FC, false);

            int ny = cardY + 6 + stageH + 5;
            String name = t.getDisplayName().getString();
            if (this.font.width(name) > cardW - 8) name = this.font.plainSubstrByWidth(name, cardW - 14) + "…";
            g.drawString(this.font, name, cx + (cardW - this.font.width(name)) / 2, ny, CocUiStyle.TEXT_DARK, false);

            String statLine = Math.round(st.maxHealth()) + " HP · " + (st.attackDamage() == Math.floor(st.attackDamage())
                    ? String.valueOf((int) st.attackDamage()) : String.format("%.1f", st.attackDamage()));
            g.drawString(this.font, statLine, cx + (cardW - this.font.width(statLine)) / 2, ny + 12, CocUiStyle.TEXT_DARK_MUTED, false);

            if (!t.isHero()) {
                int trainSec = ClientVillageData.getScaledTrainingSeconds(t);
                Component timeLine = ClientVillageData.formatDuration(trainSec);
                g.drawString(this.font, timeLine, cx + (cardW - this.font.width(timeLine)) / 2, ny + 23, 0xFF0E5A8A, false);
            } else if (heroAltar == null) {
                Component status = Component.translatable("gui.clashcraft.requires_hero_altar");
                g.drawString(this.font, status, cx + (cardW - this.font.width(status)) / 2, ny + 23, 0xFF991B1B, false);
            } else if (heroAltar.isBusy()) {
                int remaining = (int) Math.ceil(heroAltar.getRemainingTicks(nowTick) / 20.0);
                Component status = Component.translatable("gui.clashcraft.army.hero_training",
                        ClientVillageData.formatDuration(remaining));
                g.drawString(this.font, status, cx + (cardW - this.font.width(status)) / 2, ny + 23, 0xFF0E5A8A, false);
                int barX = cx + 10;
                int barY = ny + 35;
                int barW = cardW - 20;
                g.fill(barX, barY, barX + barW, barY + 4, 0xFF334155);
                g.fill(barX, barY, barX + Math.round(barW * heroAltar.getProgress(nowTick)), barY + 4, 0xFF38BDF8);
            } else {
                Component status = Component.translatable("gui.clashcraft.army.hero_ready");
                g.drawString(this.font, status, cx + (cardW - this.font.width(status)) / 2, ny + 23, 0xFF15803D, false);
            }

            Rect btn = new Rect(cx + 6, cardY + cardH - 28, cardW - 12, 22);
            boolean bh = btn.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, btn.x, btn.y, btn.w, btn.h,
                    canAction ? CocUiStyle.BTN_GREEN : CocUiStyle.BTN_DISABLED,
                    CocUiStyle.BTN_GREEN_HOVER, bh && canAction, canAction);
            Component actionLabel;
            int actionColor;
            if (t.isHero()) {
                if (!unlocked) {
                    actionLabel = Component.translatable("gui.clashcraft.requires_hero_altar");
                    actionColor = 0xFFFCA5A5;
                } else if (heroAltar.isBusy()) {
                    actionLabel = Component.translatable("gui.clashcraft.army.hero_upgrading");
                    actionColor = 0xFFE2E8F0;
                } else if (heroAltarNext == null) {
                    actionLabel = Component.translatable("gui.clashcraft.max_level");
                    actionColor = 0xFFFFE04A;
                } else if (ClientVillageData.getTownHallLevel() < heroAltarNext.requiredTownHallLevel()) {
                    actionLabel = Component.translatable("gui.clashcraft.requires_th", heroAltarNext.requiredTownHallLevel());
                    actionColor = 0xFFFCA5A5;
                } else if (ClientVillageData.getBuildersFree() <= 0) {
                    actionLabel = Component.translatable("gui.clashcraft.place_invalid_builders");
                    actionColor = 0xFFFCA5A5;
                } else {
                    actionLabel = formatCost(heroAltarNext.goldCost(), heroAltarNext.elixirCost(),
                            0L, heroAltarNext.darkElixirCost());
                    actionColor = ClientVillageData.canAfford(heroAltarNext.goldCost(), heroAltarNext.elixirCost(),
                            0L, heroAltarNext.darkElixirCost()) ? 0xFFF5D0FE : 0xFFFF8A8A;
                }
            } else if (!unlocked) {
                actionLabel = Component.translatable("gui.clashcraft.requires_barracks", t.getRequiredBarracksLevel());
                actionColor = 0xFFFCA5A5;
            } else {
                actionLabel = Component.translatable("gui.clashcraft.cost_elixir", st.trainElixirCost());
                actionColor = !hasRoom ? 0xFFFCA5A5 : (afford ? 0xFFF5D0FE : 0xFFFF8A8A);
            }
            CocUiStyle.drawOutlinedCenteredString(g, this.font, actionLabel, cx + cardW / 2, btn.y + 6, actionColor);
            if (t.isHero() && heroCanUpgrade) {
                UUID altarId = heroAltar.getId();
                dynamicButtons.add(new ClickRegion(btn, true, () -> {
                    playClick();
                    PacketDistributor.sendToServer(new UpgradeBuildingPayload(altarId));
                }));
            } else if (!t.isHero() && canTrain) {
                TroopType target = t;
                dynamicButtons.add(new ClickRegion(btn, true, () -> {
                    playClick();
                    PacketDistributor.sendToServer(new TrainTroopPayload(target));
                }));
            }
            if (hover) {
                var troopTip = t.isHero()
                        ? Component.translatable("gui.clashcraft.army.hero_altar_tip")
                        : Component.translatable("gui.clashcraft.army.housing_tip", t.getHousingSpace());
                pendingTooltip = List.of(
                        t.getDisplayName().copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                                .append(Component.literal(" (Lv." + lv + ")").withStyle(ChatFormatting.YELLOW)),
                        t.getDescription().copy().withStyle(ChatFormatting.GRAY),
                        troopTip.withStyle(ChatFormatting.AQUA)
                );
            }
        }

        // 3. Ready troops strip at bottom (click to dismiss 1)
        int ry = py + ph - 40;
        CocUiStyle.drawRoundedBox(g, qx, ry, qw, 26, CocUiStyle.SHOP_BODY_INNER, 0xFF7D6B52);
        Component readyLbl = Component.translatable("gui.clashcraft.army.ready");
        g.drawString(this.font, readyLbl, qx + 6, ry + 9, CocUiStyle.TEXT_DARK, false);
        int rx = qx + 12 + this.font.width(readyLbl);
        boolean anyReady = false;
        for (TroopType t : troops) {
            int cnt = ClientVillageData.getTroopCount(t);
            if (cnt <= 0) continue;
            anyReady = true;
            String txt = t.isHero() ? "×" + cnt : "×" + cnt + " −";
            int cw = 22 + this.font.width(txt) + 6;
            Rect rc = new Rect(rx, ry + 3, cw, 20);
            boolean rh = rc.contains(mouseX, mouseY);
            CocUiStyle.drawRoundedBox(g, rc.x, rc.y, rc.w, rc.h, rh ? 0xFFFECACA : 0xFFFFF8E8, 0xFF5C4730);
            g.renderItem(t.getIcon(), rc.x + 2, rc.y + 2);
            g.drawString(this.font, txt, rc.x + 20, rc.y + 6, rh ? 0xFF991B1B : CocUiStyle.TEXT_DARK, false);
            if (!t.isHero()) {
                TroopType dismissTarget = t;
                dynamicButtons.add(new ClickRegion(rc, true, () -> {
                    playClick();
                    PacketDistributor.sendToServer(new DismissTroopPayload(dismissTarget));
                }));
            }
            if (rh) {
                pendingTooltip = List.of(Component.translatable(t.isHero()
                        ? "gui.clashcraft.army.hero_ready" : "gui.clashcraft.army.dismiss_tip")
                        .withStyle(t.isHero() ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            rx += cw + 5;
        }
        if (!anyReady) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.army.none_ready"), rx, ry + 9, CocUiStyle.TEXT_DARK_MUTED, false);
        }
    }

    // =========================================================================
    // LABORATORY (TROOP RESEARCH / UPGRADES) MODAL
    // =========================================================================
    private void renderLabModal(GuiGraphics g, int mouseX, int mouseY) {
        g.fill(0, 0, this.width, this.height, 0x88000000);
        long nowTick = ClientVillageData.getEstimatedServerTick();
        TroopType[] troops = java.util.Arrays.stream(TroopType.values())
                .filter(t -> !t.isHero()).toArray(TroopType[]::new);
        int cardGap = troops.length > 4 ? 6 : 8;
        int availW = Math.max(240, this.width - 44);
        int cardW = Math.max(60, Math.min(114, (availW - 24 - cardGap * (troops.length - 1)) / troops.length));
        int pw = Math.min(this.width - 16, cardW * troops.length + cardGap * (troops.length - 1) + 24);
        int ph = Math.min(this.height - 28, 258);
        int px = (this.width - pw) / 2;
        int py = (this.height - ph) / 2;
        this.labPanelRect = new Rect(px, py, pw, ph);

        CocUiStyle.drawRoundedGradient(g, px, py, pw, ph, 0xF52D4B6E, 0xF51A2E47, CocUiStyle.OUTLINE_DARK);
        CocUiStyle.drawRoundedBox(g, px + 8, py + 32, pw - 16, ph - 40, CocUiStyle.SHOP_BODY_BG, 0xFF1F3652);

        int labLevel = ClientVillageData.getLaboratoryLevel();
        Component title = Component.translatable("gui.clashcraft.lab.title", labLevel);
        CocUiStyle.drawOutlinedString(g, this.font, title.getString(), px + 14, py + 11, 0xFFFFFFFF);

        Rect closeRect = new Rect(px + pw - 28, py + 6, 20, 20);
        CocUiStyle.drawGlossyButton(g, closeRect.x, closeRect.y, 20, 20, CocUiStyle.BTN_RED, CocUiStyle.BTN_RED_HOVER, closeRect.contains(mouseX, mouseY), true);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, "X", closeRect.x + 10, closeRect.y + 6, 0xFFFFFFFF);
        dynamicButtons.add(new ClickRegion(closeRect, true, () -> {
            playClick();
            labOpen = false;
        }));

        // Active research banner
        int bx = px + 14;
        int by = py + 40;
        int bw = pw - 28;
        int bh = 30;
        TroopType researching = ClientVillageData.getResearchTroop();
        CocUiStyle.drawRoundedBox(g, bx, by, bw, bh, CocUiStyle.SHOP_BODY_INNER, 0xFF5D6D80);
        if (researching != null) {
            float prog = ClientVillageData.getResearchProgress(nowTick);
            int remSec = (int) Math.ceil(ClientVillageData.getResearchRemainingTicks(nowTick) / 20.0);
            int nextLv = ClientVillageData.getTroopLevel(researching) + 1;
            g.renderItem(researching.getIcon(), bx + 6, by + 7);
            Component status = Component.translatable("gui.clashcraft.lab.active",
                    researching.getDisplayName(), nextLv, ClientVillageData.formatDuration(remSec));
            g.drawString(this.font, status, bx + 26, by + 6, 0xFF1E3A5F, false);
            int barX = bx + 26;
            int barW = bw - 34;
            g.fill(barX, by + 18, barX + barW, by + 24, 0xFF334155);
            g.fillGradient(barX, by + 18, barX + Math.round(barW * prog), by + 24, 0xFF38BDF8, 0xFFC026D3);
        } else {
            Component idle = Component.translatable("gui.clashcraft.lab.idle");
            g.drawString(this.font, idle, bx + (bw - this.font.width(idle)) / 2, by + 11, CocUiStyle.TEXT_DARK_MUTED, false);
        }

        // 4 troop upgrade cards
        int cardY = by + bh + 8;
        int cardH = ph - (cardY - py) - 16;
        int totalW = cardW * troops.length + cardGap * (troops.length - 1);
        int startX = px + (pw - totalW) / 2;
        for (int i = 0; i < troops.length; i++) {
            TroopType t = troops[i];
            int cx = startX + i * (cardW + cardGap);
            int lv = ClientVillageData.getTroopLevel(t);
            TroopLevelStats cur = t.getStats(lv);
            TroopLevelStats next = t.getNextStats(lv);
            boolean maxed = next == null;
            boolean labOk = !maxed && labLevel >= next.requiredLabLevel();
            boolean afford = !maxed && ClientVillageData.canAfford(0L, next.researchElixirCost());
            boolean busy = researching != null;
            boolean canStart = !t.isHero() && !maxed && labOk && afford && !busy;

            CocUiStyle.drawRoundedGradient(g, cx, cardY, cardW, cardH,
                    maxed ? CocUiStyle.CARD_BG_TOP : (labOk ? CocUiStyle.CARD_BG_TOP : CocUiStyle.CARD_BG_LOCKED),
                    maxed ? 0xFFFEF3C7 : (labOk ? CocUiStyle.CARD_BG_BOT : 0xFFB8B0A4),
                    0xFF2B4A6F);

            int stageH = Math.max(40, cardH - 96);
            CocUiStyle.drawRoundedGradient(g, cx + 6, cardY + 6, cardW - 12, stageH,
                    0xFFCFFAFE, 0xFF67E8F9, 0xFF0E7490);
            float iconScale = cardW < 82 ? 1.25F : 1.5F;
            int iconPx = Math.round(16 * iconScale);
            CocUiStyle.drawScaledItem(g, t.getIcon(), cx + (cardW - iconPx) / 2, cardY + 6 + (stageH - iconPx) / 2, iconScale);
            Rect oldLevelBadge = new Rect(cx + 8, cardY + 8, 24, 13);
            CocUiStyle.drawRoundedBox(g, oldLevelBadge.x, oldLevelBadge.y, oldLevelBadge.w, oldLevelBadge.h,
                    0xD91E3A5F, 0xFF0E7490);
            g.drawCenteredString(this.font, "" + lv, oldLevelBadge.x + oldLevelBadge.w / 2,
                    oldLevelBadge.y + 3, 0xFFFFFFFF);
            if (!maxed) {
                Rect nextLevelBadge = new Rect(cx + cardW - 32, cardY + 8, 24, 13);
                CocUiStyle.drawRoundedBox(g, nextLevelBadge.x, nextLevelBadge.y, nextLevelBadge.w, nextLevelBadge.h,
                        0xD91E3A5F, 0xFF0E7490);
                g.drawCenteredString(this.font, "" + next.level(), nextLevelBadge.x + nextLevelBadge.w / 2,
                        nextLevelBadge.y + 3, 0xFFFFFFFF);
            }

            int ny = cardY + 6 + stageH + 5;
            String name = t.getDisplayName().getString();
            if (this.font.width(name) > cardW - 8) name = this.font.plainSubstrByWidth(name, cardW - 14) + "…";
            g.drawString(this.font, name, cx + (cardW - this.font.width(name)) / 2, ny, CocUiStyle.TEXT_DARK, false);
            String lvLine = maxed ? ("Lv." + lv + " MAX") : ("Lv." + lv + " → " + next.level());
            g.drawString(this.font, lvLine, cx + (cardW - this.font.width(lvLine)) / 2, ny + 11, maxed ? 0xFFB45309 : 0xFF0E5A8A, false);
            if (!maxed) {
                String hpLine = "HP " + Math.round(cur.maxHealth()) + "→" + Math.round(next.maxHealth());
                String dmgLine = (cardW < 78 ? "D " : "DMG ") + fmtDmg(cur.attackDamage()) + "→" + fmtDmg(next.attackDamage());
                g.drawString(this.font, hpLine, cx + (cardW - this.font.width(hpLine)) / 2, ny + 22, 0xFF166534, false);
                g.drawString(this.font, dmgLine, cx + (cardW - this.font.width(dmgLine)) / 2, ny + 32, 0xFF991B1B, false);
            }

            Rect btn = new Rect(cx + 6, cardY + cardH - 28, cardW - 12, 22);
            boolean bhov = btn.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, btn.x, btn.y, btn.w, btn.h,
                    canStart ? CocUiStyle.BTN_GREEN : CocUiStyle.BTN_DISABLED,
                    CocUiStyle.BTN_GREEN_HOVER, bhov && canStart, canStart);
            if (t.isHero()) {
                CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.hero_upgrade_at_altar"),
                        cx + cardW / 2, btn.y + 6, 0xFF365314);
            } else if (maxed) {
                CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.max_level"),
                        cx + cardW / 2, btn.y + 6, 0xFFFFE04A);
            } else if (!labOk) {
                CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.requires_lab", next.requiredLabLevel()),
                        cx + cardW / 2, btn.y + 6, 0xFFFCA5A5);
            } else if (busy) {
                CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.lab.busy"),
                        cx + cardW / 2, btn.y + 6, 0xFFE2E8F0);
            } else {
                CocUiStyle.drawOutlinedCenteredString(g, this.font, Component.translatable("gui.clashcraft.cost_elixir", next.researchElixirCost()),
                        cx + cardW / 2, btn.y + 6, afford ? 0xFFF5D0FE : 0xFFFF8A8A);
                TroopType target = t;
                dynamicButtons.add(new ClickRegion(btn, true, () -> {
                    playClick();
                    PacketDistributor.sendToServer(new StartResearchPayload(target));
                }));
            }
        }
    }

    private static String fmtDmg(float v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.format("%.1f", v);
    }

    // =========================================================================
    // ACHIEVEMENTS MODAL (Clash of Clans-style emerald rewards)
    // =========================================================================
    private void renderAchievementsModal(GuiGraphics g, int mouseX, int mouseY) {
        g.fill(0, 0, this.width, this.height, 0x7A000000);

        int pw = Math.min(this.width - 20, 456);
        int ph = Math.min(this.height - 56, 260);
        int px = (this.width - pw) / 2;
        int py = (this.height - ph) / 2 + 12;
        this.achPanelRect = new Rect(px, py, pw, ph);
        uiBounds.add(new Rect(0, 0, this.width, this.height));

        CocUiStyle.drawRoundedGradient(g, px, py, pw, ph, CocUiStyle.SHOP_FRAME_TOP, CocUiStyle.SHOP_FRAME_BOT, CocUiStyle.OUTLINE_DARK);
        g.fill(px + 3, py + 1, px + pw - 3, py + 2, 0x44FFFFFF);

        CocUiStyle.drawOutlinedString(g, this.font, Component.translatable("gui.clashcraft.achievements.title").getString(),
                px + 14, py + 10, 0xFFFFE57F);

        int claimed = ClientVillageData.getClaimedAchievementsCount();
        int total = VillageAchievement.values().length;
        String summary = claimed + "/" + total;
        int titleEnd = px + 14 + this.font.width(Component.translatable("gui.clashcraft.achievements.title")) + 8;
        g.drawString(this.font, summary, titleEnd, py + 11, 0xFFE6DDD0, true);

        // Current emerald pill
        int resRight = px + pw - 36;
        String emStr = String.valueOf(ClientVillageData.getEmeralds());
        int emW = 24 + this.font.width(emStr);
        CocUiStyle.drawRoundedBox(g, resRight - emW, py + 6, emW, 18, 0xAA0F2418, CocUiStyle.OUTLINE_DARK);
        g.renderItem(ICON_EMERALD, resRight - emW + 2, py + 7);
        g.drawString(this.font, emStr, resRight - emW + 19, py + 11, COL_EMERALD, true);

        // Close button
        Rect closeRect = new Rect(px + pw - 28, py + 5, 22, 20);
        boolean closeHover = closeRect.contains(mouseX, mouseY);
        CocUiStyle.drawGlossyButton(g, closeRect.x, closeRect.y, 22, 20, CocUiStyle.BTN_RED, CocUiStyle.BTN_RED_HOVER, closeHover, true);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, "×", closeRect.x + 11, closeRect.y + 5, 0xFFFFFFFF);
        dynamicButtons.add(new ClickRegion(closeRect, true, () -> {
            playClick();
            achievementsOpen = false;
        }));

        int bodyX = px + 8;
        int bodyY = py + 30;
        int bodyW = pw - 16;
        int bodyH = ph - 50;
        CocUiStyle.drawRoundedBox(g, bodyX, bodyY, bodyW, bodyH, CocUiStyle.SHOP_BODY_BG, 0xFF3A2918);
        g.fill(bodyX + 4, bodyY + 4, bodyX + bodyW - 4, bodyY + bodyH - 4, CocUiStyle.SHOP_BODY_INNER);

        List<VillageAchievement> list = new ArrayList<>(List.of(VillageAchievement.values()));
        list.sort(Comparator.comparingInt((VillageAchievement a) -> {
            boolean done = ClientVillageData.isAchievementCompleted(a);
            boolean got = ClientVillageData.isAchievementClaimed(a);
            if (done && !got) return 0;
            if (!got) return 1;
            return 2;
        }).thenComparingInt(Enum::ordinal));

        int viewX = bodyX + 7;
        int viewY = bodyY + 7;
        int viewW = bodyW - 14;
        int viewH = bodyH - 14;
        int contentH = list.size() * ACH_ROW_H + Math.max(0, list.size() - 1) * ACH_ROW_GAP;
        this.achMaxScroll = Math.max(0, contentH - viewH);
        this.achScroll = Mth.clamp(this.achScroll, 0, this.achMaxScroll);

        g.enableScissor(viewX, viewY, viewX + viewW, viewY + viewH);
        try {
            int rowW = achMaxScroll > 0 ? viewW - 7 : viewW;
            for (int i = 0; i < list.size(); i++) {
                VillageAchievement a = list.get(i);
                int ry = viewY - achScroll + i * (ACH_ROW_H + ACH_ROW_GAP);
                if (ry + ACH_ROW_H < viewY || ry > viewY + viewH) {
                    continue;
                }
                renderAchievementRow(g, a, viewX, ry, rowW, ACH_ROW_H, viewY, viewY + viewH, mouseX, mouseY);
            }
        } finally {
            g.disableScissor();
        }

        // Subtle vertical scrollbar
        if (achMaxScroll > 0) {
            int trackX = viewX + viewW - 4;
            g.fill(trackX, viewY, trackX + 4, viewY + viewH, 0x553A2918);
            int thumbH = Math.max(20, Math.round(viewH * ((float) viewH / (float) contentH)));
            int thumbY = viewY + Math.round((viewH - thumbH) * ((float) achScroll / (float) achMaxScroll));
            g.fill(trackX, thumbY, trackX + 4, thumbY + thumbH, 0xCC74583B);
        }

        long readyEm = ClientVillageData.getTotalUnclaimedEmeralds();
        Component footer = readyEm > 0
                ? Component.translatable("gui.clashcraft.achievements.footer_ready", readyEm)
                : Component.translatable("gui.clashcraft.achievements.footer");
        g.drawCenteredString(this.font, footer, px + pw / 2, py + ph - 14, readyEm > 0 ? COL_EMERALD : 0xE6F0E4CE);
    }

    private void renderAchievementRow(GuiGraphics g, VillageAchievement a, int x, int y, int w, int h,
                                      int clipTop, int clipBot, int mouseX, int mouseY) {
        long prog = ClientVillageData.getAchievementProgress(a);
        long target = a.getTarget();
        boolean done = prog >= target;
        boolean claimed = ClientVillageData.isAchievementClaimed(a);
        boolean ready = done && !claimed;

        int bgTop = ready ? 0xFFF0FDF4 : (claimed ? 0xFFE5DFD2 : CocUiStyle.CARD_BG_TOP);
        int bgBot = ready ? 0xFFDCFCE7 : (claimed ? 0xFFD5CEBE : CocUiStyle.CARD_BG_BOT);
        int border = ready ? 0xFF16A34A : 0xFF5A442E;
        CocUiStyle.drawRoundedGradient(g, x, y, w, h, bgTop, bgBot, border);

        // Left icon crest
        CocUiStyle.drawRoundedGradient(g, x + 6, y + 6, 28, 28,
                ready ? 0xFF86EFAC : CocUiStyle.CARD_STAGE_TOP,
                ready ? 0xFF22C55E : CocUiStyle.CARD_STAGE_BOT,
                0xFF3E5E7A);
        g.renderItem(a.getIcon(), x + 12, y + 12);

        // Right action / reward slot
        int rightW = 86;
        int rx = x + w - rightW - 6;
        int textX = x + 40;
        int textMaxW = rx - textX - 8;

        String titleStr = a.getTitle().getString();
        if (this.font.width(titleStr) > textMaxW) {
            titleStr = this.font.plainSubstrByWidth(titleStr, textMaxW - 6) + "…";
        }
        g.drawString(this.font, titleStr, textX, y + 5, CocUiStyle.TEXT_DARK, false);

        String descStr = a.getDescription().getString();
        if (this.font.width(descStr) > textMaxW) {
            descStr = this.font.plainSubstrByWidth(descStr, textMaxW - 6) + "…";
        }
        g.drawString(this.font, descStr, textX, y + 15, CocUiStyle.TEXT_DARK_MUTED, false);

        // Progress bar
        int barW = Math.max(40, Math.min(148, textMaxW - 56));
        int barY = y + 27;
        float ratio = Math.max(0.0F, Math.min(1.0F, (float) prog / (float) Math.max(1L, target)));
        g.fill(textX, barY, textX + barW, barY + 8, 0xFF8C7A62);
        int fillW = Math.round(barW * ratio);
        if (fillW > 0) {
            g.fillGradient(textX, barY, textX + fillW, barY + 8,
                    done ? 0xFF4ADE80 : 0xFF60A5FA,
                    done ? 0xFF16A34A : 0xFF2563EB);
        }
        String pStr = Math.min(prog, target) + "/" + target;
        g.drawString(this.font, pStr, textX + barW + 5, barY, CocUiStyle.TEXT_DARK, false);

        int by = y + (h - 24) / 2;
        if (ready) {
            int cy0 = Math.max(by, clipTop);
            int cy1 = Math.min(by + 24, clipBot);
            Rect claimRect = new Rect(rx, cy0, rightW, Math.max(0, cy1 - cy0));
            boolean hover = claimRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, rx, by, rightW, 24,
                    CocUiStyle.BTN_GREEN, CocUiStyle.BTN_GREEN_HOVER, hover, true);
            Component btnTxt = Component.translatable("gui.clashcraft.achievements.claim", a.getEmeraldReward());
            CocUiStyle.drawOutlinedCenteredString(g, this.font, btnTxt, rx + rightW / 2, by + 7, 0xFFFFFFFF);
            if (claimRect.h > 0) {
                String id = a.getId();
                dynamicButtons.add(new ClickRegion(claimRect, true, () -> {
                    playClick();
                    PacketDistributor.sendToServer(new ClaimAchievementPayload(id));
                }));
            }
        } else if (claimed) {
            CocUiStyle.drawRoundedBox(g, rx, by + 2, rightW, 20, 0xFFC7BFA8, 0xFF7D7461);
            Component doneTxt = Component.translatable("gui.clashcraft.achievements.claimed");
            g.drawString(this.font, doneTxt, rx + (rightW - this.font.width(doneTxt)) / 2, by + 8, 0xFF166534, false);
        } else {
            CocUiStyle.drawRoundedBox(g, rx + 10, by + 2, rightW - 20, 20, 0xCC12281B, CocUiStyle.OUTLINE_DARK);
            g.renderItem(ICON_EMERALD, rx + 14, by + 4);
            g.drawString(this.font, "+" + a.getEmeraldReward(), rx + 32, by + 8, COL_EMERALD, true);
        }
    }

    private void openShopFocused(ShopCategory category, BuildingType target) {
        openShop(category);
        List<BuildingType> items = getSortedShopItems(category);
        int idx = items.indexOf(target);
        if (idx > 0) {
            this.shopScroll = idx * (SHOP_CARD_W + SHOP_CARD_GAP);
        }
    }

    // =========================================================================
    // WORLD BADGES & TOP BANNER
    // =========================================================================
    private void renderWorldBadges(GuiGraphics g, int mouseX, int mouseY) {
        long nowTick = ClientVillageData.getEstimatedServerTick();
        for (BuildingInstance b : ClientVillageData.getBuildings()) {
            if (!b.isBusy() && !(b.getType().isCollector() && b.getStoredWhole() >= 5)) {
                continue;
            }
            double[] pos = RtsRaycast.projectToGui(b.getTopCenter(), this.width, this.height);
            if (pos == null) {
                continue;
            }
            int cx = (int) Math.round(pos[0]);
            int cy = (int) Math.round(pos[1]);
            if (cy < 48 || cy > this.height - 68) {
                continue;
            }

            if (b.isBusy()) {
                int bw = 66;
                int bh = 18;
                int bx = cx - bw / 2;
                int by = cy - bh;
                float progress = b.getProgress(nowTick);
                int remSec = (int) Math.ceil(b.getRemainingTicks(nowTick) / 20.0);
                Component timeText = ClientVillageData.formatDuration(remSec);

                CocUiStyle.drawRoundedGradient(g, bx, by, bw, bh, 0xE6221C16, 0xF014100C, CocUiStyle.OUTLINE_DARK);
                int barW = bw - 6;
                int fillW = Math.round(barW * progress);
                g.fill(bx + 3, by + bh - 6, bx + 3 + barW, by + bh - 3, 0xFF3B2F1E);
                g.fillGradient(bx + 3, by + bh - 6, bx + 3 + fillW, by + bh - 3, 0xFF7CE83A, 0xFF2E9910);
                CocUiStyle.drawOutlinedCenteredString(g, this.font, timeText, cx, by + 2, 0xFFFFF59D);
            } else {
                int stored = b.getStoredWhole();
                boolean isGold = b.getType().producesGold();
                String label = "+" + stored;
                int bw = Math.max(48, 24 + this.font.width(label));
                int bh = 22;
                int bx = cx - bw / 2;
                int by = cy - bh;
                Rect rect = new Rect(bx, by, bw, bh);
                boolean hover = placingType == null && rect.contains(mouseX, mouseY);

                CocUiStyle.drawGlossyButton(g, bx, by, bw, bh,
                        isGold ? CocUiStyle.BTN_GOLD : CocUiStyle.BTN_PURPLE,
                        isGold ? CocUiStyle.BTN_GOLD_HOVER : CocUiStyle.BTN_PURPLE_HOVER,
                        hover, true);
                g.renderItem(isGold ? ICON_GOLD : ICON_ELIXIR, bx + 3, by + 2);
                CocUiStyle.drawOutlinedString(g, this.font, label, bx + 20, by + 6, 0xFFFFFFFF);

                if (placingType == null) {
                    UUID id = b.getId();
                    dynamicButtons.add(new ClickRegion(rect, true, () -> {
                        playClick();
                        PacketDistributor.sendToServer(new CollectResourcePayload(id));
                    }));
                    uiBounds.add(rect);
                }
            }
        }

        // Active training badge above first completed Barracks
        if (!ClientVillageData.getTrainingQueue().isEmpty()) {
            for (BuildingInstance b : ClientVillageData.getBuildings()) {
                if (b.getType().isBarracks() && b.getLevel() > 0 && !b.isBusy()) {
                    double[] pos = RtsRaycast.projectToGui(b.getTopCenter(), this.width, this.height);
                    if (pos != null && pos[1] >= 48 && pos[1] <= this.height - 68) {
                        int bw = 62, bh = 18;
                        int bx = (int) Math.round(pos[0]) - bw / 2;
                        int by = (int) Math.round(pos[1]) - bh;
                        float prog = ClientVillageData.getTrainingProgress(nowTick);
                        int remSec = (int) Math.ceil(ClientVillageData.getTrainingRemainingTicks(nowTick) / 20.0);
                        CocUiStyle.drawRoundedGradient(g, bx, by, bw, bh, 0xE628142E, 0xF0170B1C, CocUiStyle.OUTLINE_DARK);
                        g.fill(bx + 3, by + bh - 5, bx + bw - 3, by + bh - 2, 0xFF3B1F45);
                        g.fillGradient(bx + 3, by + bh - 5, bx + 3 + Math.round((bw - 6) * prog), by + bh - 2, 0xFFF06BF7, 0xFFA61DC2);
                        CocUiStyle.drawOutlinedCenteredString(g, this.font,
                                remSec + "s ×" + ClientVillageData.getTrainingQueue().size(), bx + bw / 2, by + 2, 0xFFF5D0FE);
                        if (placingType == null) {
                            Rect r = new Rect(bx, by, bw, bh);
                            dynamicButtons.add(new ClickRegion(r, true, () -> { playClick(); openArmy(); }));
                            uiBounds.add(r);
                        }
                    }
                    break;
                }
            }
        }

        // Active research badge above Laboratory
        TroopType rt = ClientVillageData.getResearchTroop();
        BuildingInstance lab = ClientVillageData.getLaboratory();
        if (rt != null && lab != null && !lab.isBusy()) {
            double[] pos = RtsRaycast.projectToGui(lab.getTopCenter(), this.width, this.height);
            if (pos != null && pos[1] >= 48 && pos[1] <= this.height - 68) {
                int bw = 64, bh = 18;
                int bx = (int) Math.round(pos[0]) - bw / 2;
                int by = (int) Math.round(pos[1]) - bh;
                float prog = ClientVillageData.getResearchProgress(nowTick);
                int remSec = (int) Math.ceil(ClientVillageData.getResearchRemainingTicks(nowTick) / 20.0);
                CocUiStyle.drawRoundedGradient(g, bx, by, bw, bh, 0xE6122A3E, 0xF00B1B29, CocUiStyle.OUTLINE_DARK);
                g.fill(bx + 3, by + bh - 5, bx + bw - 3, by + bh - 2, 0xFF1E3A5F);
                g.fillGradient(bx + 3, by + bh - 5, bx + 3 + Math.round((bw - 6) * prog), by + bh - 2, 0xFF38BDF8, 0xFFC026D3);
                CocUiStyle.drawOutlinedCenteredString(g, this.font, ClientVillageData.formatDuration(remSec), bx + bw / 2, by + 2, 0xFFBAE6FD);
                if (placingType == null) {
                    Rect r = new Rect(bx, by, bw, bh);
                    dynamicButtons.add(new ClickRegion(r, true, () -> { playClick(); openLab(); }));
                    uiBounds.add(r);
                }
            }
        }
    }

    private void renderBanner(GuiGraphics g) {
        Component text = null;
        int topCol = 0xE63E2B0E;
        int botCol = 0xE6281A07;
        int textColor = 0xFFFFFFFF;

        Component toast = ClientVillageData.getActiveToast();
        if (toast != null) {
            text = toast;
            boolean err = ClientVillageData.isToastError();
            int alpha = Math.max(50, Math.round(235 * ClientVillageData.getToastAlpha()));
            topCol = (alpha << 24) | (err ? 0xD93838 : 0x3BA624);
            botCol = (alpha << 24) | (err ? 0x8F1D1D : 0x226E12);
        } else if (!isModalOpen() && wallDragging && placingType != null && placingType.isWall()) {
            if (wallPreviewPlaceableCount > 0) {
                long unitCost = BuildingType.WALL.getBuildGoldCost(ClientVillageData.countByType(BuildingType.WALL));
                text = Component.translatable("gui.clashcraft.wall_line_preview",
                        wallPreviewPlaceableCount, wallPreviewPlaceableCount * unitCost);
                topCol = 0xE63BA624;
                botCol = 0xE6226E12;
            } else {
                text = Component.translatable("gui.clashcraft.wall_line_empty");
                topCol = 0xE6C62828;
                botCol = 0xE67F1616;
            }
        } else if (!isModalOpen() && placingType != null && ghostErrorKey != null) {
            text = "gui.clashcraft.place_invalid_spacing".equals(ghostErrorKey)
                    ? Component.translatable(ghostErrorKey, BuildingInstance.MIN_BUILDING_SPACING)
                    : Component.translatable(ghostErrorKey);
            topCol = 0xE6C62828;
            botCol = 0xE67F1616;
        } else if (!isModalOpen() && ClientVillageData.isSynced() && ClientVillageData.getTownHall() == null) {
            text = Component.translatable("gui.clashcraft.hint_no_th");
            topCol = 0xE6F59E0B;
            botCol = 0xE6B45309;
            textColor = 0xFFFFFBEB;
        }

        if (text == null) {
            return;
        }
        int tw = this.font.width(text) + 22;
        int th = 22;
        int tx = (this.width - tw) / 2;
        int ty = 40;
        CocUiStyle.drawRoundedGradient(g, tx, ty, tw, th, topCol, botCol, CocUiStyle.OUTLINE_DARK);
        g.fill(tx + 3, ty + 1, tx + tw - 3, ty + 2, 0x55FFFFFF);
        CocUiStyle.drawOutlinedCenteredString(g, this.font, text, this.width / 2, ty + 7, textColor);
    }

    // =========================================================================
    // WORLD CURSOR & INPUT
    // =========================================================================
    private void updateWorldCursor(int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        RtsRaycast.Ray ray = RtsRaycast.screenToWorldRay(mouseX, mouseY, this.width, this.height);
        BuildingInstance moving = movingBuildingId != null ? ClientVillageData.findBuilding(movingBuildingId) : null;
        BuildingType ghostType = placingType != null ? placingType : (moving != null ? moving.getType() : null);
        if (ghostType != null) {
            hoveredBuildingId = null;
            if (placingType != null && wallDragging && placingType.isWall()) {
                BlockPos endTile = RtsRaycast.pickTileForWallLine(ray);
                if (endTile != null) {
                    rebuildWallPreview(endTile);
                }
                ghostOrigin = endTile;
                ghostErrorKey = null;
            } else {
                ghostOrigin = RtsRaycast.pickGroundForBuilding(ray, ghostType);
                ghostErrorKey = ghostOrigin == null ? null
                        : (moving != null ? validateMoveClient(moving, ghostOrigin)
                        : validatePlacementClient(ghostType, ghostOrigin));
            }
        } else {
            ghostOrigin = null;
            ghostErrorKey = null;
            BuildingInstance hit = RtsRaycast.pickBuilding(ray, ClientVillageData.getBuildings());
            hoveredBuildingId = hit != null ? hit.getId() : null;
        }
    }

    private String validatePlacementClient(BuildingType type, BlockPos origin) {
        if (type != BuildingType.TOWN_HALL && ClientVillageData.getTownHallLevel() < 1) {
            return "gui.clashcraft.place_invalid_th";
        }
        int thLevel = ClientVillageData.getTownHallLevel();
        int count = ClientVillageData.countByType(type);
        if (count >= type.getMaxCount(thLevel)) {
            return "gui.clashcraft.place_invalid_limit";
        }
        if (type.requiresFreeBuilderToPlace() && ClientVillageData.getBuildersFree() <= 0) {
            return "gui.clashcraft.place_invalid_builders";
        }
        long gCost = type.getBuildGoldCost(count);
        long eCost = type.getBuildElixirCost(count);
        long emCost = type.getBuildEmeraldCost(count);
        long darkCost = type.getBuildDarkElixirCost(count);
        if (!ClientVillageData.canAfford(gCost, eCost, emCost, darkCost)) {
            return emCost > 0 ? "gui.clashcraft.place_invalid_emeralds" : "gui.clashcraft.place_invalid_resources";
        }
        if (!ClientVillageData.isInsideBorder(origin, type)) {
            return "gui.clashcraft.place_invalid_border";
        }
        if (ClientVillageData.overlapsAny(origin, type)) {
            return "gui.clashcraft.place_invalid_overlap";
        }
        if (ClientVillageData.violatesSpacing(origin, type)) {
            return "gui.clashcraft.place_invalid_spacing";
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !BuildingBuilder.isTerrainSuitable(mc.level, origin, type)) {
            return "gui.clashcraft.place_invalid_terrain";
        }
        return null;
    }

    private boolean canMoveBuilding(BuildingInstance building) {
        return building != null && building.getType() != BuildingType.TOWN_HALL
                && !building.isBusy() && building.getLevel() > 0;
    }

    private String validateMoveClient(BuildingInstance moving, BlockPos origin) {
        if (!ClientVillageData.isInsideBorder(origin, moving.getType())) {
            return "gui.clashcraft.place_invalid_border";
        }
        if (ClientVillageData.overlapsAny(origin, moving.getType(), moving.getId())) {
            return "gui.clashcraft.place_invalid_overlap";
        }
        if (ClientVillageData.violatesSpacing(origin, moving.getType(), moving.getId())) {
            return "gui.clashcraft.place_invalid_spacing";
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !BuildingBuilder.isTerrainSuitable(mc.level, origin, moving.getType())) {
            return "gui.clashcraft.place_invalid_terrain";
        }
        return null;
    }

    private void clearWallDrag() {
        wallDragging = false;
        wallDragStart = null;
        wallPreviewPositions.clear();
        wallPreviewValid.clear();
        wallPreviewPlaceableCount = 0;
    }

    private void cancelPlacement() {
        placingType = null;
        ghostOrigin = null;
        ghostErrorKey = null;
        clearWallDrag();
    }

    private void rebuildWallPreview(BlockPos endTile) {
        wallPreviewPositions.clear();
        wallPreviewValid.clear();
        wallPreviewPlaceableCount = 0;
        Minecraft mc = Minecraft.getInstance();
        if (wallDragStart == null || endTile == null || mc.level == null) {
            return;
        }
        int dx = endTile.getX() - wallDragStart.getX();
        int dz = endTile.getZ() - wallDragStart.getZ();
        int stepX;
        int stepZ;
        int length;
        if (Math.abs(dx) >= Math.abs(dz)) {
            stepX = Integer.compare(dx, 0);
            stepZ = 0;
            length = Math.abs(dx);
        } else {
            stepX = 0;
            stepZ = Integer.compare(dz, 0);
            length = Math.abs(dz);
        }
        length = Math.min(length, 60);

        BuildingType wall = BuildingType.WALL;
        int remainingLimit = Math.max(0, wall.getMaxCount(ClientVillageData.getTownHallLevel()) - ClientVillageData.countByType(wall));
        long remainingGold = ClientVillageData.getGold();
        long unitCost = wall.getBuildGoldCost(ClientVillageData.countByType(wall));
        boolean hasBuilder = !wall.requiresFreeBuilderToPlace() || ClientVillageData.getBuildersFree() > 0;

        for (int i = 0; i <= length; i++) {
            int x = wallDragStart.getX() + stepX * i;
            int z = wallDragStart.getZ() + stepZ * i;
            int y = BuildingBuilder.findGroundY(mc.level, x, wallDragStart.getY(), z);
            if (y == Integer.MIN_VALUE) {
                y = wallDragStart.getY();
            }
            BlockPos pos = new BlockPos(x, y, z);
            if (ClientVillageData.isWallAt(pos)) {
                continue; // Seamlessly extend straight from existing walls
            }
            boolean valid = hasBuilder
                    && remainingLimit > 0
                    && remainingGold >= unitCost
                    && ClientVillageData.isInsideBorder(pos, wall)
                    && !ClientVillageData.overlapsAny(pos, wall)
                    && !ClientVillageData.violatesSpacing(pos, wall)
                    && BuildingBuilder.isTerrainSuitable(mc.level, pos, wall);
            if (valid) {
                remainingLimit--;
                remainingGold -= unitCost;
                wallPreviewPlaceableCount++;
            }
            wallPreviewPositions.add(pos);
            wallPreviewValid.add(valid);
        }
    }

    private boolean isOverUi(double mx, double my) {
        for (Rect r : uiBounds) {
            if (r.contains(mx, my)) {
                return true;
            }
        }
        return false;
    }

    private Component formatCost(long gold, long elixir) {
        return formatCost(gold, elixir, 0L);
    }

    private Component formatCost(long gold, long elixir, long emeralds) {
        return formatCost(gold, elixir, emeralds, 0L);
    }

    private Component formatCost(long gold, long elixir, long emeralds, long darkElixir) {
        if (darkElixir > 0 && gold <= 0 && elixir <= 0 && emeralds <= 0) {
            return Component.translatable("gui.clashcraft.cost_dark_elixir", darkElixir);
        }
        if (emeralds > 0 && gold <= 0 && elixir <= 0) {
            return Component.translatable("gui.clashcraft.cost_emeralds", emeralds);
        }
        if (gold <= 0 && elixir <= 0 && emeralds <= 0) {
            return Component.translatable("gui.clashcraft.free");
        }
        if (gold > 0 && elixir > 0) {
            return Component.translatable("gui.clashcraft.cost_both", gold, elixir);
        }
        if (gold > 0) {
            return Component.translatable("gui.clashcraft.cost_gold", gold);
        }
        return Component.translatable("gui.clashcraft.cost_elixir", elixir);
    }

    private Component formatCompactCost(long gold, long elixir) {
        return formatCompactCost(gold, elixir, 0L);
    }

    private Component formatCompactCost(long gold, long elixir, long darkElixir) {
        if (gold <= 0 && elixir <= 0 && darkElixir <= 0) {
            return Component.translatable("gui.clashcraft.free");
        }
        return formatCost(gold, elixir, 0L, darkElixir);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isModalOpen()) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                for (int i = dynamicButtons.size() - 1; i >= 0; i--) {
                    ClickRegion region = dynamicButtons.get(i);
                    if (region.rect.contains(mouseX, mouseY)) {
                        if (region.enabled) {
                            region.action.run();
                        }
                        return true;
                    }
                }
                Rect activePanel = shopOpen ? shopPanelRect : (achievementsOpen ? achPanelRect : (armyOpen ? armyPanelRect : labPanelRect));
                if (activePanel != null && !activePanel.contains(mouseX, mouseY)) {
                    closeAllModals();
                }
            }
            return true;
        }

        if (showInfoPopup) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                for (int i = dynamicButtons.size() - 1; i >= 0; i--) {
                    ClickRegion region = dynamicButtons.get(i);
                    if (region.rect.contains(mouseX, mouseY) && region.enabled) {
                        region.action.run();
                        return true;
                    }
                }
                showInfoPopup = false;
            } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                showInfoPopup = false;
            }
            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            middleDragging = true;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            rightDragging = true;
            rightDraggedDistance = false;
            rightPressX = mouseX;
            rightPressY = mouseY;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            for (int i = dynamicButtons.size() - 1; i >= 0; i--) {
                ClickRegion region = dynamicButtons.get(i);
                if (region.rect.contains(mouseX, mouseY)) {
                    if (region.enabled) {
                        region.action.run();
                    }
                    return true;
                }
            }
            if (isOverUi(mouseX, mouseY)) {
                return true;
            }

            if (ClientBattleData.isActive()) {
                BattlePhase phase = ClientBattleData.getPhase();
                if (phase == BattlePhase.SCOUTING || phase == BattlePhase.FIGHTING) {
                    battleHoverGround = RtsRaycast.pickBattleGround(mouseX, mouseY, this.width, this.height, ClientBattleData.getGroundY());
                    ensureValidBattleTroopSelection();
                    if (selectedBattleTroop != null && tryDeploySelectedTroopAtCursor()) {
                        battleDeployHolding = true;
                        battleDeployCooldownTicks = 5;
                    }
                }
                return true;
            }

            RtsRaycast.Ray ray = RtsRaycast.screenToWorldRay(mouseX, mouseY, this.width, this.height);
            if (placingType != null) {
                if (placingType.isWall()) {
                    BlockPos startTile = RtsRaycast.pickTileForWallLine(ray);
                    if (startTile != null) {
                        wallDragging = true;
                        wallDragStart = startTile;
                        rebuildWallPreview(startTile);
                    }
                    return true;
                }
                BlockPos origin = RtsRaycast.pickGroundForBuilding(ray, placingType);
                if (origin != null) {
                    boolean locallyValid = validatePlacementClient(placingType, origin) == null;
                    PacketDistributor.sendToServer(new PlaceBuildingPayload(placingType, origin));
                    playClick();
                    if (locallyValid) {
                        cancelPlacement();
                    }
                }
                return true;
            } else {
                BuildingInstance hit = RtsRaycast.pickBuilding(ray, ClientVillageData.getBuildings());
                if (hit != null && hit.getType().isWall() && !hit.isBusy() && Screen.hasShiftDown() && selectedBuildingId != null) {
                    BuildingInstance anchor = ClientVillageData.findBuilding(selectedBuildingId);
                    if (anchor != null && anchor.getType().isWall() && anchor.getLevel() == hit.getLevel()) {
                        if (selectedWallIds.isEmpty()) {
                            selectedWallIds.add(anchor.getId());
                        }
                        if (selectedWallIds.contains(hit.getId())) {
                            selectedWallIds.remove(hit.getId());
                            if (selectedWallIds.isEmpty()) {
                                selectedBuildingId = null;
                            } else if (hit.getId().equals(selectedBuildingId)) {
                                selectedBuildingId = selectedWallIds.iterator().next();
                            }
                        } else {
                            selectedWallIds.add(hit.getId());
                        }
                        selectedWallRowAxis = 0;
                        demolishConfirmId = null;
                        showInfoPopup = false;
                        playClick();
                        return true;
                    }
                }
                clearWallSelection();
                selectedBuildingId = hit != null ? hit.getId() : null;
                buildingDragCandidateId = hit != null && canMoveBuilding(hit) ? hit.getId() : null;
                movingBuildingId = null;
                buildingDragStartX = mouseX;
                buildingDragStartY = mouseY;
                if (hit != null && hit.getType().isWall() && !hit.isBusy()) {
                    selectedWallIds.add(hit.getId());
                }
                demolishConfirmId = null;
                showInfoPopup = false;
                if (hit != null) {
                    playClick();
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (buildingDragCandidateId != null) {
                UUID movingId = movingBuildingId;
                if (movingId != null && !isOverUi(mouseX, mouseY)) {
                    BuildingInstance moving = ClientVillageData.findBuilding(movingId);
                    RtsRaycast.Ray ray = RtsRaycast.screenToWorldRay(mouseX, mouseY, this.width, this.height);
                    BlockPos destination = moving == null ? null : RtsRaycast.pickGroundForBuilding(ray, moving.getType());
                    if (destination != null && validateMoveClient(moving, destination) == null) {
                        PacketDistributor.sendToServer(new MoveBuildingPayload(movingId, destination));
                        selectedBuildingId = movingId;
                        playClick();
                    }
                }
                buildingDragCandidateId = null;
                movingBuildingId = null;
                ghostOrigin = null;
                ghostErrorKey = null;
                return true;
            }
            battleDeployHolding = false;
            if (wallDragging && placingType != null && placingType.isWall()) {
                List<BlockPos> toPlace = new ArrayList<>();
                for (int i = 0; i < wallPreviewPositions.size(); i++) {
                    if (i < wallPreviewValid.size() && wallPreviewValid.get(i)) {
                        toPlace.add(wallPreviewPositions.get(i));
                    }
                }
                if (toPlace.isEmpty() && !wallPreviewPositions.isEmpty()) {
                    // Single click on invalid tile: forward one position so the server toast explains why
                    toPlace.add(wallPreviewPositions.get(0));
                }
                int placedCount = wallPreviewPlaceableCount;
                clearWallDrag();
                if (!toPlace.isEmpty()) {
                    PacketDistributor.sendToServer(new PlaceWallLinePayload(toPlace));
                    if (placedCount > 0) {
                        playClick();
                        int remaining = BuildingType.WALL.getMaxCount(ClientVillageData.getTownHallLevel())
                                - ClientVillageData.countByType(BuildingType.WALL) - placedCount;
                        if (remaining <= 0) {
                            cancelPlacement();
                        }
                    }
                }
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            middleDragging = false;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            boolean wasClick = rightDragging && !rightDraggedDistance;
            rightDragging = false;
            rightDraggedDistance = false;
            if (wasClick) {
                if (wallDragging) {
                    clearWallDrag();
                } else if (placingType != null) {
                    cancelPlacement();
                } else {
                    selectedBuildingId = null;
                    clearWallSelection();
                    demolishConfirmId = null;
                    showInfoPopup = false;
                }
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (isModalOpen() || showInfoPopup) {
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && buildingDragCandidateId != null) {
            if (Math.hypot(mouseX - buildingDragStartX, mouseY - buildingDragStartY) > 4.0) {
                BuildingInstance candidate = ClientVillageData.findBuilding(buildingDragCandidateId);
                if (canMoveBuilding(candidate)) {
                    movingBuildingId = buildingDragCandidateId;
                    RtsRaycast.Ray ray = RtsRaycast.screenToWorldRay(mouseX, mouseY, this.width, this.height);
                    ghostOrigin = RtsRaycast.pickGroundForBuilding(ray, candidate.getType());
                    ghostErrorKey = ghostOrigin == null ? null : validateMoveClient(candidate, ghostOrigin);
                }
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && wallDragging && placingType != null && placingType.isWall()) {
            RtsRaycast.Ray ray = RtsRaycast.screenToWorldRay(mouseX, mouseY, this.width, this.height);
            BlockPos endTile = RtsRaycast.pickTileForWallLine(ray);
            if (endTile != null) {
                rebuildWallPreview(endTile);
            }
            return true;
        }
        if (middleDragging) {
            RtsCameraController.panByScreenDrag(dragX, dragY, this.height);
            return true;
        }
        if (rightDragging) {
            if (Math.hypot(mouseX - rightPressX, mouseY - rightPressY) > 4.0) {
                rightDraggedDistance = true;
            }
            if (rightDraggedDistance) {
                RtsCameraController.rotateByScreenDrag(dragX, dragY);
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (shopOpen) {
            if (scrollY != 0.0 && shopMaxScroll > 0) {
                int step = (SHOP_CARD_W + SHOP_CARD_GAP) / 2;
                shopScroll = Mth.clamp(shopScroll + (int) Math.round(-scrollY * step), 0, shopMaxScroll);
            }
            return true;
        }
        if (achievementsOpen) {
            if (scrollY != 0.0 && achMaxScroll > 0) {
                int step = (ACH_ROW_H + ACH_ROW_GAP) * 3 / 4;
                achScroll = Mth.clamp(achScroll + (int) Math.round(-scrollY * step), 0, achMaxScroll);
            }
            return true;
        }
        if (showInfoPopup || armyOpen || labOpen) {
            return true;
        }
        if (scrollY != 0.0) {
            RtsCameraController.adjustZoom(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ClientBattleData.isActive()) {
            return handleBattleKeyPressed(keyCode, scanCode);
        }
        if (ClashCraftKeyMappings.TOGGLE_RTS.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (showInfoPopup) {
                showInfoPopup = false;
                return true;
            }
            if (isModalOpen()) {
                closeAllModals();
                return true;
            }
            if (placingType != null) {
                cancelPlacement();
                return true;
            }
            if (buildingDragCandidateId != null || movingBuildingId != null) {
                buildingDragCandidateId = null;
                movingBuildingId = null;
                ghostOrigin = null;
                ghostErrorKey = null;
                return true;
            }
            if (selectedWallIds.size() > 1) {
                selectedBuildingId = null;
                clearWallSelection();
                return true;
            }
            onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_B) {
            playClick();
            if (shopOpen) {
                shopOpen = false;
            } else {
                openShop(shopCategory);
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_T && ClientVillageData.hasArmyBuilding()) {
            playClick();
            if (armyOpen) {
                armyOpen = false;
            } else {
                openArmy();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_G && !isModalOpen() && ClientVillageData.getTownHallLevel() >= 1) {
            playClick();
            PacketDistributor.sendToServer(FindBattlePayload.INSTANCE);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_L && ClientVillageData.getLaboratoryLevel() > 0) {
            playClick();
            if (labOpen) {
                labOpen = false;
            } else {
                openLab();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_J) {
            playClick();
            if (achievementsOpen) {
                achievementsOpen = false;
            } else {
                openAchievements();
            }
            return true;
        }
        if (shopOpen) {
            if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_A) {
                shopScroll = Math.max(0, shopScroll - (SHOP_CARD_W + SHOP_CARD_GAP));
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_D) {
                shopScroll = Math.min(shopMaxScroll, shopScroll + (SHOP_CARD_W + SHOP_CARD_GAP));
                return true;
            }
            return true;
        }
        if (achievementsOpen) {
            if (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_W) {
                achScroll = Math.max(0, achScroll - (ACH_ROW_H + ACH_ROW_GAP));
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_S) {
                achScroll = Math.min(achMaxScroll, achScroll + (ACH_ROW_H + ACH_ROW_GAP));
                return true;
            }
            return true;
        }
        if (armyOpen || labOpen) {
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_R) {
            RtsCameraController.resetAngles();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_SPACE || keyCode == GLFW.GLFW_KEY_HOME) {
            RtsCameraController.centerOnVillageOrPlayer(false);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        if (ClientBattleData.isActive()) {
            if (ClientBattleData.getPhase() == BattlePhase.FIGHTING) {
                requestEndBattleWithConfirm();
            } else {
                PacketDistributor.sendToServer(ReturnHomePayload.INSTANCE);
            }
            return;
        }
        RtsCameraController.disable();
    }

    @Override
    public void removed() {
        super.removed();
        battleDeployHolding = false;
        if (!ClientBattleData.isActive()) {
            RtsCameraController.onScreenRemoved();
        }
    }

    // =========================================================================
    // MULTI-WALL SELECTION HELPERS (Clash of Clans "Select Row" style)
    // =========================================================================
    private void selectWallList(List<BuildingInstance> walls, BuildingInstance anchor, int axis) {
        selectedWallIds.clear();
        for (BuildingInstance w : walls) {
            selectedWallIds.add(w.getId());
        }
        if (anchor != null && !selectedWallIds.contains(anchor.getId())) {
            selectedWallIds.add(anchor.getId());
        }
        selectedWallRowAxis = axis;
        demolishConfirmId = null;
    }

    private void reconcileWallSelection() {
        if (selectedWallIds.isEmpty()) return;
        BuildingInstance anchor = selectedBuildingId != null ? ClientVillageData.findBuilding(selectedBuildingId) : null;
        if (anchor == null || !anchor.getType().isWall() || anchor.isBusy()) {
            clearWallSelection();
            return;
        }
        selectedWallIds.removeIf(id -> {
            BuildingInstance b = ClientVillageData.findBuilding(id);
            return b == null || !b.getType().isWall() || b.isBusy();
        });
        int anchorLv = anchor.getLevel();
        List<UUID> remainingLower = new ArrayList<>();
        for (UUID id : selectedWallIds) {
            BuildingInstance b = ClientVillageData.findBuilding(id);
            if (b != null && b.getLevel() < anchorLv) {
                remainingLower.add(id);
            }
        }
        if (!remainingLower.isEmpty()) {
            // After a partial upgrade, keep remaining un-upgraded walls selected for quick follow-up
            selectedWallIds.clear();
            selectedWallIds.addAll(remainingLower);
            selectedBuildingId = remainingLower.get(0);
            return;
        }
        selectedWallIds.removeIf(id -> {
            BuildingInstance b = ClientVillageData.findBuilding(id);
            return b == null || b.getLevel() != anchorLv;
        });
        if (!selectedWallIds.contains(anchor.getId())) {
            selectedWallIds.add(anchor.getId());
        }
        if (selectedWallIds.size() <= 1) {
            selectedWallRowAxis = 0;
        }
    }

    private List<BuildingInstance> getActiveSelectedWalls(BuildingInstance anchor) {
        List<BuildingInstance> out = new ArrayList<>();
        if (anchor == null || !anchor.getType().isWall() || anchor.isBusy()) {
            return out;
        }
        int lv = anchor.getLevel();
        for (UUID id : selectedWallIds) {
            BuildingInstance b = ClientVillageData.findBuilding(id);
            if (b != null && b.getType().isWall() && !b.isBusy() && b.getLevel() == lv) {
                out.add(b);
            }
        }
        if (out.isEmpty()) {
            out.add(anchor);
        }
        return out;
    }

    private List<BuildingInstance> findContiguousWallRow(BuildingInstance anchor, int dx, int dz) {
        int lv = anchor.getLevel();
        int ay = anchor.getOrigin().getY();
        Map<Long, BuildingInstance> byXZ = new HashMap<>();
        for (BuildingInstance b : ClientVillageData.getBuildings()) {
            if (b.getType().isWall() && !b.isBusy() && b.getLevel() == lv
                    && Math.abs(b.getOrigin().getY() - ay) <= 1) {
                long key = (((long) b.getOrigin().getX()) << 32) ^ (b.getOrigin().getZ() & 0xFFFFFFFFL);
                byXZ.put(key, b);
            }
        }
        List<BuildingInstance> neg = new ArrayList<>();
        int cx = anchor.getOrigin().getX();
        int cz = anchor.getOrigin().getZ();
        for (int step = 1; step <= 100; step++) {
            int nx = cx - dx * step;
            int nz = cz - dz * step;
            BuildingInstance w = byXZ.get((((long) nx) << 32) ^ (nz & 0xFFFFFFFFL));
            if (w == null) break;
            neg.add(w);
        }
        List<BuildingInstance> pos = new ArrayList<>();
        for (int step = 1; step <= 100; step++) {
            int nx = cx + dx * step;
            int nz = cz + dz * step;
            BuildingInstance w = byXZ.get((((long) nx) << 32) ^ (nz & 0xFFFFFFFFL));
            if (w == null) break;
            pos.add(w);
        }
        Collections.reverse(neg);
        List<BuildingInstance> row = new ArrayList<>(neg.size() + 1 + pos.size());
        row.addAll(neg);
        row.add(anchor);
        row.addAll(pos);
        return row;
    }

    private List<BuildingInstance> findAllWallsOfLevel(int level) {
        List<BuildingInstance> list = new ArrayList<>();
        for (BuildingInstance b : ClientVillageData.getBuildings()) {
            if (b.getType().isWall() && !b.isBusy() && b.getLevel() == level) {
                list.add(b);
            }
        }
        list.sort(Comparator.comparingInt((BuildingInstance b) -> b.getOrigin().getX())
                .thenComparingInt(b -> b.getOrigin().getZ()));
        return list;
    }

    // =========================================================================
    // BATTLE HUD & CONTROLS (v0.6.0 Matchmaking & Raids)
    // =========================================================================
    private void ensureValidBattleTroopSelection() {
        if (selectedBattleTroop != null && ClientVillageData.getTroopCount(selectedBattleTroop) > 0) {
            return;
        }
        selectedBattleTroop = null;
        for (TroopType t : TroopType.values()) {
            if (ClientVillageData.getTroopCount(t) > 0) {
                selectedBattleTroop = t;
                return;
            }
        }
    }

    private boolean tryDeploySelectedTroopAtCursor() {
        if (selectedBattleTroop == null || ClientVillageData.getTroopCount(selectedBattleTroop) <= 0) {
            return false;
        }
        Vec3 pt = RtsRaycast.pickBattleGround(lastMouseX, lastMouseY, this.width, this.height, ClientBattleData.getGroundY());
        if (pt == null) return false;
        if (!ClientBattleData.canDeployAt(pt.x, pt.z)) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1.0F));
            PacketDistributor.sendToServer(new DeployTroopPayload(selectedBattleTroop, pt.x, pt.z));
            return false;
        }
        PacketDistributor.sendToServer(new DeployTroopPayload(selectedBattleTroop, pt.x, pt.z));
        return true;
    }

    private void requestEndBattleWithConfirm() {
        if (battleEndConfirm) {
            battleEndConfirm = false;
            PacketDistributor.sendToServer(EndBattlePayload.INSTANCE);
        } else {
            battleEndConfirm = true;
            battleEndConfirmExpiresMs = System.currentTimeMillis() + 3000L;
        }
    }

    private boolean handleBattleKeyPressed(int keyCode, int scanCode) {
        BattlePhase phase = ClientBattleData.getPhase();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || ClashCraftKeyMappings.TOGGLE_RTS.matches(keyCode, scanCode)) {
            if (phase == BattlePhase.ENDED || phase == BattlePhase.SCOUTING) {
                PacketDistributor.sendToServer(ReturnHomePayload.INSTANCE);
            } else if (phase == BattlePhase.FIGHTING) {
                requestEndBattleWithConfirm();
            }
            return true;
        }
        if (phase != BattlePhase.ENDED) {
            TroopType[] troops = TroopType.values();
            if (keyCode >= GLFW.GLFW_KEY_1 && keyCode < GLFW.GLFW_KEY_1 + troops.length) {
                TroopType chosen = troops[keyCode - GLFW.GLFW_KEY_1];
                if (ClientVillageData.getTroopCount(chosen) > 0) {
                    selectedBattleTroop = chosen;
                    playClick();
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_R) {
                RtsCameraController.centerOnActiveBattle();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_SPACE || keyCode == GLFW.GLFW_KEY_HOME) {
                RtsCameraController.centerOnActiveBattle();
                return true;
            }
        }
        return true;
    }

    private void renderBattleHud(GuiGraphics g, int mouseX, int mouseY) {
        BattlePhase phase = ClientBattleData.getPhase();
        boolean interactive = (phase == BattlePhase.SCOUTING || phase == BattlePhase.FIGHTING);

        // 0. HP bars above damaged enemy buildings
        if (phase != BattlePhase.ENDED) {
            renderBattleBuildingHpBars(g);
        }

        // 1. Top-left: enemy name, TH level & available loot
        int tlW = 166;
        int tlH = 68;
        CocUiStyle.drawRoundedGradient(g, 10, 10, tlW, tlH, 0xDD2B1E14, 0xDD1A110B, CocUiStyle.OUTLINE_DARK);
        Component enemyName = Component.translatable("battle.clashcraft.enemy." + ClientBattleData.getEnemyNameIndex());
        CocUiStyle.drawOutlinedString(g, this.font, enemyName.getString(), 18, 16, 0xFFFFE59E);
        CocUiStyle.drawOutlinedString(g, this.font,
                Component.translatable("gui.clashcraft.battle.th", ClientBattleData.getEnemyThLevel()).getString(),
                18, 27, 0xFFD6C7B2);
        int remGold = Math.max(0, ClientBattleData.getTotalGoldAvailable() - ClientBattleData.getGoldLooted());
        int remElix = Math.max(0, ClientBattleData.getTotalElixirAvailable() - ClientBattleData.getElixirLooted());
        CocUiStyle.drawScaledItem(g, ICON_GOLD, 16, 40, 0.72F);
        CocUiStyle.drawOutlinedString(g, this.font, remGold + "  (+" + ClientBattleData.getGoldLooted() + ")", 31, 42, COL_GOLD);
        CocUiStyle.drawScaledItem(g, ICON_ELIXIR, 16, 54, 0.72F);
        CocUiStyle.drawOutlinedString(g, this.font, remElix + "  (+" + ClientBattleData.getElixirLooted() + ")", 31, 56, COL_ELIXIR);
        uiBounds.add(new Rect(10, 10, tlW, tlH));

        // 2. Top-center: phase title & countdown timer
        if (interactive) {
            int remSec = ClientBattleData.getRemainingSeconds();
            int mm = remSec / 60;
            int ss = remSec % 60;
            String timeStr = String.format("%d:%02d", mm, ss);
            Component phaseTitle = Component.translatable(
                    phase == BattlePhase.SCOUTING ? "gui.clashcraft.battle.scouting" : "gui.clashcraft.battle.fighting");
            int tcW = 128;
            int tcX = (this.width - tcW) / 2;
            CocUiStyle.drawRoundedGradient(g, tcX, 10, tcW, 38, 0xDD3A2516, 0xDD1F130B, CocUiStyle.OUTLINE_DARK);
            CocUiStyle.drawOutlinedCenteredString(g, this.font, phaseTitle, this.width / 2, 16, 0xFFFFE59E);
            int timeCol = remSec <= 15 ? 0xFFFF5E5E : 0xFFFFFFFF;
            CocUiStyle.drawOutlinedCenteredString(g, this.font, timeStr, this.width / 2, 30, timeCol);
            uiBounds.add(new Rect(tcX, 10, tcW, 38));

            if (phase == BattlePhase.SCOUTING) {
                CocUiStyle.drawOutlinedCenteredString(g, this.font,
                        Component.translatable("gui.clashcraft.battle.deploy_hint"),
                        this.width / 2, 54, 0xFFFDE68A);
            }
        }

        // 3. Top-right: 3 stars & destruction progress bar
        int trW = 148;
        int trX = this.width - trW - 10;
        CocUiStyle.drawRoundedGradient(g, trX, 10, trW, 56, 0xDD2B1E14, 0xDD1A110B, CocUiStyle.OUTLINE_DARK);
        int stars = ClientBattleData.getStars();
        int pct = ClientBattleData.getDestructionPercent();
        drawStarRow(g, trX + trW / 2, 18, stars, 24);
        CocUiStyle.drawOutlinedCenteredString(g, this.font,
                Component.translatable("gui.clashcraft.battle.destruction", pct),
                trX + trW / 2, 36, 0xFFFFFFFF);
        int barX = trX + 12;
        int barW = trW - 24;
        g.fill(barX, 49, barX + barW, 57, 0xFF14100C);
        int fillW = (int) Math.round(barW * (Mth.clamp(pct, 0, 100) / 100.0));
        if (fillW > 0) {
            g.fill(barX + 1, 50, barX + fillW - 1, 56, stars > 0 ? 0xFFFACC15 : 0xFFEF4444);
        }
        uiBounds.add(new Rect(trX, 10, trW, 56));

        // 4. Bottom-left: End Battle / Return Home + Center camera
        if (interactive) {
            int by = this.height - 42;
            Component endLabel = (phase == BattlePhase.SCOUTING)
                    ? Component.translatable("gui.clashcraft.battle.return_home")
                    : Component.translatable(battleEndConfirm ? "gui.clashcraft.battle.confirm_end" : "gui.clashcraft.battle.end");
            int ew = Math.max(82, this.font.width(endLabel) + 18);
            Rect endRect = new Rect(10, by, ew, 30);
            boolean endHover = endRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, endRect.x, endRect.y, endRect.w, endRect.h,
                    CocUiStyle.BTN_RED, CocUiStyle.BTN_RED_HOVER, endHover, true);
            CocUiStyle.drawOutlinedCenteredString(g, this.font, endLabel, endRect.x + ew / 2, endRect.y + 10, 0xFFFFFFFF);
            dynamicButtons.add(new ClickRegion(endRect, true, () -> {
                playClick();
                if (phase == BattlePhase.SCOUTING) {
                    PacketDistributor.sendToServer(ReturnHomePayload.INSTANCE);
                } else {
                    requestEndBattleWithConfirm();
                }
            }));
            uiBounds.add(endRect);

            Rect centerRect = new Rect(10 + ew + 6, by, 30, 30);
            boolean cHover = centerRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, centerRect.x, centerRect.y, 30, 30,
                    CocUiStyle.BTN_BLUE, CocUiStyle.BTN_BLUE_HOVER, cHover, true);
            g.renderItem(ICON_COMPASS, centerRect.x + 7, centerRect.y + 6);
            dynamicButtons.add(new ClickRegion(centerRect, true, () -> {
                playClick();
                RtsCameraController.centerOnActiveBattle();
            }));
            uiBounds.add(centerRect);
        }

        // 5. Bottom-right: Next base button (during scouting only)
        if (phase == BattlePhase.SCOUTING) {
            int cost = ClientBattleData.getNextSearchCost();
            boolean canAfford = ClientVillageData.getGold() >= cost;
            int nw = 104;
            int nx = this.width - nw - 10;
            int ny = this.height - 50;
            Rect nextRect = new Rect(nx, ny, nw, 38);
            boolean nHover = nextRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, nx, ny, nw, 38,
                    CocUiStyle.BTN_ORANGE, CocUiStyle.BTN_ORANGE_HOVER, nHover, canAfford);
            CocUiStyle.drawOutlinedCenteredString(g, this.font,
                    Component.translatable("gui.clashcraft.battle.next"), nx + nw / 2, ny + 7, 0xFFFFFFFF);
            CocUiStyle.drawScaledItem(g, ICON_GOLD, nx + nw / 2 - 22, ny + 20, 0.7F);
            CocUiStyle.drawOutlinedString(g, this.font, String.valueOf(cost), nx + nw / 2 - 6, ny + 22,
                    canAfford ? COL_GOLD : 0xFFFF6B6B);
            dynamicButtons.add(new ClickRegion(nextRect, canAfford, () -> {
                playClick();
                PacketDistributor.sendToServer(FindBattlePayload.INSTANCE);
            }));
            uiBounds.add(nextRect);
        }

        // 6. Bottom-center: Troop deployment bar (1–N)
        if (interactive) {
            TroopType[] troops = TroopType.values();
            int gap = troops.length > 4 ? 4 : 6;
            int maxBarW = Math.max(180, this.width - 210);
            int slotW = Math.max(40, Math.min(58, (maxBarW - (troops.length - 1) * gap) / troops.length));
            int slotH = 62;
            int totalW = troops.length * slotW + (troops.length - 1) * gap;
            int startX = (this.width - totalW) / 2;
            int startY = this.height - slotH - 10;
            ensureValidBattleTroopSelection();

            for (int i = 0; i < troops.length; i++) {
                TroopType t = troops[i];
                int count = ClientVillageData.getTroopCount(t);
                int lv = ClientVillageData.getTroopLevel(t);
                boolean selected = (t == selectedBattleTroop && count > 0);
                int sx = startX + i * (slotW + gap);
                int sy = selected ? startY - 6 : startY;
                Rect r = new Rect(sx, sy, slotW, slotH);
                boolean hover = r.contains(mouseX, mouseY);

                int topCol = count <= 0 ? 0xFF524D47 : (selected ? 0xFFFFF3B0 : (hover ? 0xFFD9C6A5 : 0xFFC4B08D));
                int botCol = count <= 0 ? 0xFF33302C : (selected ? 0xFFE5A93C : 0xFF8C7756);
                int border = selected ? 0xFFFFE04A : CocUiStyle.OUTLINE_DARK;
                CocUiStyle.drawRoundedGradient(g, sx, sy, slotW, slotH, topCol, botCol, border);
                if (selected) {
                    g.renderOutline(sx - 1, sy - 1, slotW + 2, slotH + 2, 0xFFFFF59D);
                }

                // Hotkey badge & level
                CocUiStyle.drawOutlinedString(g, this.font, String.valueOf(i + 1), sx + 4, sy + 3, 0xFFE5E7EB);
                CocUiStyle.drawOutlinedString(g, this.font, "L" + lv, sx + slotW - 15, sy + 3, 0xFF93C5FD);

                // Icon
                CocUiStyle.drawScaledItem(g, t.getIcon(), sx + (slotW - 24) / 2, sy + 14, 1.5F);

                // Count
                String cntStr = "x" + count;
                CocUiStyle.drawOutlinedCenteredString(g, this.font, cntStr, sx + slotW / 2, sy + slotH - 13,
                        count > 0 ? 0xFFFFFFFF : 0xFF9CA3AF);

                final TroopType chosen = t;
                dynamicButtons.add(new ClickRegion(r, count > 0, () -> {
                    selectedBattleTroop = chosen;
                    playClick();
                }));
                if (hover) {
                    pendingTooltip = List.of(
                            t.getDisplayName().copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                            Component.translatable("gui.clashcraft.level_short", lv).withStyle(ChatFormatting.AQUA)
                    );
                }
                uiBounds.add(r);
            }

            // Update world hover ground point for deploy cursor
            if (!isOverUi(mouseX, mouseY)) {
                battleHoverGround = RtsRaycast.pickBattleGround(mouseX, mouseY, this.width, this.height, ClientBattleData.getGroundY());
            }
        }

        // 7. Victory / Defeat summary modal — reward-first, high-contrast end-of-raid panel
        if (phase == BattlePhase.ENDED) {
            g.fill(0, 0, this.width, this.height, 0xAA080A10);
            int mw = Math.min(this.width - 24, 360);
            int mh = Math.min(this.height - 24, 246);
            int mx = (this.width - mw) / 2;
            int my = (this.height - mh) / 2;
            boolean victory = stars > 0;
            int accent = victory ? 0xFFFFD44A : 0xFFFF7474;
            int edge = victory ? 0xFF8C5A14 : 0xFF7F2525;

            CocUiStyle.drawRoundedGradient(g, mx, my, mw, mh,
                    victory ? 0xFF59421E : 0xFF442628,
                    0xFF171923, CocUiStyle.OUTLINE_DARK);
            g.fill(mx + 4, my + 3, mx + mw - 4, my + 5, accent);
            CocUiStyle.drawRoundedBox(g, mx + 9, my + 32, mw - 18, mh - 41, 0xE8242732, edge);

            Component title = Component.translatable(victory ? "gui.clashcraft.battle.victory" : "gui.clashcraft.battle.defeat");
            CocUiStyle.drawOutlinedCenteredString(g, this.font, title, mx + mw / 2, my + 11, accent);
            CocUiStyle.drawOutlinedCenteredString(g, this.font,
                    Component.translatable("gui.clashcraft.battle.results"),
                    mx + mw / 2, my + 27, 0xFFD3D8E2);

            // Large star award row and destruction meter
            drawStarRow(g, mx + mw / 2, my + 55, stars, 42);
            CocUiStyle.drawOutlinedCenteredString(g, this.font,
                    Component.translatable("gui.clashcraft.battle.destruction", pct),
                    mx + mw / 2, my + 78, 0xFFF4F5F7);
            int resultBarX = mx + 24;
            int barY = my + 96;
            int resultBarW = mw - 48;
            g.fill(resultBarX, barY, resultBarX + resultBarW, barY + 9, 0xFF0E1118);
            int resultBarFilled = Math.max(0, Math.min(resultBarW, Math.round(resultBarW * pct / 100.0F)));
            if (resultBarFilled > 0) {
                g.fillGradient(resultBarX + 1, barY + 1, resultBarX + resultBarFilled, barY + 8,
                        victory ? 0xFFFFD84D : 0xFFF36B6B, victory ? 0xFFF59E0B : 0xFFB83245);
            }

            // Two reward cards make collected loot the visual focus
            int cardGap = 8;
            int cardW = (mw - 48 - cardGap) / 2;
            int cardY = my + 113;
            int cardH = 51;
            int goldX = mx + 20;
            int elixirX = goldX + cardW + cardGap;
            CocUiStyle.drawRoundedBox(g, goldX, cardY, cardW, cardH, 0xFF332B1B, 0xFF8A6A2A);
            CocUiStyle.drawRoundedBox(g, elixirX, cardY, cardW, cardH, 0xFF302033, 0xFF7C3E88);
            g.drawString(this.font, Component.translatable("gui.clashcraft.gold"), goldX + 8, cardY + 6, 0xFFE7C56A, false);
            g.drawString(this.font, Component.translatable("gui.clashcraft.elixir"), elixirX + 8, cardY + 6, 0xFFE2A0EA, false);
            g.renderItem(ICON_GOLD, goldX + 8, cardY + 23);
            g.renderItem(ICON_ELIXIR, elixirX + 8, cardY + 23);
            CocUiStyle.drawOutlinedString(g, this.font, "+" + ClientBattleData.getGoldLooted(), goldX + 29, cardY + 28, COL_GOLD);
            CocUiStyle.drawOutlinedString(g, this.font, "+" + ClientBattleData.getElixirLooted(), elixirX + 29, cardY + 28, COL_ELIXIR);

            // Deployed army strip
            Component usedLabel = Component.translatable("gui.clashcraft.battle.troops_used");
            g.drawCenteredString(this.font, usedLabel, mx + mw / 2, my + 171, 0xFFB8C0CE);
            int usedTypes = 0;
            for (TroopType t : TroopType.values()) if (ClientBattleData.getDeployedCount(t) > 0) usedTypes++;
            int groupW = usedTypes * 34;
            int troopX = mx + (mw - groupW) / 2;
            for (TroopType t : TroopType.values()) {
                int deployed = ClientBattleData.getDeployedCount(t);
                if (deployed <= 0) continue;
                g.renderItem(t.getIcon(), troopX, my + 184);
                CocUiStyle.drawBadge(g, this.font, troopX + 15, my + 184, String.valueOf(deployed),
                        0xFF38BDF8, 0xFF0369A1);
                troopX += 34;
            }

            int bw = Math.min(184, mw - 48);
            int bx = mx + (mw - bw) / 2;
            int by = my + mh - 37;
            Rect retRect = new Rect(bx, by, bw, 28);
            boolean rHover = retRect.contains(mouseX, mouseY);
            CocUiStyle.drawGlossyButton(g, bx, by, bw, 28, CocUiStyle.BTN_GREEN, CocUiStyle.BTN_GREEN_HOVER, rHover, true);
            CocUiStyle.drawOutlinedCenteredString(g, this.font,
                    Component.translatable("gui.clashcraft.battle.return_home"), bx + bw / 2, by + 9, 0xFFFFFFFF);
            dynamicButtons.add(new ClickRegion(retRect, true, () -> {
                playClick();
                PacketDistributor.sendToServer(ReturnHomePayload.INSTANCE);
            }));
            uiBounds.add(new Rect(mx, my, mw, mh));
        }
    }

    private void drawStarRow(GuiGraphics g, int centerX, int y, int earnedStars, int spacing) {
        for (int i = 0; i < 3; i++) {
            int sx = centerX + (i - 1) * spacing;
            boolean lit = i < earnedStars;
            CocUiStyle.drawOutlinedCenteredString(g, this.font, lit ? "★" : "☆", sx, y,
                    lit ? 0xFFFFE04A : 0xFF6B7280);
        }
    }

    private void renderBattleBuildingHpBars(GuiGraphics g) {
        for (BattleBuilding b : ClientBattleData.getBuildings()) {
            if (b.isDestroyed() || b.getHp() >= b.getMaxHp()) continue;
            double[] proj = RtsRaycast.projectToGui(b.getTopCenter(), this.width, this.height);
            if (proj == null) continue;
            int px = (int) Math.round(proj[0]);
            int py = (int) Math.round(proj[1]);
            int w = b.getType().isWall() ? 18 : 34;
            int h = 5;
            g.fill(px - w / 2 - 1, py - 1, px + w / 2 + 1, py + h + 1, 0xCC111111);
            float frac = b.getHpRatio();
            int fw = Math.max(1, Math.round(w * frac));
            int col = frac > 0.5F ? 0xFF4ADE80 : (frac > 0.25F ? 0xFFFACC15 : 0xFFEF4444);
            g.fill(px - w / 2, py, px - w / 2 + fw, py + h, col);
        }
    }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
