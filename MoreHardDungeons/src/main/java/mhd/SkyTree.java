package mhd;

import static net.minecraft.world.level.block.Blocks.*;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** Coordinates are relative to the centre of the entrance floor. Each chunk is independent. */
final class SkyTree extends StructurePiece {
  static final int HEIGHT = 148, R = 37, TOP = 12;
  final long seed;

  SkyTree(int x, int ground, int z, long layout) {
    super(
        Main.TOWER.get(),
        0,
        new BoundingBox(x - R, ground - 8, z - R, x + R, ground + HEIGHT, z + R));
    seed = layout;
  }

  SkyTree(CompoundTag t) {
    super(Main.TOWER.get(), t);
    seed = t.getLong("Layout");
  }

  @Override
  protected void addAdditionalSaveData(StructurePieceSerializationContext c, CompoundTag t) {
    t.putLong("Layout", seed);
  }

  // Inside radius of each usable deck, flared around both observatories.
  static int radius(int y) {
    if (y < 10) return 30;
    if (y < 20) return 19;
    if (y >= 65 && y <= 83) return y < 70 ? 14 + (y - 65) * 2 : y < 80 ? 24 : 24 - (y - 80) * 3;
    if (y >= 106 && y <= 128)
      return y < 110 ? 12 + (y - 106) * 2 : y < 120 ? 20 : y < 127 ? 18 : 16;
    return y < 40 ? 15 : y < 65 ? 13 : 11;
  }

  static final String[] SIGIL = {
    "X...X..", "X..X.XX", ".XXX.XX", "..XXXXX", "XX..XXX", "..XXXXX", ".XXX.XX", "X..X.XX",
    "X...X.."
  };

  // Stroke position is mirrored on each side of the shaft.
  static Block shell(int a, int b, int d, int y) {
    int f = y / 10, t = y % 10;
    if (y > 128) {
      int r = y <= 131 ? 12 - (y - 129) * 3 : y <= 135 ? 4 : y <= 141 ? 2 : y <= 146 ? 1 : 0;
      if (d > r) return null;
      if (y == 148 || y == 135 && d == 4 || y == 141 && d == 2) return SEA_LANTERN;
      return y % 5 <= 1 ? PURPLE_CONCRETE : SMOOTH_QUARTZ;
    }
    int r = radius(y);
    if (d > r) {
      // Open steel lattice. Vertical ribs and diagonal braces converge beneath the decks.
      int truss = Math.max(r + 1, 31 - (y + 1) / 4);
      if (!(y >= 65 && y <= 83 || y >= 106) && d <= truss && d >= truss - 1) {
        int phase = Math.abs((y + 2) % 20 - 10);
        if (b <= 1 || Math.abs(a - b) <= 1) return SMOOTH_QUARTZ;
        if (Math.abs(b * 14 - phase * truss) <= 13 || t == 0) return QUARTZ_BRICKS;
      }
      return null;
    }
    boolean deck = y >= 65 && y <= 83 || y >= 106;
    if (d >= r - 1) {
      if (y >= 70 && y < 79 && b <= 6 && a >= r - 4)
        return SIGIL[78 - y].charAt(6 - b) == 'X' ? LIME_CONCRETE : CRYING_OBSIDIAN;
      if (t == 0 || y == 128) return SMOOTH_QUARTZ;
      if (t == 1 || t == 9) return deck ? PURPLE_CONCRETE : POLISHED_BLACKSTONE;
      if (t == 2 && deck) return b % 6 == 0 ? SEA_LANTERN : LIME_STAINED_GLASS;
      if (b % 5 == 0 || a == b) return QUARTZ_PILLAR;
      return deck ? CYAN_STAINED_GLASS : y < 10 ? DEEPSLATE_TILES : TINTED_GLASS;
    }
    if (y == 128) return QUARTZ_BRICKS;
    if (t == 0) {
      if (d == r - 2 || d == 7) return POLISHED_BLACKSTONE_BRICKS;
      if (d == 3 || a == b && d > 7) return f % 2 == 0 ? PURPUR_BLOCK : WARPED_PLANKS;
      if (f == TOP && d < 3) return d == 2 ? GOLD_BLOCK : POLISHED_BLACKSTONE;
      return ((a + b + f) & 3) == 0 ? POLISHED_DEEPSLATE : DEEPSLATE_TILES;
    }
    if (d >= 9 && d < r - 2 && a == b && a % 4 == 0)
      return t == 1 || t == 9 ? CHISELED_QUARTZ_BLOCK : QUARTZ_PILLAR;
    if (d == r - 3 && b % 6 == 2 && t >= 7) return t == 7 ? OCHRE_FROGLIGHT : CHAIN;
    if (d == r - 2 && t > 4 && (a + 2 * b + f + t) % 7 == 0) return COBWEB;
    return AIR;
  }

