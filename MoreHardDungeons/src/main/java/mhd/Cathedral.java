package mhd;

import static java.lang.Math.*;
import static net.minecraft.world.level.block.Blocks.*;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

final class Cathedral extends StructurePiece {

  static final int R = 48, DEPTH = 10, HEIGHT = 66;
  static final BlockPos ALTAR = new BlockPos(0, 3, 32);

  static Optional<Structure.GenerationStub> generate(Structure.GenerationContext c, int x, int z) {
    var g = c.chunkGenerator();
    var w = c.heightAccessor();
    int floor =
        g.getBaseHeight(x, z - 42, Heightmap.Types.WORLD_SURFACE_WG, w, c.randomState()) - 1;
    if (floor - DEPTH < w.getMinBuildHeight()
        || floor + HEIGHT >= w.getMaxBuildHeight()
        || floor < g.getSeaLevel() - 1) return Optional.empty();
    if (!g.getBaseColumn(x, z - 42, w, c.randomState()).getBlock(floor).getFluidState().isEmpty())
      return Optional.empty();
    return Optional.of(
        new Structure.GenerationStub(
            new BlockPos(x, floor, z), b -> b.addPiece(new Cathedral(x, floor, z))));
  }

  Cathedral(int x, int y, int z) {
    super(
        Main.CATHEDRAL.get(),
        0,
        new BoundingBox(x - R, y - DEPTH, z - R, x + R, y + HEIGHT, z + R));
  }

  Cathedral(CompoundTag tag) {
    super(Main.CATHEDRAL.get(), tag);
    chestMask = tag.getInt(CHEST_KEY) & COMPLETE;
  }

  protected void addAdditionalSaveData(StructurePieceSerializationContext c, CompoundTag t) {
    t.putInt(CHEST_KEY, chestMask);
  }

  // Keep this order stable: one bit per location is saved for old worlds.
  static final List<BlockPos> CHESTS =
      List.of(
          new BlockPos(-11, 1, -22), new BlockPos(11, 1, -22),
          new BlockPos(-11, 1, 14), new BlockPos(11, 1, 14),
          new BlockPos(-38, 1, 13), new BlockPos(38, 1, 13),
          new BlockPos(-24, -9, -33), new BlockPos(24, -9, -33),
          new BlockPos(-24, -9, 31), new BlockPos(24, -9, 31),
          new BlockPos(-5, 3, 34), new BlockPos(5, 3, 34));
  static final int FIRST_VAULT = 10;
  static final String CHEST_KEY = "MercyChestMask";
  private static final int COMPLETE = (1 << CHESTS.size()) - 1;
  private int chestMask = COMPLETE;

  private BlockPos origin() {
    return new BlockPos(boundingBox.minX() + R, boundingBox.minY() + DEPTH, boundingBox.minZ() + R);
  }

  static ResourceLocation loot(int i) {
    return Main.key("chests/cathedral_of_mercy" + (i >= FIRST_VAULT ? "_vault" : ""));
  }

  private static void placeChest(WorldGenLevel l, BlockPos at, int i) {
    BlockPos offset = CHESTS.get(i);
    if (!l.isEmptyBlock(at)
        || !l.isEmptyBlock(at.above())
        || !l.getBlockState(at.below()).is(design(offset.getX(), offset.getY() - 1, offset.getZ())))
      return;
    for (Direction side : Direction.Plane.HORIZONTAL) {
      var neighbor = l.getBlockState(at.relative(side));
      if (neighbor.is(CHEST) || neighbor.is(TRAPPED_CHEST)) return;
    }
    var facing =
        i >= FIRST_VAULT ? Direction.NORTH : offset.getX() < 0 ? Direction.EAST : Direction.WEST;
    if (l.setBlock(at, CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2)
        && l.getBlockEntity(at) instanceof ChestBlockEntity chest) {
      chest.setLootTable(loot(i), l.getSeed() ^ at.asLong());
      chest.setChanged();
    }
  }

