package com.zottaks.clashcraft.village;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Styles for the village's checkerboard floor and decorative outer border. */
public enum BaseSkin {
    CLASSIC("classic", 0,
            Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK,
            Blocks.DIRT_PATH, Blocks.STONE_BRICKS, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE_WALL, Blocks.LANTERN,
            0xFF568B43, 0xFF769D4B),
    DESERT("desert", 150,
            Blocks.SAND, Blocks.SMOOTH_SANDSTONE,
            Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SANDSTONE, Blocks.SANDSTONE_WALL, Blocks.LANTERN,
            0xFFD8BC72, 0xFFE8D394),
    FROST("frost", 250,
            Blocks.SNOW_BLOCK, Blocks.PACKED_ICE,
            Blocks.PACKED_ICE, Blocks.POLISHED_DIORITE, Blocks.ICE, Blocks.COBBLESTONE_WALL, Blocks.SEA_LANTERN,
            0xFF8CB8D3, 0xFFC3E7F4),
    VOLCANIC("volcanic", 400,
            Blocks.POLISHED_BLACKSTONE, Blocks.BASALT,
            Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.BLACKSTONE_WALL, Blocks.SOUL_LANTERN,
            0xFF51444A, 0xFF79605A);

    private final String id;
    private final int emeraldCost;
    private final Block cellA;
    private final Block cellB;
    private final Block borderFloor;
    private final Block corner;
    private final Block postBase;
    private final Block postWall;
    private final Block light;
    private final int previewA;
    private final int previewB;

    BaseSkin(String id, int emeraldCost, Block cellA, Block cellB, Block borderFloor,
             Block corner, Block postBase, Block postWall, Block light, int previewA, int previewB) {
        this.id = id;
        this.emeraldCost = emeraldCost;
        this.cellA = cellA;
        this.cellB = cellB;
        this.borderFloor = borderFloor;
        this.corner = corner;
        this.postBase = postBase;
        this.postWall = postWall;
        this.light = light;
        this.previewA = previewA;
        this.previewB = previewB;
    }

    public String getId() { return id; }
    public int getEmeraldCost() { return emeraldCost; }
    public Block getBorderFloor() { return borderFloor; }
    public Block getCorner() { return corner; }
    public Block getPostBase() { return postBase; }
    public Block getPostWall() { return postWall; }
    public Block getLight() { return light; }
    public int getPreviewA() { return previewA; }
    public int getPreviewB() { return previewB; }

    public BlockState cell(int x, int z) {
        boolean alt = ((Math.floorDiv(x, 2) + Math.floorDiv(z, 2)) & 1) == 0;
        return (alt ? cellA : cellB).defaultBlockState();
    }

    public static BaseSkin byId(String id) {
        if (id != null) {
            for (BaseSkin skin : values()) {
                if (skin.id.equals(id)) return skin;
            }
        }
        return CLASSIC;
    }
}
