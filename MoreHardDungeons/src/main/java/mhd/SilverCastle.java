package mhd;

import static java.lang.Math.*;
import static net.minecraft.world.level.block.Blocks.*;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

final class SilverCastle extends StructurePiece {
  static final int R = 48, DEPTH = 9, HEIGHT = 51;
  static final BlockPos ALTAR = new BlockPos(0, 3, 29);

  static Optional<Structure.GenerationStub> generate(Structure.GenerationContext c, int x, int z) {
    var g = c.chunkGenerator();
    var world = c.heightAccessor();
    int top = world.getMaxBuildHeight() - HEIGHT - 1, bottom = world.getMinBuildHeight() + DEPTH;
    int floor = g.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, world, c.randomState()) - 1;
    if (top < bottom || floor < world.getMinBuildHeight()) return Optional.empty();
    boolean hell =
        g instanceof NoiseBasedChunkGenerator n && n.stable(NoiseGeneratorSettings.NETHER);
    if (hell || floor > top) {
      var col = g.getBaseColumn(x, z - 46, world, c.randomState());
      floor = hell ? 53 : top;
      for (int h = min(top, hell ? 72 : top); h >= bottom; h--)
        if (col.getBlock(h).isSolid()
            && col.getBlock(h + 1).isAir()
            && col.getBlock(h + 5).isAir()) {
          floor = h;
          break;
        }
    }
    int y = max(bottom, min(floor, top));
    return Optional.of(
        new Structure.GenerationStub(
            new BlockPos(x, y, z), b -> b.addPiece(new SilverCastle(x, y, z))));
  }

  SilverCastle(int x, int y, int z) {
    super(Main.SILVER.get(), 0, new BoundingBox(x - R, y - DEPTH, z - R, x + R, y + HEIGHT, z + R));
  }

  SilverCastle(CompoundTag tag) {
    super(Main.SILVER.get(), tag);
  }

  protected void addAdditionalSaveData(StructurePieceSerializationContext c, CompoundTag t) {}

  // 80 vaulted crypt, 48 wall walk, 32 covered galleries, 40 nave and forecourt.
  static BlockPos cage(int n) {
    if (n < 80) return new BlockPos((n % 10) * 8 - 36, -8, n / 10 * 10 - 35);
    if (n < 128) {
      int s = n - 80, d = s % 12 * 6 - 33;
      return switch (s / 12) {
        case 0 -> new BlockPos(-43, 12, d);
        case 1 -> new BlockPos(43, 12, d);
        case 2 -> new BlockPos(d, 12, -43);
        default -> new BlockPos(d, 12, 43);
      };
    }
    if (n < 160) return new BlockPos(n % 2 == 0 ? -43 : 43, 1, (n - 128) / 2 * 4 - 30);
    int k = n - 160;
    return new BlockPos((k % 2 == 0 ? -1 : 1) * (k % 4 < 2 ? 12 : 22), 1, k / 4 * 7 - 32);
  }

  static BlockPos chest(int i) {
    int side = i % 2 == 0 ? 1 : -1;
    return switch (i / 2) {
      case 0 -> new BlockPos(side * 16, 1, -31);
      case 1 -> new BlockPos(side * 30, 1, -12);
      case 2 -> new BlockPos(side * 18, 1, 13);
      case 3 -> new BlockPos(side * 8, 1, 32);
      default -> new BlockPos(side * 16, -8, 23);
    };
  }

  static Block masonry(int x, int y, int z) {
    return (x * 13 + y * 17 + z * 7 & 7) == 0 ? POLISHED_DIORITE : QUARTZ_BRICKS;
  }

  static Block spire(int dx, int dz, int y, int h, int w) {
    int r = max(abs(dx), abs(dz));
    if (r > w || abs(dx) + abs(dz) > w * 2 - 2) return null;
    int peak = h + 2 * w + 4;
    if (y > peak) return AIR;
    if (y > h + 2 * w) return r == 0 ? (y == peak ? SEA_LANTERN : GOLD_BLOCK) : AIR;
    if (y >= h) {
      int e = w - (y - h) / 2;
      if (r > e) return AIR;
      if (r == e && (dx == 0 || dz == 0)) return GOLD_BLOCK;
      return r == e || y == h ? BLUE_CONCRETE : AIR;
    }
    if (y == h - 1 || y == h - 4 || y == 11) return CHISELED_QUARTZ_BLOCK;
    if (r == w || abs(dx) + abs(dz) == 2 * w - 2) {
      if (y < 7 && (dx == 0 || dz == 0)) return AIR;
      if (abs(dx) < 2 || abs(dz) < 2) return y % 7 == 0 ? SEA_LANTERN : LIGHT_BLUE_STAINED_GLASS;
      return abs(dx) == 2 || abs(dz) == 2 ? QUARTZ_PILLAR : QUARTZ_BRICKS;
    }
    return AIR;
  }

  static Block design(int x, int y, int z) {
    int a = abs(x), b = abs(z), edge = max(a, b), d = min(a, b);
    // Twin stairs to the crypt and to the upper battlements.
    if (a >= 30 && a <= 33 && z >= -34 && z <= -23) {
      int step = max(-9, -(z + 34));
      if (y == step) return POLISHED_ANDESITE;
      if (y > step && y <= step + 11) return AIR;
    }
    if (y < 0) {
      if (y == -9) return x % 8 == 0 || z % 10 == 0 ? POLISHED_DEEPSLATE : STONE_BRICKS;
      if (edge >= 46) return STONE_BRICKS;
      if (x % 8 == 0 && z % 10 == 0) return y == -2 ? SEA_LANTERN : CHISELED_STONE_BRICKS;
      if (y == -1 && (x % 8 == 0 || z % 10 == 0)) return STONE_BRICKS;
      return AIR;
    }
    if (y == 0) {
      if (a <= 3) return a == 3 ? GOLD_BLOCK : z % 8 == 0 ? BLUE_TERRACOTTA : BLUE_CONCRETE;
      if (z < 0 && a > 6 && a < 26 && z > -29 && z < -7) {
        int q = abs(a - 16) + abs(z + 18);
        if (q == 9) return SMOOTH_QUARTZ;
        if (q < 9) return q == 0 ? SEA_LANTERN : q < 3 ? GOLD_BLOCK : LIGHT_BLUE_GLAZED_TERRACOTTA;
      }
      if (edge >= 39) return STONE_BRICKS;
      return a % 8 == 0 || b % 8 == 0
          ? POLISHED_ANDESITE
          : (a + b) % 2 == 0 ? SMOOTH_QUARTZ : POLISHED_DIORITE;
    }
    if (a >= 34 && a <= 37 && z >= -8 && z <= 4) {
      int step = min(11, z + 8);
      if (y <= step) return y == step ? SMOOTH_QUARTZ : STONE_BRICKS;
      if (y <= 14) return AIR;
    }
    Block tower = spire(a - 42, b - 42, y, 26, 6);
    if (tower != null) return tower;
    tower = spire(a - 29, z - 5, y, 31, 5);
    if (tower != null) return tower;
    tower = spire(a - 28, z - 33, y, 37, 5);
    if (tower != null) return tower;
    tower = spire(a - 9, z + 43, y, 21, 4);
    if (tower != null && y >= 12 && y <= 15) return AIR;
    if (tower != null) return tower;
    if (edge == 38 && z >= 2 && z <= 5 && y >= 12) return AIR;
    if (edge >= 38) {
      if (y == 11) return CHISELED_QUARTZ_BLOCK;
      if (y >= 12)
        return (edge == 47 || edge == 38) && (y == 12 || y == 13 && d % 4 < 2)
            ? QUARTZ_BRICKS
            : AIR;
      if (z < 0 && a <= 4 && y <= 9 - a / 2) return AIR;
      if (edge >= 46) {
        if (y == 2 || y == 10) return POLISHED_ANDESITE;
        if (d % 6 == 0) return QUARTZ_PILLAR;
        if (d % 6 == 3 && y >= 4 && y <= 7) return LIGHT_BLUE_STAINED_GLASS;
        return masonry(x, y, z);
      }
      if (edge == 38 && d % 8 == 0) return y == 9 ? SEA_LANTERN : QUARTZ_PILLAR;
      if (edge == 38 && y >= 11 - min(2, abs(d % 8 - 4) / 2)) return QUARTZ_BRICKS;
      return AIR;
    }
    if (z < 0) {
      if (a == 16 && z == -18 && y <= 6) return y == 6 ? SEA_LANTERN : QUARTZ_PILLAR;
      if ((a == 15 || a == 17) && z == -18 && y == 5) return GOLD_BLOCK;
      if (a == 6 && b % 8 == 0 && y <= 4) return y == 4 ? SEA_LANTERN : CHISELED_QUARTZ_BLOCK;
      return AIR;
    }
    if (a > 26) return AIR;
    // A vaulted basilica with clerestory, rose windows, ribs and a raised throne.
    int roof = 32 - a / 2;
    if (y > roof) {
      if (a == 0 && z == 1 && y <= 40) return GOLD_BLOCK;
      if (a <= 2 && z == 1 && y == 38) return GOLD_BLOCK;
      return AIR;
    }
    if (y == roof) return a == 0 || z % 9 == 0 ? GOLD_BLOCK : BLUE_CONCRETE;
    if (y == roof - 1) return z % 9 == 0 ? QUARTZ_PILLAR : SMOOTH_QUARTZ;
    if (z == 0 || z == 37) {
      if (a <= 5 && y <= 13 - a / 2 && z == 0) return AIR;
      int r2 = a * a + (y - 21) * (y - 21);
      if (r2 < 36)
        return r2 >= 25 || a == 0 || y == 21
            ? GOLD_BLOCK
            : a == abs(y - 21) ? SEA_LANTERN : BLUE_STAINED_GLASS;
      if (a % 6 == 0) return QUARTZ_PILLAR;
      if (a % 6 == 3 && y >= 5 && y < 16) return LIGHT_BLUE_STAINED_GLASS;
      return masonry(x, y, z);
    }
    if (a >= 25) {
      if (z % 9 == 0 || z % 9 == 1) return QUARTZ_PILLAR;
      if (y > 3 && y <= 17 - abs(z % 9 - 5))
        return y == 10 || z % 9 == 5 ? YELLOW_STAINED_GLASS : BLUE_STAINED_GLASS;
      return masonry(x, y, z);
    }
    if (a >= 15 && a <= 16 && z % 9 <= 1 && y <= roof)
      return y == 2 || y == 16 ? GOLD_BLOCK : y == 17 ? SEA_LANTERN : QUARTZ_PILLAR;
    if (z % 9 == 0 && y >= roof - 3) return CHISELED_QUARTZ_BLOCK;
    if (a == 0 && z % 9 == 0 && y >= 19) return y == 19 ? SEA_LANTERN : CHAIN;
    if (z % 9 == 0 && a <= 3 && y == 20) return a == 3 ? SEA_LANTERN : GOLD_BLOCK;
    if (z >= 24 && a <= 6 && y <= min(2, z - 23))
      return a == 6 ? GOLD_BLOCK : CHISELED_QUARTZ_BLOCK;
    if (z == 35 && a <= 3 && y <= 10 - a) return a == 3 || y == 10 - a ? GOLD_BLOCK : BLUE_CONCRETE;
    if ((z == 34 || z == 33) && a <= 2 && y <= (a == 2 ? 5 : 3))
      return a == 2 ? GOLD_BLOCK : BLUE_WOOL;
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
    var o =
        new BlockPos(boundingBox.minX() + R, boundingBox.minY() + DEPTH, boundingBox.minZ() + R);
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
      l.setBlock(o.offset(ALTAR), Main.GRAIL_ALTAR.get().defaultBlockState(), 2);
    for (int i = 0; i < 200; i++) {
      var at = o.offset(cage(i));
      if (!clip.isInside(at)) continue;
      l.setBlock(at, SPAWNER.defaultBlockState(), 2);
      if (l.getBlockEntity(at) instanceof SpawnerBlockEntity sp) {
        sp.load(Halls.spawnData((i % 2 == 0) ? Guard.CASTLE_VINDICATOR : Guard.CASTLE_SKELETON));
        sp.setChanged();
      }
    }
    for (int i = 0; i < 10; i++) {
      var at = o.offset(chest(i));
      if (!clip.isInside(at)) continue;
      l.setBlock(at, CHEST.defaultBlockState(), 2);
      if (l.getBlockEntity(at) instanceof ChestBlockEntity chest)
        chest.setLootTable(
            Main.key("chests/silver_holy_castle" + (i == 6 || i == 7 ? "_vault" : "")),
            rng.nextLong());
    }
    for (int i = 0; i < 40; i++) {
      var at = o.offset((i % 2 == 0 ? 1 : -1) * (i % 4 < 2 ? 8 : 19), 1, -34 + i / 4 * 7);
      if (clip.isInside(at)) {
        var mob =
            (i % 4 < 2 ? Guard.CASTLE_VINDICATOR : Guard.CASTLE_SKELETON)
                .make(l.getLevel(), at, true);
        if (mob != null) l.addFreshEntity(mob);
      }
    }
  }
}
