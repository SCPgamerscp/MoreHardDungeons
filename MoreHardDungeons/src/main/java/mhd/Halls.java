package mhd;

import static net.minecraft.world.level.block.Blocks.*;

import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

final class Halls extends StructurePiece {
  final Kind kind;
  final long seed;
  final Maze[] maze;

  record Palette(
      Block wall,
      Block worn,
      Block trim,
      Block tile,
      Block inlay,
      Block gem,
      Block light,
      Block ornament) {}

  final Palette colors;

  Halls(Kind k, int x, int y, int z, long seed) {
    super(Main.PIECE.get(), 0, new BoundingBox(x, y, z, x + 75, y + 28, z + 75));
    kind = k;
    this.seed = seed;
    maze = routes(seed);
    colors = palette(k);
  }

  Halls(CompoundTag t) {
    super(Main.PIECE.get(), t);
    kind = Kind.valueOf(t.getString("Theme"));
    seed = t.getLong("Layout");
    maze = routes(seed);
    colors = palette(kind);
  }

  static Maze[] routes(long seed) {
    return new Maze[] {new Maze(seed, 22, 2), new Maze(~seed, 2, 22)};
  }

  protected void addAdditionalSaveData(StructurePieceSerializationContext c, CompoundTag t) {
    t.putString("Theme", kind.name());
    t.putLong("Layout", seed);
  }

  static Palette palette(Kind k) {
    return switch (k) {
      case CATACOMBS ->
          new Palette(
              STONE_BRICKS,
              MOSSY_STONE_BRICKS,
              DEEPSLATE_TILES,
              POLISHED_ANDESITE,
              CRACKED_STONE_BRICKS,
              BONE_BLOCK,
              SOUL_LANTERN,
              CHISELED_STONE_BRICKS);
      case PIG ->
          new Palette(
              NETHER_BRICKS,
              CRACKED_NETHER_BRICKS,
              POLISHED_BLACKSTONE_BRICKS,
              CHISELED_POLISHED_BLACKSTONE,
              RED_NETHER_BRICKS,
              GILDED_BLACKSTONE,
              SHROOMLIGHT,
              CHISELED_NETHER_BRICKS);
      case GOLEM ->
          new Palette(
              TUFF,
              ANDESITE,
              STONE_BRICKS,
              POLISHED_ANDESITE,
              SMOOTH_STONE,
              CUT_COPPER,
              LANTERN,
              CHISELED_STONE_BRICKS);
      case WARDEN ->
          new Palette(
              DEEPSLATE_BRICKS,
              CRACKED_DEEPSLATE_BRICKS,
              DEEPSLATE_TILES,
              POLISHED_DEEPSLATE,
              SCULK,
              SCULK_CATALYST,
              SOUL_LANTERN,
              CHISELED_DEEPSLATE);
      case ICE ->
          new Palette(
              PACKED_ICE,
              SNOW_BLOCK,
              QUARTZ_BRICKS,
              BLUE_ICE,
              PACKED_ICE,
              AMETHYST_BLOCK,
              SEA_LANTERN,
              CHISELED_QUARTZ_BLOCK);
      case CATHEDRAL_OF_MERCY, SILVER_HOLY_CASTLE, MUSCLE_ARENA, SKYTREE ->
          throw new IllegalArgumentException("Use SkyTree for the tower");
      case CASTLE ->
          new Palette(
              STONE_BRICKS,
              CRACKED_STONE_BRICKS,
              DARK_OAK_LOG,
              DARK_OAK_PLANKS,
              RED_WOOL,
              POLISHED_BLACKSTONE,
              LANTERN,
              BOOKSHELF);
    };
  }

