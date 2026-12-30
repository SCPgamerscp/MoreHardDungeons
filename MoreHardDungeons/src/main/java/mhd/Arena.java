package mhd;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

final class Arena extends StructurePiece {
  static final int R = 50, DEPTH = 8, ROOF = 32;

  static Optional<Structure.GenerationStub> generate(Structure.GenerationContext c, int x, int z) {
    var gen = c.chunkGenerator();
    boolean nether =
        gen instanceof NoiseBasedChunkGenerator n && n.stable(NoiseGeneratorSettings.NETHER);
    int ground =
        gen.getBaseHeight(
                x, z, Heightmap.Types.WORLD_SURFACE_WG, c.heightAccessor(), c.randomState())
            - 1;
    if (nether) {
      var col = gen.getBaseColumn(x, z - 49, c.heightAccessor(), c.randomState());
      ground = 53;
      for (int h = 79; h > 32; h--)
        if (col.getBlock(h).isSolid()
            && col.getBlock(h + 1).isAir()
            && col.getBlock(h + 5).isAir()) {
          ground = h;
          break;
        }
    }
    if (ground - DEPTH < c.heightAccessor().getMinBuildHeight()
        || ground + ROOF >= c.heightAccessor().getMaxBuildHeight()) return Optional.empty();
    int floor = ground;
    return Optional.of(
        new Structure.GenerationStub(
            new BlockPos(x, floor, z), b -> b.addPiece(new Arena(x, floor, z))));
  }

  Arena(int x, int y, int z) {
    super(Main.ARENA.get(), 0, new BoundingBox(x - R, y - DEPTH, z - R, x + R, y + ROOF, z + R));
  }

  Arena(CompoundTag t) {
    super(Main.ARENA.get(), t);
  }

  @Override
  protected void addAdditionalSaveData(StructurePieceSerializationContext c, CompoundTag tag) {}

  // Four evenly spaced rings. The lower galleries are open to the arena via radial gates.
  static BlockPos cage(int n) {
    int ring = n / 25;
    double angle = (n % 25 + 0.125) * 2 * Math.PI / 25;
    int radius =
        switch (ring) {
          case 0 -> 32;
          case 1 -> 43;
          case 2 -> 31;
          default -> 41;
        };
    int x = (int) Math.round(Math.cos(angle) * radius),
        z = (int) Math.round(Math.sin(angle) * radius);
    int r = (int) Math.round(Math.hypot(x, z));
    return new BlockPos(x, ring >= 2 ? -7 : seats(r, Math.min(Math.abs(x), Math.abs(z))) + 1, z);
  }

  static int seats(int r, int b) {
    return b <= 3 ? 0 : r < 34 ? 1 : 2 + (r - 34) * 2 / 3;
  }