  static BlockState state(int x, int y, int z) {
    int u = Math.abs(x),
        v = Math.abs(z),
        a = Math.max(u, v),
        b = Math.min(u, v),
        d = a + (b * 2 + 2) / 5;
    boolean entry = z < 0 && u <= 4;
    if (y < 0) {
      if (d <= 35 && (y >= -2 || d >= 32 || a % 8 == 0 && b % 8 == 0) || entry && y >= -2)
        return DEEPSLATE_BRICKS.defaultBlockState();
      return null;
    }
    if (y == 0 && (d <= 35 || entry)) {
      if (entry && u == 4) return LIME_CONCRETE.defaultBlockState();
      if (d >= 29)
        return (d == 34 ? POLISHED_BLACKSTONE_BRICKS : SMOOTH_QUARTZ).defaultBlockState();
    }
    if (entry && z <= -10 && y > 0 && y <= 7) {
      if (z >= -32 && z <= -28 && (u == 4 || y == 7))
        return (y == 6 ? SEA_LANTERN : CHISELED_QUARTZ_BLOCK).defaultBlockState();
      return AIR.defaultBlockState();
    }
    // Two alternating three-wide flights. Cut each landing only above the incoming stairs.
    if (v >= 4 && v <= 6 && u <= 5 && y <= 120) {
      int sign = z < 0 ? 1 : -1;
      int step = x * sign + 6;
      if (step <= 10) {
        int flight = (y - step + 2) / 10;
        if (flight >= 0 && flight < TOP && (flight % 2 == 0) == (sign == 1)) {
          int rel = y - flight * 10;
          if (rel == step)
            return QUARTZ_STAIRS
                .defaultBlockState()
                .setValue(StairBlock.FACING, sign == 1 ? Direction.EAST : Direction.WEST);
          if (rel > step && rel <= step + 3) return AIR.defaultBlockState();
          if (rel > 0 && rel < step)
            return (v == 5 ? PURPLE_CONCRETE : QUARTZ_BRICKS).defaultBlockState();
        }
      }
    }
    if (y <= 127 && d < radius(y) - 1) {
      int f = y / 10, t = y % 10;
      if (t == 1 && ((u == 7 && v == 7) || (v == 8 && x == (f % 2 == 0 ? 3 : -3))))
        return COBWEB.defaultBlockState();
      if (t >= 1 && t <= 3 && u == 8 && v == 2 && ((x > 0) == (f % 2 == 0)))
        return (t == 3 ? AMETHYST_BLOCK : POLISHED_BLACKSTONE_BRICKS).defaultBlockState();
      if (t > 0 && t < 9 && v == 2 && x == 0 && f % 3 == 1)
        return (t == 5 ? SHROOMLIGHT : POLISHED_BASALT).defaultBlockState();
      if (t == 1 && f == TOP && u == 2 && v == 2) return SEA_LANTERN.defaultBlockState();
    }
    Block block = shell(a, b, d, y);
    return block == null ? null : block.defaultBlockState();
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
    BlockPos origin =
        new BlockPos(boundingBox.minX() + R, boundingBox.minY() + 8, boundingBox.minZ() + R);
    var p = new BlockPos.MutableBlockPos();
    for (int x = Math.max(-R, clip.minX() - origin.getX());
        x <= Math.min(R, clip.maxX() - origin.getX());
        x++)
      for (int z = Math.max(-R, clip.minZ() - origin.getZ());
          z <= Math.min(R, clip.maxZ() - origin.getZ());
          z++)
        for (int y = -8; y <= HEIGHT; y++) {
          BlockState s = state(x, y, z);
          if (s == null) continue;
          p.setWithOffset(origin, x, y, z);
          if (clip.isInside(p) && (!s.isAir() || !l.isEmptyBlock(p))) l.setBlock(p, s, 2);
        }
    var guards = Guard.BY_KIND.get(Kind.SKYTREE);
    for (int f = 0; f <= TOP; f++) {
      BlockPos c = origin.above(f * 10 + 1);
      int side = f % 2 == 0 ? 1 : -1;
      boolean vault = f == TOP;
      int idx = Math.floorMod(seed + f, guards.size());
      BlockPos chest = vault ? c : c.offset(-side * 8, 0, 0);
      if (clip.isInside(chest)) {
        l.setBlock(
            chest,
            CHEST
                .defaultBlockState()
                .setValue(
                    ChestBlock.FACING,
                    vault ? Direction.SOUTH : side > 0 ? Direction.EAST : Direction.WEST),
            2);
        if (l.getBlockEntity(chest) instanceof ChestBlockEntity be) {
          be.setLootTable(
              Main.key("chests/skytree" + (vault ? "_vault" : "")), seed ^ chest.asLong());
          be.setChanged();
        }
      }
      if (f % 2 == 0) {
        BlockPos curse = c.offset(0, 0, f % 4 == 0 ? 8 : -8);
        if (clip.isInside(curse))
          l.setBlock(curse, Main.CURSES.get(Kind.SKYTREE).get().defaultBlockState(), 2);
      }
      for (int i = 0; i < ((f == 0 || f == 7 || f >= 11) ? 2 : 1); i++) {
        BlockPos cage = i == 0 ? c.offset(side * 8, 0, 0) : c.offset(f == 0 ? 5 : 0, 0, -8);
        if (clip.isInside(cage)) {
          l.setBlock(cage, SPAWNER.defaultBlockState(), 2);
          if (l.getBlockEntity(cage) instanceof SpawnerBlockEntity be) {
            be.load(Halls.spawnData(guards.get((idx + i) % guards.size())));
            be.setChanged();
          }
        }
      }
      for (int j = 0; j < (vault ? 5 : 3); j++) {
        BlockPos at = c.offset(new int[] {-4, 4, 0, -6, 6}[j], 0, new int[] {0, 0, -3, 2, 2}[j]);
        if (clip.isInside(at)) {
          var m = guards.get((idx + j) % guards.size()).make(l.getLevel(), at, true);
          if (m != null) l.addFreshEntity(m);
        }
      }
    }
  }
}