  @Override
  public void postProcess(
      WorldGenLevel l,
      StructureManager structures,
      ChunkGenerator gen,
      RandomSource random,
      BoundingBox clip,
      ChunkPos chunk,
      BlockPos pivot) {
    // All mutable state is local. Adjacent chunks can generate in any order.
    int minX = boundingBox.minX(), minZ = boundingBox.minZ(), base = boundingBox.minY();
    BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    for (int x = Math.max(0, clip.minX() - minX); x <= Math.min(75, clip.maxX() - minX); x++)
      for (int z = Math.max(0, clip.minZ() - minZ); z <= Math.min(75, clip.maxZ() - minZ); z++) {
        int u = x % 15, v = z % 15;
        boolean edge = x == 0 || x == 75 || z == 0 || z == 75;
        boolean tower = (x < 10 || x > 65) && (z < 10 || z > 65);
        int top = tower ? 27 : 20;
        if (z == 0 && x >= 30 && x <= 44) top = 24;
        for (int y = 0; y <= top + 1; y++) {
          cursor.set(minX + x, base + y, minZ + z);
          if (!clip.isInside(cursor)) continue;
          Block b;
          if (y >= 20) {
            if (y == 20) b = colors.trim;
            else if (y == top + 1)
              b =
                  (edge || tower && (x == 9 || x == 66 || z == 9 || z == 66)) && ((x + z) & 1) == 0
                      ? colors.ornament
                      : null;
            else if (tower)
              b =
                  edge || x == 9 || x == 66 || z == 9 || z == 66 || y == top
                      ? (y == top ? colors.trim : colors.wall)
                      : AIR;
            else b = y == top ? colors.trim : (x == 37 && y == 22 ? colors.gem : colors.wall);
          } else b = block(x, y, z, u, v, edge);
          if (b == null) continue;
          BlockState state = b.defaultBlockState();
          if (b == STONE_BRICK_STAIRS) state = state.setValue(StairBlock.FACING, Direction.EAST);
          l.setBlock(cursor, state, 2);
        }
        if (edge || u == 0 && v == 0) {
          for (int d = 1; d <= 40 && base - d >= l.getMinBuildHeight(); d++) {
            cursor.set(minX + x, base - d, minZ + z);
            if (l.getBlockState(cursor).isSolidRender(l, cursor)) break;
            l.setBlock(cursor, colors.trim.defaultBlockState(), 2);
          }
        }
      }
    for (int floor = 0; floor < 2; floor++)
      for (int room = 0; room < 25; room++) {
        BlockPos center =
            new BlockPos(minX + room % 5 * 15 + 7, base + floor * 10 + 1, minZ + room / 5 * 15 + 7);
        populate(l, clip, center, floor, room);
      }
  }

  Block block(int x, int y, int z, int u, int v, boolean edge) {
    int floor = y / 10, h = y % 10;
    Palette c = colors;
    if (z >= 66 && z <= 68 && x >= 32 && x <= 41 && y > 0 && y <= 10) {
      int rise = x - 31;
      return y < rise ? c.trim : y == rise ? STONE_BRICK_STAIRS : AIR;
    }
    if (h == 0) {
      if (edge || u == 0 || v == 0) return c.trim;
      int r = Math.max(Math.abs(u - 7), Math.abs(v - 7));
      if (r == 4 || u == 7 || v == 7) return c.inlay;
      return r == 0 ? c.gem : c.tile;
    }
    if (u == 0 || v == 0) {
      int d = Math.abs((u == 0 ? v : u) - 7);
      boolean gate =
          edge
              ? z == 0 && x >= 35 && x <= 39 && floor == 1
              : u == 0
                  ? maze[floor].open(z / 15 * 5 + x / 15, 3)
                  : maze[floor].open(z / 15 * 5 + x / 15, 0);
      if (gate && d <= 2 && h <= (d == 2 ? 4 : 5)) return AIR;
      if (edge && floor == 1) {
        if (d == 5) return h == 3 || h == 7 ? c.ornament : c.trim;
        if (d == 4 && (h == 2 || h == 8)) return c.ornament;
        if (gate && h == 8 - d && d <= 3) return c.gem;
        if (!gate && d <= 3 && h >= 2 && h <= 8) {
          if (d == 0 && h >= 4 && h <= 5) return IRON_BARS;
          if (d + Math.abs(h - 5) == 3) return c.trim;
          if (d + Math.abs(h - 5) == 2) return c.gem;
        }
      }
      if (h == 1 || h == 9 || u == 0 && v == 0 || gate && d == 3) return c.trim;
      if (h == 6 && d == 0) return gate ? c.gem : c.ornament;
      if (edge && h == 4 && d == 0 && floor == 1) return IRON_BARS;
      return ((x * 13 + z * 7 + h * 3 + seed) & 7) == 0 ? c.worn : c.wall;
    }
    int a = Math.abs(u - 7), b = Math.abs(v - 7);
    if (a == 5 && b == 5) return h == 1 || h == 8 ? c.ornament : h == 5 ? c.gem : c.trim;
    if (h == 9 && (a == 5 || b == 5)) return c.trim;
    if (h == 8 && (a == 4 && b == 5 || a == 5 && b == 4)) return c.ornament;
    int room = x / 15 + z / 15 * 5;
    if (room == 22) return AIR;
    if (room == 2 && floor == 0) {
      if (v == 3 && a <= 3) return h == 1 ? c.trim : h == 2 ? c.gem : AIR;
      if (a == 3 && v == 4) return h <= 3 ? c.ornament : h == 4 ? c.light : AIR;
      if (a <= 2 && v >= 4 && h == 1) return c.inlay;
      return AIR;
    }
    int style = (int) Math.floorMod(seed + room * 7L + floor * 13L, 5);
    if (u == 2 && v == 4 && room % 3 == 0) return h == 1 ? c.ornament : h == 2 ? c.light : AIR;
    if (style == 0 && a == 4 && b <= 2 && h <= 2) return h == 2 ? c.ornament : c.trim;
    if (style == 1 && a == 6 && b <= 3 && h <= 4) return h == 4 ? c.trim : c.ornament;
    // Theme-specific landmarks occupy only the side bays, away from doorways.
    if (style == 1 && a == 5 && b <= 2) {
      switch (kind) {
        case CATACOMBS:
          if (h <= 2) return h == 2 && b == 2 ? BONE_BLOCK : STONE_BRICKS;
          break;
        case GOLEM:
          if (h <= 4 - b) return h == 4 ? LIGHTNING_ROD : CUT_COPPER;
          break;
        case WARDEN:
          if (h == 1) return SCULK;
          if (h == 2 && b == 0) return SCULK_SENSOR;
          break;
        case PIG:
          if (h == 1) return MAGMA_BLOCK;
          if (h == 2 && b == 2) return GILDED_BLACKSTONE;
          break;
        case ICE:
          if (h >= 5 + b || h <= 3 - b) return b == 0 ? BLUE_ICE : PACKED_ICE;
          break;
        case CASTLE:
          if (h == 1) return DARK_OAK_PLANKS;
          if (h == 2 && b == 2) return BOOKSHELF;
          break;
      }
    }
    if (style == 2 && a == 3 && b == 3 && h <= 6) return h == 6 ? c.gem : c.trim;
    if (style == 3 && b == 4 && a >= 2 && a <= 4 && h <= 2) return h == 1 ? c.wall : IRON_BARS;
    if (style == 4 && a == 4 && b == 4 && h <= 3) return h == 3 ? c.gem : c.inlay;
    return AIR;
  }