  static Block design(int x, int y, int z, int r, int arc, int spoke) {
    int a = Math.max(Math.abs(x), Math.abs(z)), b = Math.min(Math.abs(x), Math.abs(z));
    // Eight stairwells descend from the four entry corridors into the lower ring.
    if (a >= 33 && a <= 34 && b >= 3 && b <= 13) {
      int step = -Math.min(8, b - 3);
      if (y == step) return CHISELED_QUARTZ_BLOCK;
      if (y > step && y <= step + 6) return AIR;
    }
    if ((r == 32 || r == 43) && b >= 4 && b <= 5 && y > seats(r, b) && y <= seats(r, b) + 4)
      return AIR;
    if (r > 49 && !(b <= 5 && a <= 50)) return null;
    if (y < 0) {
      if (y == -8) return r % 5 == 0 ? CHISELED_POLISHED_BLACKSTONE : POLISHED_BLACKSTONE_BRICKS;
      if (r >= 47) return DEEPSLATE_BRICKS;
      if (r < 25) return y == -1 ? POLISHED_BLACKSTONE_BRICKS : null;
      if (r == 25 || r == 46) return DEEPSLATE_TILES;
      if (r == 36 && b > 3 && arc > 1) return y == -3 ? GILDED_BLACKSTONE : DEEPSLATE_TILES;
      if (y == -1 && arc == 0) return SHROOMLIGHT;
      return AIR;
    }
    if (y == 0) {
      if (r <= 4) return r == 4 ? GOLD_BLOCK : POLISHED_BLACKSTONE;
      if (r == 8 || r == 24 || r == 28) return r == 24 ? GOLD_BLOCK : POLISHED_BLACKSTONE_BRICKS;
      if (r < 28) {
        if ((b == 0 || Math.abs(x) == Math.abs(z)) && r >= 9) return RED_TERRACOTTA;
        if (r >= 17 && r <= 21 && Math.abs(spoke - (r - 17)) <= 1) return RED_TERRACOTTA;
        return ((x * 31 + z * 11) & 7) == 0 ? CUT_SANDSTONE : SMOOTH_SANDSTONE;
      }
      if (r == 29 || r == 30) return SMOOTH_QUARTZ;
      if (b <= 3) return b == 3 ? GOLD_BLOCK : RED_NETHER_BRICKS;
      if ((r == 33 || r == 34) && arc <= 1) return IRON_BARS;
      return POLISHED_BLACKSTONE_BRICKS;
    }
    if (r <= 3 && y == 1) return r == 3 ? CHISELED_QUARTZ_BLOCK : POLISHED_BLACKSTONE_BRICKS;
    if (r < 28) return AIR;
    if (r <= 30) {
      if (b > 3 && y <= 2) return y == 2 ? SMOOTH_QUARTZ : RED_NETHER_BRICKS;
      if (r == 29 && arc == 0 && b > 4 && y <= 5)
        return y == 5 ? SHROOMLIGHT : POLISHED_BLACKSTONE_WALL;
      return AIR;
    }
    boolean gate = b <= 3;
    if (r <= 45) {
      if (gate)
        return y >= 9 && y <= 10
            ? (y == 9 && r % 4 == 0 ? SHROOMLIGHT : POLISHED_BLACKSTONE_BRICKS)
            : AIR;
      if ((b == 4 || b == 5) && y <= 10) return y == 10 ? GOLD_BLOCK : CHISELED_QUARTZ_BLOCK;
      int seat = seats(r, b);
      if (y <= seat)
        return y == seat
            ? (arc == 0 ? POLISHED_BLACKSTONE : r % 3 == 0 ? RED_NETHER_BRICKS : CRIMSON_PLANKS)
            : DEEPSLATE_BRICKS;
      if (arc == 0 && r == 44 && y <= 15) return y == 15 ? SHROOMLIGHT : POLISHED_BLACKSTONE_WALL;
      return AIR;
    }
    if (r > 49) return AIR;
    if (gate && y <= 8 - b / 2) return AIR;
    if (y == 1 || y == 10 || y == 19 || y == 20)
      return y == 19 ? GOLD_BLOCK : POLISHED_BLACKSTONE_BRICKS;
    if (arc <= 1) {
      if (y == 21 || y == 22) return y == 22 ? CHISELED_QUARTZ_BLOCK : SMOOTH_QUARTZ;
      if (y == 23) return arc == 0 ? SHROOMLIGHT : AIR;
      if (y <= 18)
        return y == 2 || y == 9 || y == 11 || y == 18 ? CHISELED_QUARTZ_BLOCK : QUARTZ_PILLAR;
    }
    if (b <= 6 && y >= 20 && y <= 26) {
      if (y == 26 || b == 6) return POLISHED_BLACKSTONE_BRICKS;
      if (y == 25 && b <= 4 || b == 0 && y > 21 || b == 4 && y == 24) return GOLD_BLOCK;
      return RED_NETHER_BRICKS;
    }
    if (y > 18) return AIR;
    int h = y < 10 ? y - 1 : y - 10;
    if (arc >= 2 && h >= 2 && h <= 8 - Math.max(0, 4 - arc)) return AIR;
    return h == 1 ? SMOOTH_QUARTZ : RED_NETHER_BRICKS;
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
    var o =
        new BlockPos(boundingBox.minX() + R, boundingBox.minY() + DEPTH, boundingBox.minZ() + R);
    var p = new BlockPos.MutableBlockPos();
    for (int x = Math.max(-R, clip.minX() - o.getX());
        x <= Math.min(R, clip.maxX() - o.getX());
        x++)
      for (int z = Math.max(-R, clip.minZ() - o.getZ());
          z <= Math.min(R, clip.maxZ() - o.getZ());
          z++) {
        int r = (int) Math.round(Math.hypot(x, z));
        double angle = Math.atan2(z, x) / Math.PI;
        int arc = (int) Math.round(Math.abs(Math.IEEEremainder(angle * 16, 1)) * 10);
        int spoke = (int) Math.round(Math.abs(Math.IEEEremainder(angle * 8, 1)) * 10);
        for (int y = -DEPTH; y <= ROOF; y++) {
          Block b = design(x, y, z, r, arc, spoke);
          if (b == null) continue;
          p.setWithOffset(o, x, y, z);
          if (clip.isInside(p) && (b != AIR || !l.isEmptyBlock(p)))
            l.setBlock(p, b.defaultBlockState(), 2);
        }
        if (r <= 49 && (r >= 46 || x % 8 == 0 && z % 8 == 0))
          for (int i = 9; i <= 48 && o.getY() - i >= l.getMinBuildHeight(); i++) {
            p.setWithOffset(o, x, -i, z);
            if (l.getBlockState(p).isSolid()) break;
            if (clip.isInside(p)) l.setBlock(p, DEEPSLATE_BRICKS.defaultBlockState(), 2);
          }
      }
    // Four chests in the stands, two vault chests in the lower galleries.
    for (int i = 0; i < 6; i++) {
      int sign = (i & 1) == 0 ? 1 : -1;
      boolean vault = i >= 4;
      BlockPos at =
          vault
              ? o.offset(sign * 39, -7, 0)
              : o.offset(sign * 26, seats(37, 26) + 1, i < 2 ? 26 : -26);
      if (!clip.isInside(at)) continue;
      l.setBlock(
          at,
          CHEST
              .defaultBlockState()
              .setValue(ChestBlock.FACING, sign > 0 ? Direction.WEST : Direction.EAST),
          2);
      if (l.getBlockEntity(at)
          instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
        chest.setLootTable(
            Main.key("chests/muscle_arena" + (vault ? "_vault" : "")), l.getSeed() ^ at.asLong());
        chest.setChanged();
      }
    }
    // Keep the throne clear of initial guards. The lever powers the adjacent altar directly.
    if (clip.isInside(o.above(2))) l.setBlock(o.above(2), Main.ALTAR.get().defaultBlockState(), 2);
    if (clip.isInside(o.above(2).north()))
      l.setBlock(
          o.above(2).north(),
          LEVER
              .defaultBlockState()
              .setValue(LeverBlock.FACE, AttachFace.WALL)
              .setValue(LeverBlock.FACING, Direction.NORTH),
          2);
    for (int i = 0; i < 100; i++) {
      BlockPos at = o.offset(cage(i));
      if (!clip.isInside(at)) continue;
      l.setBlock(at, SPAWNER.defaultBlockState(), 2);
      if (l.getBlockEntity(at) instanceof SpawnerBlockEntity sp) {
        sp.load(Halls.spawnData(Guard.ARENA_IRON_GOLEM));
        sp.setChanged();
      }
    }
    for (int i = 0; i < 40; i++) {
      double a = (i + .5) * Math.PI / 10;
      int r = i < 20 ? 24 : 15;
      BlockPos at =
          o.offset((int) Math.round(Math.cos(a) * r), 1, (int) Math.round(Math.sin(a) * r));
      if (clip.isInside(at)) {
        var m = Guard.ARENA_IRON_GOLEM.make(l.getLevel(), at, true);
        if (m != null) l.addFreshEntity(m);
      }
    }
  }
}