  // Only pre-1.5.2 pieces lack the mask. Skip occupied cells permanently.
  // Retry unloaded chunks as the player explores, without forcing generation.
  boolean upgradeChests(ServerLevel l, ChunkPos start) {
    if (chestMask == COMPLETE) return true;
    var home = l.getChunkSource().getChunkNow(start.x, start.z);
    if (home == null) return false;
    BlockPos o = origin();
    for (int i = 0; i < CHESTS.size(); i++) {
      int bit = 1 << i;
      if ((chestMask & bit) != 0) continue;
      var at = o.offset(CHESTS.get(i));
      if (!l.hasChunkAt(at)) continue;
      boolean loaded = true;
      for (Direction d : Direction.Plane.HORIZONTAL)
        if (!l.hasChunkAt(at.relative(d))) loaded = false;
      if (!loaded) continue;
      placeChest(l, at, i);
      chestMask |= bit;
      home.setUnsaved(true);
    }
    return chestMask == COMPLETE;
  }

  static BlockPos cage(int i) {
    if (i < 50) return new BlockPos(i % 10 * 5 - 22, -9, i / 10 * 16 - 32);
    int j = i - 50;
    if (j < 40)
      return new BlockPos((j % 2 == 0 ? -1 : 1) * (j % 4 < 2 ? 12 : 23), 1, j / 4 * 7 - 27);
    return new BlockPos(j % 2 == 0 ? -35 : 35, 1, 5 + (j - 40) / 2 * 4);
  }

  static Guard species(int i) {
    return Guard.BY_KIND.get(Kind.CATHEDRAL_OF_MERCY).get(i % 5);
  }

  static Block stone(int x, int y, int z) {
    return ((x * 7 + z * 17 + y * 3) & 15) == 0 ? POLISHED_ANDESITE : STONE_BRICKS;
  }

  static Block rose(int x, int y) {
    int a = abs(x), b = abs(y), r = a * a + b * b;
    if (r > 121) return null;
    if (r > 105 || r < 4 || r >= 48 && r <= 54) return GOLD_BLOCK;
    if (a == 0 || b == 0 || a == b || abs(2 * a - b) == 0 || abs(2 * b - a) == 0)
      return r < 48 ? SEA_LANTERN : SMOOTH_QUARTZ;
    return r < 20
        ? MAGENTA_STAINED_GLASS
        : r < 48 ? PINK_STAINED_GLASS : r < 78 ? CYAN_STAINED_GLASS : BLUE_STAINED_GLASS;
  }

  static Block tower(int u, int v, int y) {
    int a = abs(u), b = abs(v), r = max(a, b);
    if (y >= 60) return (r == 0 || y == 63 && b == 0 && a <= 2) ? GOLD_BLOCK : AIR;
    if (y >= 44) {
      int w = (59 - y) * 7 / 16;
      if (r == 0 && w == 0) return GOLD_BLOCK;
      if (r <= w + 1)
        return r == w + 1 && (a == b || a == 0 || b == 0)
            ? POLISHED_BLACKSTONE_BRICKS
            : DEEPSLATE_TILES;
      return AIR;
    }
    if (y == 43 || y == 30 || y == 32 || y == 16 || y == 2) {
      if (y == 2 && a <= 2 && v > 0) return AIR;
      return r >= 6 ? POLISHED_DIORITE : y == 30 || y == 43 ? STONE_BRICKS : AIR;
    }
    if (r == 7 && min(a, b) >= 5) return y % 6 == 0 ? CHISELED_STONE_BRICKS : SMOOTH_QUARTZ;
    if (r >= 6) {
      int w = min(a, b);
      if (a <= 2 && v > 0 && y < 7) return AIR;
      if (y >= 33 && w <= 3 && y <= 42 - w) return AIR;
      if (y >= 6 && y < 29 - w && w <= 2)
        return w == 0 || y == 18 ? YELLOW_STAINED_GLASS : BLUE_STAINED_GLASS;
      return stone(u, y, v);
    }
    if (y > 30 && y <= 42) {
      if (y == 42 && b == 0) return DARK_OAK_LOG;
      if (y == 41 && r == 0) return CHAIN;
      if (y == 35 && r == 0) return POLISHED_BLACKSTONE;
      if (y >= 36 && y <= 40 && r <= max(1, 39 - y)) return y == 37 ? RAW_GOLD_BLOCK : GOLD_BLOCK;
    }
    return AIR;
  }