  void populate(WorldGenLevel l, BoundingBox clip, BlockPos center, int floor, int room) {
    int i = room + floor * 25;
    boolean vault = i == 2;
    if (room == 22 || i == 27) return;
    var guards = Guard.BY_KIND.get(kind);
    int idx = Math.floorMod(seed + i, guards.size());
    if (vault || i % 4 == 1)
      chest(l, clip, vault ? center.above() : center.offset(3, 0, -1), vault);
    if (vault || i % 5 == 1 || i % 5 == 3)
      place(l, clip, center.offset(-2, 0, -3), Main.CURSES.get(kind).get());
    if (kind == Kind.WARDEN ? i % 6 == 0 : i % 2 == 0) {
      BlockPos pos = center.offset(0, vault ? 1 : 0, 2);
      if (place(l, clip, pos, SPAWNER) && l.getBlockEntity(pos) instanceof SpawnerBlockEntity sp) {
        sp.load(spawnData(guards.get(Math.floorMod(i / 2 + (int) seed, guards.size()))));
        sp.setChanged();
      }
    }
    int count =
        kind == Kind.WARDEN ? (i % 3 == 0 || vault ? 1 : 0) : vault ? 3 : i % 3 == 1 ? 2 : 1;
    for (int j = 0; j < count; j++) {
      BlockPos p = center.offset(j == 0 ? -2 : j == 1 ? 2 : 0, vault ? 1 : 0, j == 2 ? -2 : 1);
      if (clip.isInside(p)) {
        var mob = guards.get((idx + j) % guards.size()).make(l.getLevel(), p, true);
        if (mob != null) l.addFreshEntity(mob);
      }
    }
  }

  static CompoundTag spawnData(Guard g) {
    CompoundTag root = new CompoundTag(),
        data = new CompoundTag(),
        entity = new CompoundTag(),
        forge = new CompoundTag();
    forge.putString(Guard.TAG, g.id());
    entity.put("ForgeData", forge);
    entity.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(g.type).toString());
    Zombification.protectTemplate(entity);
    Waves.showWeapon(entity, g);
    data.put("entity", entity);
    data.put("custom_spawn_rules", new CompoundTag());
    root.put("SpawnData", data);
    root.putShort("Delay", (short) 40);
    root.putShort("MinSpawnDelay", (short) 200);
    root.putShort("MaxSpawnDelay", (short) 500);
    root.putShort("SpawnCount", Waves.count(g));
    root.putShort("MaxNearbyEntities", Waves.CAP);
    root.putShort("RequiredPlayerRange", (short) 16);
    root.putShort("SpawnRange", (short) 4);
    return root;
  }

  boolean place(WorldGenLevel l, BoundingBox clip, BlockPos p, Block b) {
    return clip.isInside(p) && l.setBlock(p, b.defaultBlockState(), 2);
  }

  void chest(WorldGenLevel l, BoundingBox clip, BlockPos p, boolean vault) {
    if (place(l, clip, p, CHEST) && l.getBlockEntity(p) instanceof ChestBlockEntity chest) {
      chest.setLootTable(
          Main.key("chests/" + kind.id() + (vault ? "_vault" : "")), seed ^ p.asLong());
      chest.setChanged();
    }
  }
}
