package com.zottaks.clashcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.zottaks.clashcraft.building.BuildingBuilder;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingLevelStats;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import com.zottaks.clashcraft.network.CollectAllPayload;
import com.zottaks.clashcraft.network.CollectResourcePayload;
import com.zottaks.clashcraft.network.DemolishBuildingPayload;
import com.zottaks.clashcraft.network.PlaceBuildingPayload;
import com.zottaks.clashcraft.network.UpgradeBuildingPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class RtsScreen extends Screen {
    private static final int COL_PANEL_BG = 0xD91A1612;
    private static final int COL_PANEL_HEADER = 0xE62B2219;
    private static final int COL_PANEL_BORDER = 0xFFB88A44;
    private static final int COL_PANEL_BORDER_DIM = 0xFF5C4728;
    private static final int COL_GOLD = 0xFFFACC15;
    private static final int COL_ELIXIR = 0xFFE879F9;
    private static final int COL_TEXT = 0xFFF5EFE6;
    private static final int COL_MUTED = 0xFFB8AEA0;
    private static final int COL_GREEN_BG = 0xE6216E39;
    private static final int COL_GREEN_HOVER = 0xF22D8A4B;
    private static final int COL_RED_BG = 0xE67F1D1D;
    private static final int COL_RED_HOVER = 0xF2A62626;
    private static final int COL_DISABLED_BG = 0xCC3A3530;

    private static final ItemStack ICON_GOLD = new ItemStack(Items.GOLD_INGOT);
    private static final ItemStack ICON_ELIXIR = new ItemStack(Items.AMETHYST_SHARD);
    private static final ItemStack ICON_BUILDER = new ItemStack(Items.IRON_PICKAXE);

    private static final int DOCK_CARD_W = 104;
    private static final int DOCK_CARD_H = 60;
    private static final int DOCK_GAP = 6;
    private static final int DOCK_BOTTOM_MARGIN = 20;

    private static final int INSPECTOR_W = 216;

    private BuildingType placingType = null;
    private BlockPos ghostOrigin = null;
    private String ghostErrorKey = null;

    private UUID selectedBuildingId = null;
    private UUID hoveredBuildingId = null;

    private UUID demolishConfirmId = null;
    private long demolishConfirmExpiresMs = 0L;

    private boolean middleDragging = false;
    private boolean rightDragging = false;
    private boolean rightDraggedDistance = false;
    private double rightPressX;
    private double rightPressY;

    private final List<ClickRegion> dynamicButtons = new ArrayList<>();
    private final List<Rect> uiBounds = new ArrayList<>();
    private List<Component> pendingTooltip = null;
    private int lastMouseX;
    private int lastMouseY;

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

    public BuildingType getPlacingType() {
        return placingType;
    }

    public BlockPos getGhostOrigin() {
        return ghostOrigin;
    }

    public boolean isGhostValid() {
        return ghostOrigin != null && ghostErrorKey == null;
    }

    public UUID getSelectedBuildingId() {
        return selectedBuildingId;
    }

    public UUID getHoveredBuildingId() {
        return hoveredBuildingId;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Intentionally empty: keep the orthographic 3D world crisp and unblurred.
    }

    @Override
    public void tick() {
        super.tick();
        Minecraft mc = Minecraft.getInstance();
        long window = mc.getWindow().getWindow();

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

        // Clear selection if the building was removed/cleared
        if (selectedBuildingId != null && ClientVillageData.findBuilding(selectedBuildingId) == null) {
            selectedBuildingId = null;
        }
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

        // 1. Floating badges above buildings in world space (behind main HUD)
        renderWorldBadges(g, mouseX, mouseY);

        // 2. Top resource bar & exit button
        renderTopBar(g, mouseX, mouseY);

        // 3. Top-center banner (toast / no-TH hint / placement invalid reason)
        renderBanner(g);

        // 4. Right-side selected building inspector
        BuildingInstance selected = ClientVillageData.findBuilding(selectedBuildingId);
        if (selected != null) {
            renderInspector(g, selected, mouseX, mouseY);
        }

        // 5. Bottom build dock + control hint line
        renderBuildDock(g, mouseX, mouseY);
        renderBottomHint(g);

        // 6. Update world hover/placement target if cursor is not over a UI panel
        if (isOverUi(mouseX, mouseY)) {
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

    private void updateWorldCursor(int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        RtsRaycast.Ray ray = RtsRaycast.screenToWorldRay(mouseX, mouseY, this.width, this.height);
        if (placingType != null) {
            hoveredBuildingId = null;
            ghostOrigin = RtsRaycast.pickGroundForBuilding(ray, placingType);
            ghostErrorKey = ghostOrigin != null ? validatePlacementClient(placingType, ghostOrigin) : null;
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
        if (ClientVillageData.countByType(type) >= type.getMaxCount(thLevel)) {
            return "gui.clashcraft.place_invalid_limit";
        }
        if (ClientVillageData.getBuildersFree() <= 0) {
            return "gui.clashcraft.place_invalid_builders";
        }
        BuildingLevelStats lv1 = type.getStats(1);
        if (!ClientVillageData.canAfford(lv1.goldCost(), lv1.elixirCost())) {
            return "gui.clashcraft.place_invalid_resources";
        }
        if (ClientVillageData.overlapsAny(origin, type)) {
            return "gui.clashcraft.place_invalid_overlap";
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !BuildingBuilder.isTerrainSuitable(mc.level, origin, type)) {
            return "gui.clashcraft.place_invalid_terrain";
        }
        return null;
    }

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
            if (cy < 42 || cy > this.height - DOCK_CARD_H - 36) {
                continue;
            }

            if (b.isBusy()) {
                int bw = 64;
                int bh = 18;
                int bx = cx - bw / 2;
                int by = cy - bh;
                float progress = b.getProgress(nowTick);
                int remSec = (int) Math.ceil(b.getRemainingTicks(nowTick) / 20.0);
                Component timeText = ClientVillageData.formatDuration(remSec);

                g.fill(bx, by, bx + bw, by + bh, 0xD91A1612);
                g.renderOutline(bx, by, bw, bh, 0xFFF59E0B);
                int barW = bw - 6;
                int fillW = Math.round(barW * progress);
                g.fill(bx + 3, by + bh - 6, bx + 3 + barW, by + bh - 3, 0xFF3B2F1E);
                g.fill(bx + 3, by + bh - 6, bx + 3 + fillW, by + bh - 3, 0xFF22C55E);
                g.drawCenteredString(this.font, timeText, cx, by + 2, 0xFFFDE68A);
            } else {
                int stored = b.getStoredWhole();
                boolean isGold = b.getType().producesGold();
                String label = "+" + stored;
                int bw = Math.max(46, 24 + this.font.width(label));
                int bh = 20;
                int bx = cx - bw / 2;
                int by = cy - bh;
                Rect rect = new Rect(bx, by, bw, bh);
                boolean hover = rect.contains(mouseX, mouseY) && placingType == null;

                int border = isGold ? COL_GOLD : COL_ELIXIR;
                int bg = hover ? (isGold ? 0xF0524010 : 0xF0541862) : 0xDE1E1915;
                g.fill(bx, by, bx + bw, by + bh, bg);
                g.renderOutline(bx, by, bw, bh, border);
                g.renderItem(isGold ? ICON_GOLD : ICON_ELIXIR, bx + 3, by + 2);
                g.drawString(this.font, label, bx + 20, by + 6, border, true);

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
    }

    private void renderTopBar(GuiGraphics g, int mouseX, int mouseY) {
        int y = 8;
        int x = 10;

        // Gold pill
        x += drawResourcePill(g, x, y, ICON_GOLD, ClientVillageData.getGold(), ClientVillageData.getGoldCapacity(), COL_GOLD) + 8;
        // Elixir pill
        x += drawResourcePill(g, x, y, ICON_ELIXIR, ClientVillageData.getElixir(), ClientVillageData.getElixirCapacity(), COL_ELIXIR) + 8;
        // Builders pill
        int free = ClientVillageData.getBuildersFree();
        int total = ClientVillageData.getBuildersTotal();
        String bText = free + " / " + total;
        int bw = 30 + this.font.width(bText);
        int bh = 26;
        g.fill(x, y, x + bw, y + bh, COL_PANEL_BG);
        g.renderOutline(x, y, bw, bh, free > 0 ? COL_PANEL_BORDER : 0xFFEF4444);
        g.renderItem(ICON_BUILDER, x + 5, y + 5);
        g.drawString(this.font, bText, x + 24, y + 9, free > 0 ? 0xFF86EFAC : 0xFFFCA5A5, true);
        uiBounds.add(new Rect(x, y, bw, bh));
        x += bw + 8;

        // Collect all button (visible when any collector has resources)
        int collectable = ClientVillageData.getTotalCollectable();
        if (collectable > 0) {
            Component label = Component.translatable("gui.clashcraft.collect_all");
            int cw = Math.max(82, this.font.width(label) + 18);
            Rect rect = new Rect(x, y, cw, bh);
            boolean hover = rect.contains(mouseX, mouseY);
            g.fill(rect.x, rect.y, rect.x + rect.w, rect.y + rect.h, hover ? COL_GREEN_HOVER : COL_GREEN_BG);
            g.renderOutline(rect.x, rect.y, rect.w, rect.h, 0xFF86EFAC);
            g.drawCenteredString(this.font, label, rect.x + rect.w / 2, rect.y + 9, COL_TEXT);
            dynamicButtons.add(new ClickRegion(rect, true, () -> {
                playClick();
                PacketDistributor.sendToServer(CollectAllPayload.INSTANCE);
            }));
            uiBounds.add(rect);
        }

        // Top-right exit button
        Component exitLabel = Component.translatable("gui.clashcraft.exit");
        int ew = Math.max(76, this.font.width(exitLabel) + 18);
        Rect exitRect = new Rect(this.width - ew - 10, y, ew, bh);
        boolean exitHover = exitRect.contains(mouseX, mouseY);
        g.fill(exitRect.x, exitRect.y, exitRect.x + exitRect.w, exitRect.y + exitRect.h, exitHover ? COL_RED_HOVER : COL_PANEL_BG);
        g.renderOutline(exitRect.x, exitRect.y, exitRect.w, exitRect.h, exitHover ? 0xFFFCA5A5 : COL_PANEL_BORDER);
        g.drawCenteredString(this.font, exitLabel, exitRect.x + exitRect.w / 2, exitRect.y + 9, COL_TEXT);
        dynamicButtons.add(new ClickRegion(exitRect, true, () -> {
            playClick();
            onClose();
        }));
        uiBounds.add(exitRect);
    }

    private int drawResourcePill(GuiGraphics g, int x, int y, ItemStack icon, long value, long cap, int color) {
        String text = value + " / " + cap;
        int w = Math.max(118, 30 + this.font.width(text));
        int h = 26;
        g.fill(x, y, x + w, y + h, COL_PANEL_BG);
        g.renderOutline(x, y, w, h, COL_PANEL_BORDER);

        float ratio = Math.max(0.0F, Math.min(1.0F, (float) value / (float) Math.max(1L, cap)));
        int barX = x + 24;
        int barY = y + h - 6;
        int barW = w - 30;
        g.fill(barX, barY, barX + barW, barY + 3, 0xFF332B22);
        g.fill(barX, barY, barX + Math.round(barW * ratio), barY + 3, color);

        g.renderItem(icon, x + 5, y + 5);
        g.drawString(this.font, text, barX, y + 6, color, true);
        uiBounds.add(new Rect(x, y, w, h));
        return w;
    }

    private void renderBanner(GuiGraphics g) {
        Component text = null;
        int bg = 0xD9292014;
        int border = COL_PANEL_BORDER;
        int textColor = COL_TEXT;

        Component toast = ClientVillageData.getActiveToast();
        if (toast != null) {
            text = toast;
            boolean err = ClientVillageData.isToastError();
            int alpha = Math.max(40, Math.round(225 * ClientVillageData.getToastAlpha()));
            bg = (alpha << 24) | (err ? 0x5C1515 : 0x154A28);
            border = (alpha << 24) | (err ? 0xF87171 : 0x4ADE80);
        } else if (placingType != null && ghostErrorKey != null) {
            text = Component.translatable(ghostErrorKey);
            bg = 0xD95C1515;
            border = 0xFFF87171;
        } else if (ClientVillageData.isSynced() && ClientVillageData.getTownHall() == null) {
            text = Component.translatable("gui.clashcraft.hint_no_th");
            bg = 0xD93E2B0E;
            border = COL_GOLD;
            textColor = 0xFFFEF08A;
        }

        if (text == null) {
            return;
        }
        int tw = this.font.width(text) + 22;
        int th = 22;
        int tx = (this.width - tw) / 2;
        int ty = 42;
        g.fill(tx, ty, tx + tw, ty + th, bg);
        g.renderOutline(tx, ty, tw, th, border);
        g.drawCenteredString(this.font, text, this.width / 2, ty + 7, textColor);
    }

    private void renderInspector(GuiGraphics g, BuildingInstance b, int mouseX, int mouseY) {
        BuildingType type = b.getType();
        int px = this.width - INSPECTOR_W - 10;
        int py = 46;
        int innerX = px + 10;
        int innerW = INSPECTOR_W - 20;

        List<FormattedCharSequence> descLines = this.font.split(type.getDescription(), innerW);
        int ph = 156 + descLines.size() * 10;
        if (type.isCollector()) {
            ph += 28;
            if (!b.isBusy() && b.getStoredWhole() > 0) {
                ph += 26;
            }
        }
        if (b.isBusy()) {
            ph += 14;
        } else if (b.getNextStats() != null) {
            ph += 14;
        }

        Rect panelRect = new Rect(px, py, INSPECTOR_W, ph);
        uiBounds.add(panelRect);

        g.fill(px, py, px + INSPECTOR_W, py + ph, COL_PANEL_BG);
        g.fill(px, py, px + INSPECTOR_W, py + 32, COL_PANEL_HEADER);
        g.fill(px, py, px + INSPECTOR_W, py + 3, type.getAccentColor());
        g.renderOutline(px, py, INSPECTOR_W, ph, COL_PANEL_BORDER);

        // Header
        g.renderItem(type.getIcon(), px + 8, py + 9);
        g.drawString(this.font, type.getDisplayName(), px + 28, py + 8, COL_TEXT, true);
        String lvlStr = b.getLevel() == 0
                ? "0 / " + type.getMaxLevel()
                : Component.translatable("gui.clashcraft.level", b.getLevel(), type.getMaxLevel()).getString();
        g.drawString(this.font, lvlStr, px + 28, py + 19, COL_GOLD, false);

        // Close button
        Rect closeRect = new Rect(px + INSPECTOR_W - 22, py + 8, 16, 16);
        boolean closeHover = closeRect.contains(mouseX, mouseY);
        g.fill(closeRect.x, closeRect.y, closeRect.x + closeRect.w, closeRect.y + closeRect.h, closeHover ? 0xAA802020 : 0x66000000);
        g.drawCenteredString(this.font, "×", closeRect.x + 8, closeRect.y + 4, COL_TEXT);
        dynamicButtons.add(new ClickRegion(closeRect, true, () -> {
            playClick();
            selectedBuildingId = null;
            demolishConfirmId = null;
        }));

        int cy = py + 40;
        for (FormattedCharSequence line : descLines) {
            g.drawString(this.font, line, innerX, cy, COL_MUTED, false);
            cy += 10;
        }
        cy += 6;

        // Stats
        BuildingLevelStats stats = b.getCurrentStats();
        g.fill(innerX, cy, innerX + innerW, cy + 1, 0x55B88A44);
        cy += 6;

        if (type == BuildingType.TOWN_HALL) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.th_capacity", stats.goldCapacityBonus()), innerX, cy, COL_TEXT, false);
            cy += 14;
        } else if (type == BuildingType.GOLD_STORAGE) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.capacity_bonus", stats.goldCapacityBonus()), innerX, cy, COL_GOLD, false);
            cy += 14;
        } else if (type == BuildingType.ELIXIR_STORAGE) {
            g.drawString(this.font, Component.translatable("gui.clashcraft.capacity_bonus", stats.elixirCapacityBonus()), innerX, cy, COL_ELIXIR, false);
            cy += 14;
        } else if (type.isCollector()) {
            int prodPerMin = (int) Math.round(ClashCraftConfig.scaledProductionPerMinute(stats.productionPerMinute()));
            int stored = b.getStoredWhole();
            int cap = stats.internalStorage();
            int resColor = type.producesGold() ? COL_GOLD : COL_ELIXIR;
            g.drawString(this.font, Component.translatable("gui.clashcraft.production", prodPerMin), innerX, cy, COL_TEXT, false);
            cy += 12;
            g.drawString(this.font, Component.translatable("gui.clashcraft.stored", stored, cap), innerX, cy, resColor, false);
            cy += 11;
            float fill = Math.max(0.0F, Math.min(1.0F, (float) stored / (float) Math.max(1, cap)));
            g.fill(innerX, cy, innerX + innerW, cy + 5, 0xFF332B22);
            g.fill(innerX, cy, innerX + Math.round(innerW * fill), cy + 5, resColor);
            cy += 11;

            if (!b.isBusy() && stored > 0) {
                Rect colRect = new Rect(innerX, cy, innerW, 20);
                boolean hover = colRect.contains(mouseX, mouseY);
                g.fill(colRect.x, colRect.y, colRect.x + colRect.w, colRect.y + colRect.h, hover ? COL_GREEN_HOVER : COL_GREEN_BG);
                g.renderOutline(colRect.x, colRect.y, colRect.w, colRect.h, resColor);
                g.drawCenteredString(this.font, Component.translatable("gui.clashcraft.collect", stored), innerX + innerW / 2, cy + 6, COL_TEXT);
                UUID id = b.getId();
                dynamicButtons.add(new ClickRegion(colRect, true, () -> {
                    playClick();
                    PacketDistributor.sendToServer(new CollectResourcePayload(id));
                }));
                cy += 26;
            }
        }

        cy += 4;
        if (b.isBusy()) {
            long nowTick = ClientVillageData.getEstimatedServerTick();
            float progress = b.getProgress(nowTick);
            int remSec = (int) Math.ceil(b.getRemainingTicks(nowTick) / 20.0);
            Component status = b.isInitialConstruction()
                    ? Component.translatable("gui.clashcraft.building_status", ClientVillageData.formatDuration(remSec))
                    : Component.translatable("gui.clashcraft.upgrading_status", b.getTargetLevel(), ClientVillageData.formatDuration(remSec));
            g.drawString(this.font, status, innerX, cy, 0xFFFDE68A, false);
            cy += 13;
            g.fill(innerX, cy, innerX + innerW, cy + 8, 0xFF332B22);
            g.fill(innerX, cy, innerX + Math.round(innerW * progress), cy + 8, 0xFF22C55E);
            g.renderOutline(innerX, cy, innerW, 8, 0xFF86EFAC);
            cy += 16;
        } else {
            BuildingLevelStats next = b.getNextStats();
            if (next != null) {
                int thLevel = ClientVillageData.getTownHallLevel();
                boolean thOk = thLevel >= next.requiredTownHallLevel();
                boolean builderOk = ClientVillageData.getBuildersFree() > 0;
                boolean afford = ClientVillageData.canAfford(next.goldCost(), next.elixirCost());
                boolean canUpgrade = thOk && builderOk && afford;

                Rect upRect = new Rect(innerX, cy, innerW, 24);
                boolean hover = canUpgrade && upRect.contains(mouseX, mouseY);
                g.fill(upRect.x, upRect.y, upRect.x + upRect.w, upRect.y + upRect.h,
                        canUpgrade ? (hover ? COL_GREEN_HOVER : COL_GREEN_BG) : COL_DISABLED_BG);
                g.renderOutline(upRect.x, upRect.y, upRect.w, upRect.h, canUpgrade ? 0xFF86EFAC : COL_PANEL_BORDER_DIM);

                Component btnLabel = !thOk
                        ? Component.translatable("gui.clashcraft.requires_th", next.requiredTownHallLevel())
                        : Component.translatable("gui.clashcraft.upgrade", next.level());
                g.drawCenteredString(this.font, btnLabel, innerX + innerW / 2, cy + 8, canUpgrade ? COL_TEXT : COL_MUTED);
                UUID id = b.getId();
                dynamicButtons.add(new ClickRegion(upRect, canUpgrade, () -> {
                    playClick();
                    PacketDistributor.sendToServer(new UpgradeBuildingPayload(id));
                }));
                cy += 28;

                int scaledSec = Math.max(1, (ClashCraftConfig.scaledBuildTicks(next.buildSeconds()) + 19) / 20);
                Component costLine = Component.empty()
                        .append(formatCost(next.goldCost(), next.elixirCost()))
                        .append("  •  ")
                        .append(ClientVillageData.formatDuration(scaledSec));
                int costColor = !afford ? 0xFFFCA5A5 : (!builderOk ? 0xFFFDE68A : COL_MUTED);
                g.drawCenteredString(this.font, costLine, innerX + innerW / 2, cy, costColor);
                cy += 14;
            } else {
                g.fill(innerX, cy, innerX + innerW, cy + 20, 0x664D3B14);
                g.renderOutline(innerX, cy, innerW, 20, COL_GOLD);
                g.drawCenteredString(this.font, Component.translatable("gui.clashcraft.max_level"), innerX + innerW / 2, cy + 6, COL_GOLD);
                cy += 26;
            }
        }

        // Demolish button pinned near panel bottom
        boolean confirming = b.getId().equals(demolishConfirmId);
        int demY = py + ph - 28;
        Rect demRect = new Rect(innerX, demY, innerW, 18);
        boolean demHover = demRect.contains(mouseX, mouseY);
        g.fill(demRect.x, demRect.y, demRect.x + demRect.w, demRect.y + demRect.h,
                confirming ? (demHover ? 0xFFDC2626 : 0xFFB91C1C) : (demHover ? COL_RED_BG : 0x99301A1A));
        g.renderOutline(demRect.x, demRect.y, demRect.w, demRect.h, confirming ? 0xFFFECACA : 0xFF7F1D1D);
        g.drawCenteredString(this.font,
                Component.translatable(confirming ? "gui.clashcraft.demolish_confirm" : "gui.clashcraft.demolish"),
                innerX + innerW / 2, demY + 5, confirming ? 0xFFFFFFFF : 0xFFFCA5A5);
        UUID id = b.getId();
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

    private void renderBuildDock(GuiGraphics g, int mouseX, int mouseY) {
        BuildingType[] types = BuildingType.values();
        int totalW = types.length * DOCK_CARD_W + (types.length - 1) * DOCK_GAP;
        int startX = (this.width - totalW) / 2;
        int baseY = this.height - DOCK_CARD_H - DOCK_BOTTOM_MARGIN;

        int thLevel = ClientVillageData.getTownHallLevel();

        for (int i = 0; i < types.length; i++) {
            BuildingType type = types[i];
            boolean isPlacing = type == placingType;
            int cx = startX + i * (DOCK_CARD_W + DOCK_GAP);
            int cy = baseY - (isPlacing ? 6 : 0);
            Rect rect = new Rect(cx, cy, DOCK_CARD_W, DOCK_CARD_H);
            boolean hover = rect.contains(mouseX, mouseY);

            int count = ClientVillageData.countByType(type);
            int max = type.getMaxCount(thLevel);
            BuildingLevelStats lv1 = type.getStats(1);
            boolean needsTh = type != BuildingType.TOWN_HALL && thLevel < 1;
            boolean atLimit = !needsTh && count >= max;
            boolean afford = ClientVillageData.canAfford(lv1.goldCost(), lv1.elixirCost());
            boolean enabled = !needsTh && !atLimit;

            int bg = isPlacing ? 0xEB224F32 : (hover && enabled ? 0xE62E261E : (enabled ? COL_PANEL_BG : 0xCC191614));
            int border = isPlacing ? 0xFF4ADE80 : (hover && enabled ? COL_GOLD : (enabled ? COL_PANEL_BORDER : COL_PANEL_BORDER_DIM));

            g.fill(cx, cy, cx + DOCK_CARD_W, cy + DOCK_CARD_H, bg);
            g.fill(cx, cy, cx + DOCK_CARD_W, cy + 3, enabled ? type.getAccentColor() : 0xFF4B443C);
            g.renderOutline(cx, cy, DOCK_CARD_W, DOCK_CARD_H, border);

            // Hotkey badge
            g.drawString(this.font, String.valueOf(i + 1), cx + 5, cy + 6, COL_MUTED, false);

            // Count badge
            String countStr = count + "/" + max;
            g.drawString(this.font, countStr, cx + DOCK_CARD_W - this.font.width(countStr) - 5, cy + 6,
                    atLimit ? 0xFFFCA5A5 : 0xFFD6CFC4, false);

            // Icon
            g.renderItem(type.getIcon(), cx + (DOCK_CARD_W - 16) / 2, cy + 12);

            // Name (truncated cleanly if needed)
            String nameStr = type.getDisplayName().getString();
            if (this.font.width(nameStr) > DOCK_CARD_W - 8) {
                nameStr = this.font.plainSubstrByWidth(nameStr, DOCK_CARD_W - 14) + "…";
            }
            g.drawCenteredString(this.font, nameStr, cx + DOCK_CARD_W / 2, cy + 32, enabled ? COL_TEXT : COL_MUTED);

            // Cost / status line
            Component sub;
            int subColor;
            if (needsTh) {
                sub = Component.translatable("gui.clashcraft.need_th_first");
                subColor = 0xFFFCA5A5;
            } else if (atLimit) {
                sub = Component.translatable("gui.clashcraft.limit_reached", count, max);
                subColor = 0xFFFCA5A5;
            } else {
                sub = formatCost(lv1.goldCost(), lv1.elixirCost());
                if (lv1.goldCost() == 0 && lv1.elixirCost() == 0) {
                    subColor = 0xFF86EFAC;
                } else if (!afford) {
                    subColor = 0xFFFCA5A5;
                } else {
                    subColor = lv1.goldCost() > 0 ? COL_GOLD : COL_ELIXIR;
                }
            }
            g.drawCenteredString(this.font, sub, cx + DOCK_CARD_W / 2, cy + 45, subColor);

            dynamicButtons.add(new ClickRegion(rect, true, () -> selectBuildingToPlace(type)));
            uiBounds.add(rect);

            if (hover) {
                int scaledSec = Math.max(1, (ClashCraftConfig.scaledBuildTicks(lv1.buildSeconds()) + 19) / 20);
                List<Component> tip = new ArrayList<>();
                tip.add(type.getDisplayName().copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                tip.add(type.getDescription().copy().withStyle(ChatFormatting.GRAY));
                tip.add(Component.translatable("gui.clashcraft.size", type.getSizeX(), type.getSizeZ()).withStyle(ChatFormatting.DARK_GRAY));
                tip.add(Component.empty()
                        .append(formatCost(lv1.goldCost(), lv1.elixirCost()).copy().withStyle(afford ? ChatFormatting.YELLOW : ChatFormatting.RED))
                        .append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(ClientVillageData.formatDuration(scaledSec).copy().withStyle(ChatFormatting.AQUA)));
                pendingTooltip = tip;
            }
        }
    }

    private void renderBottomHint(GuiGraphics g) {
        Component hint = placingType != null
                ? Component.translatable("gui.clashcraft.hint_placing")
                : Component.translatable("gui.clashcraft.hint_controls");
        g.drawCenteredString(this.font, hint, this.width / 2, this.height - 12, 0xCCDED7CC);
    }

    private Component formatCost(long gold, long elixir) {
        if (gold <= 0 && elixir <= 0) {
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

    private void selectBuildingToPlace(BuildingType type) {
        playClick();
        if (placingType == type) {
            placingType = null;
            ghostOrigin = null;
            ghostErrorKey = null;
        } else {
            placingType = type;
            selectedBuildingId = null;
            demolishConfirmId = null;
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

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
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
            // Check buttons in reverse order so top-most HUD wins over floating world badges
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

            // World click
            RtsRaycast.Ray ray = RtsRaycast.screenToWorldRay(mouseX, mouseY, this.width, this.height);
            if (placingType != null) {
                BlockPos origin = RtsRaycast.pickGroundForBuilding(ray, placingType);
                if (origin != null) {
                    boolean locallyValid = validatePlacementClient(placingType, origin) == null;
                    PacketDistributor.sendToServer(new PlaceBuildingPayload(placingType, origin));
                    playClick();
                    if (locallyValid) {
                        int remaining = placingType.getMaxCount(ClientVillageData.getTownHallLevel()) - ClientVillageData.countByType(placingType) - 1;
                        if (remaining <= 0) {
                            placingType = null;
                            ghostOrigin = null;
                            ghostErrorKey = null;
                        }
                    }
                }
                return true;
            } else {
                BuildingInstance hit = RtsRaycast.pickBuilding(ray, ClientVillageData.getBuildings());
                selectedBuildingId = hit != null ? hit.getId() : null;
                demolishConfirmId = null;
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
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            middleDragging = false;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            boolean wasClick = rightDragging && !rightDraggedDistance;
            rightDragging = false;
            rightDraggedDistance = false;
            if (wasClick) {
                if (placingType != null) {
                    placingType = null;
                    ghostOrigin = null;
                    ghostErrorKey = null;
                } else {
                    selectedBuildingId = null;
                    demolishConfirmId = null;
                }
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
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
        if (scrollY != 0.0) {
            RtsCameraController.adjustZoom(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ClashCraftKeyMappings.TOGGLE_RTS.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (placingType != null) {
                placingType = null;
                ghostOrigin = null;
                ghostErrorKey = null;
                return true;
            }
            onClose();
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
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_5) {
            int idx = keyCode - GLFW.GLFW_KEY_1;
            BuildingType[] types = BuildingType.values();
            if (idx < types.length) {
                selectBuildingToPlace(types[idx]);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        RtsCameraController.disable();
    }

    @Override
    public void removed() {
        super.removed();
        RtsCameraController.onScreenRemoved();
    }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