  // North portal, twin belfries, cruciform nave, vaulted crypt and choir.
  static Block design(int x, int y, int z) {
    int a = abs(x), q = abs(z - 13), b = abs(z), rib = abs(Math.floorMod(z + 35, 10) - 5);
    boolean edge = max(a, b) == 48;
    if (y == -DEPTH) return DEEPSLATE_BRICKS;
    if (y <= 0) {
      if (a >= 17 && a <= 20 && z >= -26 && z <= -12) {
        int ramp = max(-10, -1 - (z + 26));
        if (y > ramp) return AIR;
        if (y == ramp) return POLISHED_DIORITE;
      }
      if (y == 0) {
        if (a <= 3 && z <= 30) return a == 3 ? GOLD_BLOCK : RED_WOOL;
        if (a == 27 || q == 14 && a > 26 || a == 41 || b == 41) return POLISHED_BLACKSTONE;
        return (a / 3 + Math.floorDiv(z, 3)) % 2 == 0 ? POLISHED_DIORITE : SMOOTH_STONE;
      }
      if (a >= 28 || b >= 42) return stone(x, y, z);
      if (a % 10 == 0 && rib == 0) return y == -3 ? SHROOMLIGHT : DEEPSLATE_BRICKS;
      if (y == -1 && (a % 10 == 0 || rib == 0)) return CHISELED_DEEPSLATE;
      if (z % 8 == 4 && a >= 15 && a <= 24 && y <= -8)
        return y == -8 ? BONE_BLOCK : DEEPSLATE_TILES;
      return AIR;
    }
    if (edge && !(z == -48 && a <= 6) && y <= 2) return y == 2 ? POLISHED_ANDESITE : STONE_BRICKS;
    if (abs(a - 21) <= 7 && abs(z + 37) <= 7) return tower(a - 21, z + 37, y);
    if (z == -42 && y <= 45 && a <= 14) {
      if (y >= 40) return a == 0 || a <= 2 && y == 43 ? GOLD_BLOCK : AIR;
      if (a <= 5 && y < 14 - a) return AIR;
      if (a <= 6 && y <= 15 - a) return y == 15 - a || a == 6 ? CHISELED_QUARTZ_BLOCK : AIR;
      Block window = rose(x, y - 26);
      if (window != null) return window;
      return y <= 40 - a / 2 ? stone(x, y, z) : AIR;
    }
    boolean wing = a > 14 && q <= 14;
    if (!wing && a > 26 || wing && a > 41 || z < -41 || z > 41) {
      if (a >= 27 && a <= 32 && rib == 0 && b < 38 && q > 14) {
        if (y <= 18 - (a - 27) * 2 && y >= 16 - (a - 27) * 2 || a == 32 && y <= 11)
          return y == 11 ? CHISELED_STONE_BRICKS : STONE_BRICKS;
      }
      return AIR;
    }
    int roof = wing ? 39 - q : a <= 14 ? 41 - a : 18 - (a - 14) / 2;
    if (wing && a == 15 && y >= 26 && y < roof - 1) return stone(x, y, z);
    if (y > roof) return AIR;
    if (y == roof || y == roof - 1)
      return (wing ? q == 0 || a % 9 == 0 : a == 0 || rib == 0)
          ? POLISHED_BLACKSTONE_BRICKS
          : DEEPSLATE_TILES;
    if (z == -41 || z == 41 || a == 41) {
      if (z == -41 && a <= 14) return AIR;
      int u = a == 41 ? q : a;
      if (u <= 13) {
        Block window = rose(u, y - (a == 41 ? 19 : 22));
        if (window != null) return window;
      }
      return stone(x, y, z);
    }
    if (wing && q == 14 && (a > 26 || y >= 17 - (a - 14) / 2)
        || !wing && a == 26
        || !wing && a == 14 && y > 16) {
      int w = wing ? abs(a % 8 - 4) : 5 - rib;
      int h = a == 14 ? y - 14 : y;
      if (w <= 2 && h >= 3 && h <= (wing ? 19 : 10) - w)
        return w == 0 || h == 6
            ? YELLOW_STAINED_GLASS
            : h < 6 ? RED_STAINED_GLASS : BLUE_STAINED_GLASS;
      return w >= 4 ? QUARTZ_PILLAR : stone(x, y, z);
    }
    if (a == 14 && !wing && rib <= 1 && y < 25)
      return y == 3 || y == 14 ? CHISELED_QUARTZ_BLOCK : QUARTZ_PILLAR;
    if (!wing && a == 14 && y >= 15 - rib) return SMOOTH_QUARTZ;
    if (y >= roof - 3 && (wing ? a % 9 == 0 : rib == 0)) return QUARTZ_BRICKS;
    if (a == 0 && rib == 0 && y >= 15 && y < roof - 2) return y == 15 ? SEA_LANTERN : CHAIN;
    if (rib == 0 && y == 16 && a <= 3) return a == 3 ? SEA_LANTERN : GOLD_BLOCK;
    if (z >= 27 && z <= 38 && a <= 8 && y <= min(2, z - 26))
      return a == 8 ? GOLD_BLOCK : SMOOTH_QUARTZ;
    if (z == 38 && y >= 3 && y <= 12 && (a == 0 || a <= 3 && y == 9)) return SEA_LANTERN;
    if (a >= 5 && a <= 10 && z >= -31 && z <= 22 && Math.floorMod(z, 4) == 0 && y == 1)
      return DARK_OAK_PLANKS;
    return AIR;
  }

