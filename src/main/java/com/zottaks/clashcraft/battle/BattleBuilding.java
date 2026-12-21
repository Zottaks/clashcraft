package com.zottaks.clashcraft.battle;

import com.zottaks.clashcraft.building.BuildingType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Single building inside a temporary generated enemy base during a battle attack.
 */
public final class BattleBuilding {
    private final UUID id;
    private final BuildingType type;
    private final int level;
    private final BlockPos origin;
    private final int maxHp;
    private int hp;
    private int totalGoldLoot;
    private int goldTaken;
    private int totalElixirLoot;
    private int elixirTaken;
    private boolean destroyed;
    private long lastFireTick;
    private int rotation;

    public BattleBuilding(UUID id, BuildingType type, int level, BlockPos origin, int maxHp) {
        this.id = id;
        this.type = type;
        this.level = Math.max(1, Math.min(level, type.getMaxLevel()));
        this.origin = origin;
        this.maxHp = Math.max(1, maxHp);
        this.hp = this.maxHp;
    }

    public static int getDefaultMaxHp(BuildingType type, int level) {
        int lv = Math.max(1, Math.min(level, type.getMaxLevel()));
        int baseHp = switch (type) {
            case TOWN_HALL -> switch (lv) { case 1 -> 390; case 2 -> 590; default -> 840; };
            case GOLD_STORAGE, ELIXIR_STORAGE, DARK_ELIXIR_STORAGE -> switch (lv) { case 1 -> 190; case 2 -> 275; default -> 375; };
            case GOLD_MINE, ELIXIR_COLLECTOR, DARK_ELIXIR_DRILL -> switch (lv) { case 1 -> 130; case 2 -> 190; default -> 260; };
            case BARRACKS -> switch (lv) { case 1 -> 145; case 2 -> 195; case 3 -> 255; default -> 320; };
            case ARMY_CAMP -> switch (lv) { case 1 -> 125; case 2 -> 175; default -> 230; };
            case LABORATORY -> switch (lv) { case 1 -> 200; case 2 -> 270; default -> 350; };
            case BUILDER_HUT -> 100;
            case BARBARIAN_KING_ALTAR, ARCHER_QUEEN_ALTAR -> 170;
            case WALL -> switch (lv) { case 1 -> 65; case 2 -> 115; default -> 180; };
            case CANNON -> switch (lv) { case 1 -> 145; case 2 -> 210; default -> 285; };
            case ARCHER_TOWER -> switch (lv) { case 1 -> 130; case 2 -> 190; default -> 260; };
            case WIZARD_TOWER -> switch (lv) { case 1 -> 180; case 2 -> 250; default -> 330; };
            case MORTAR -> switch (lv) { case 1 -> 170; case 2 -> 240; default -> 320; };
            case AIR_DEFENSE -> switch (lv) { case 1 -> 170; case 2 -> 240; default -> 320; };
            case AIR_SWEEPER -> switch (lv) { case 1 -> 180; case 2 -> 255; default -> 340; };
            case MINE -> 90;
        };
        return lv <= 3 ? baseHp : (int) Math.round(baseHp * Math.pow(1.24, lv - 3));
    }

    public UUID getId() {
        return id;
    }

    public BuildingType getType() {
        return type;
    }

    public int getLevel() {
        return level;
    }

    public BlockPos getOrigin() {
        return origin;
    }

    public int getMaxHp() {
        return maxHp;
    }

    public int getHp() {
        return hp;
    }

    public void setHp(int hp) {
        this.hp = Math.max(0, Math.min(maxHp, hp));
        if (this.hp == 0) {
            this.destroyed = true;
        }
    }

    public float getHpRatio() {
        return maxHp <= 0 ? 0.0F : (float) hp / (float) maxHp;
    }

    public boolean isDestroyed() {
        return destroyed || hp <= 0;
    }

    public void setDestroyed(boolean destroyed) {
        this.destroyed = destroyed;
        if (destroyed) this.hp = 0;
    }

    public void setLoot(int gold, int elixir) {
        this.totalGoldLoot = Math.max(0, gold);
        this.totalElixirLoot = Math.max(0, elixir);
    }

    public int getTotalGoldLoot() {
        return totalGoldLoot;
    }

    public int getGoldTaken() {
        return goldTaken;
    }

    public int getTotalElixirLoot() {
        return totalElixirLoot;
    }

    public int getElixirTaken() {
        return elixirTaken;
    }

    public int takeGoldDelta(int amount) {
        int rem = Math.max(0, totalGoldLoot - goldTaken);
        int taken = Math.min(rem, Math.max(0, amount));
        goldTaken += taken;
        return taken;
    }

    public int takeElixirDelta(int amount) {
        int rem = Math.max(0, totalElixirLoot - elixirTaken);
        int taken = Math.min(rem, Math.max(0, amount));
        elixirTaken += taken;
        return taken;
    }

    public int getRotation() {
        return rotation & 3;
    }

    public void setRotation(int rotation) {
        this.rotation = Math.floorMod(rotation, 4);
    }

    public long getLastFireTick() {
        return lastFireTick;
    }