  @Override
  public void postProcess(
      WorldGenLevel l,
      StructureManager sm,
      ChunkGenerator gen,
      RandomSource rng,
      BoundingBox clip,
      ChunkPos chunk,
      BlockPos pivot) {
    var o = origin();
    var p = new BlockPos.MutableBlockPos();
    for (int x = max(-R, clip.minX() - o.getX()); x <= min(R, clip.maxX() - o.getX()); x++)
      for (int z = max(-R, clip.minZ() - o.getZ()); z <= min(R, clip.maxZ() - o.getZ()); z++) {
        for (int y = -DEPTH; y <= HEIGHT; y++) {
          var b = design(x, y, z);
          p.setWithOffset(o, x, y, z);
          if (clip.isInside(p) && (b != AIR || !l.isEmptyBlock(p)))
            l.setBlock(p, b.defaultBlockState(), 2);
        }
        if (max(abs(x), abs(z)) == 47 || x % 8 == 0 && z % 8 == 0)
          for (int j = DEPTH + 1; j <= 64 && o.getY() - j >= l.getMinBuildHeight(); j++) {
            p.setWithOffset(o, x, -j, z);
            if (l.getBlockState(p).isSolid()) break;
            if (clip.isInside(p)) l.setBlock(p, STONE_BRICKS.defaultBlockState(), 2);
          }
      }
    if (clip.isInside(o.offset(ALTAR)))
      l.setBlock(o.offset(ALTAR), Main.BELL.get().defaultBlockState(), 2);
    for (int i = 0; i < 100; i++) {
      var at = o.offset(cage(i));
      if (!clip.isInside(at)) continue;
      l.setBlock(at, SPAWNER.defaultBlockState(), 2);
      if (l.getBlockEntity(at) instanceof SpawnerBlockEntity sp) {
        sp.load(Halls.spawnData(species(i)));
        sp.setChanged();
      }
    }

    for (int i = 0; i < CHESTS.size(); i++) {
      var at = o.offset(CHESTS.get(i));
      if (clip.isInside(at)) placeChest(l, at, i);
    }

    for (int i = 0; i < 30; i++) {
      var at =
          o.offset(
              (i % 2 == 0 ? -1 : 1) * 9,
              i < 20 ? 1 : -9,
              i < 20 ? -29 + i / 2 * 6 : -30 + (i - 20) / 2 * 14);
      if (clip.isInside(at)) {
        var mob = species(i).make(l.getLevel(), at, true);
        if (mob != null) l.addFreshEntity(mob);
      }
    }
  }
}