    public void setLastFireTick(long lastFireTick) {
        this.lastFireTick = lastFireTick;
    }

    public int getHeight() {
        return type.getStats(level).height();
    }

    public Vec3 getCenter() {
        return new Vec3(
                origin.getX() + type.getSizeX() * 0.5,
                origin.getY() + Math.max(1.0, getHeight() * 0.5),
                origin.getZ() + type.getSizeZ() * 0.5
        );
    }

    public Vec3 getTopCenter() {
        return new Vec3(
                origin.getX() + type.getSizeX() * 0.5,
                origin.getY() + getHeight() + 0.65,
                origin.getZ() + type.getSizeZ() * 0.5
        );
    }

    public AABB getBoundingBox() {
        return new AABB(
                origin.getX(),
                origin.getY(),
                origin.getZ(),
                origin.getX() + type.getSizeX(),
                origin.getY() + getHeight(),
                origin.getZ() + type.getSizeZ()
        );
    }

    public double horizontalDistanceTo(double x, double z) {
        double minX = origin.getX();
        double maxX = origin.getX() + type.getSizeX();
        double minZ = origin.getZ();
        double maxZ = origin.getZ() + type.getSizeZ();
        double dx = x < minX ? minX - x : (x > maxX ? x - maxX : 0.0);
        double dz = z < minZ ? minZ - z : (z > maxZ ? z - maxZ : 0.0);
        return Math.hypot(dx, dz);
    }

    public Vec3 closestEdgePoint(double x, double z) {
        double minX = origin.getX() - 0.35;
        double maxX = origin.getX() + type.getSizeX() + 0.35;
        double minZ = origin.getZ() - 0.35;
        double maxZ = origin.getZ() + type.getSizeZ() + 0.35;
        double cx = Math.max(minX, Math.min(maxX, x));
        double cz = Math.max(minZ, Math.min(maxZ, z));
        return new Vec3(cx, origin.getY() + 1.0, cz);
    }

    public boolean overlapsFootprint(BlockPos otherOrigin, int otherSx, int otherSz, int margin) {
        int aMinX = origin.getX() - margin;
        int aMaxX = origin.getX() + type.getSizeX() - 1 + margin;
        int aMinZ = origin.getZ() - margin;
        int aMaxZ = origin.getZ() + type.getSizeZ() - 1 + margin;
        int bMinX = otherOrigin.getX();
        int bMaxX = otherOrigin.getX() + otherSx - 1;
        int bMinZ = otherOrigin.getZ();
        int bMaxZ = otherOrigin.getZ() + otherSz - 1;
        return aMinX <= bMaxX && aMaxX >= bMinX && aMinZ <= bMaxZ && aMaxZ >= bMinZ;
    }

    public boolean blocksDeploy(double x, double z, double margin) {
        if (isDestroyed()) return false;
        return x >= origin.getX() - margin
                && x <= origin.getX() + type.getSizeX() + margin
                && z >= origin.getZ() - margin
                && z <= origin.getZ() + type.getSizeZ() + margin;
    }

    public boolean isResourceTarget() {
        return type == BuildingType.TOWN_HALL
                || type == BuildingType.GOLD_MINE
                || type == BuildingType.ELIXIR_COLLECTOR
                || type == BuildingType.GOLD_STORAGE
                || type == BuildingType.ELIXIR_STORAGE
                || type == BuildingType.DARK_ELIXIR_DRILL
                || type == BuildingType.DARK_ELIXIR_STORAGE;
    }

    public void writeToBuf(FriendlyByteBuf buf) {
        buf.writeUUID(id);
        buf.writeVarInt(type.ordinal());
        buf.writeVarInt(level);
        buf.writeBlockPos(origin);
        buf.writeVarInt(getRotation());
        buf.writeVarInt(maxHp);
        buf.writeVarInt(hp);
        buf.writeVarInt(totalGoldLoot);
        buf.writeVarInt(goldTaken);
        buf.writeVarInt(totalElixirLoot);
        buf.writeVarInt(elixirTaken);
        buf.writeBoolean(destroyed);
    }

    public static BattleBuilding readFromBuf(FriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        BuildingType[] all = BuildingType.values();
        int ord = buf.readVarInt();
        BuildingType type = (ord >= 0 && ord < all.length) ? all[ord] : BuildingType.WALL;
        int level = buf.readVarInt();
        BlockPos origin = buf.readBlockPos();
        int rotation = buf.readVarInt();
        int maxHp = buf.readVarInt();
        int hp = buf.readVarInt();
        int tGold = buf.readVarInt();
        int gTaken = buf.readVarInt();
        int tElix = buf.readVarInt();
        int eTaken = buf.readVarInt();
        boolean destroyed = buf.readBoolean();

        BattleBuilding b = new BattleBuilding(id, type, level, origin, maxHp);
        b.setRotation(rotation);
        b.hp = hp;
        b.totalGoldLoot = tGold;
        b.goldTaken = gTaken;
        b.totalElixirLoot = tElix;
        b.elixirTaken = eTaken;
        b.destroyed = destroyed;
        return b;
    }
}
