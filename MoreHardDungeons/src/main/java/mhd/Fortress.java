package mhd;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;

public class Fortress extends Structure {
  static final Codec<Fortress> CODEC =
      RecordCodecBuilder.create(
          i ->
              i.group(
                      settingsCodec(i),
                      Codec.STRING.fieldOf("kind").forGetter((Fortress f) -> f.kind.id()))
                  .apply(i, Fortress::new));
  final Kind kind;

  Fortress(StructureSettings settings, String key) {
    super(settings);
    kind = Kind.valueOf(key.toUpperCase(Locale.ROOT));
  }

  public StructureType<?> type() {
    return Main.TYPE.get();
  }

  protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
    int x = c.chunkPos().getMiddleBlockX(), z = c.chunkPos().getMiddleBlockZ();
    if (kind == Kind.MUSCLE_ARENA) return Arena.generate(c, x, z);
    if (kind == Kind.SILVER_HOLY_CASTLE) return SilverCastle.generate(c, x, z);
    if (kind == Kind.CATHEDRAL_OF_MERCY) return Cathedral.generate(c, x, z);
    int y;
    if (kind == Kind.WARDEN) y = -35 - c.random().nextInt(10);
    else if (kind == Kind.PIG) {
      y = 48;
      var column = c.chunkGenerator().getBaseColumn(x, z - 38, c.heightAccessor(), c.randomState());
      for (int i = 94; i >= 32; i--)
        if (!column.getBlock(i).isAir()
            && column.getBlock(i + 1).isAir()
            && column.getBlock(i + 4).isAir()) {
          y = i;
          break;
        }
    } else
      y =
          c.chunkGenerator()
                  .getBaseHeight(
                      x,
                      z - 38,
                      Heightmap.Types.WORLD_SURFACE_WG,
                      c.heightAccessor(),
                      c.randomState())
              - 1;
    if (kind == Kind.SKYTREE) {
      if (y - 8 < c.heightAccessor().getMinBuildHeight()
          || y + SkyTree.HEIGHT >= c.heightAccessor().getMaxBuildHeight()) return Optional.empty();
      int ground = y;
      long layout = c.random().nextLong();
      return Optional.of(
          new GenerationStub(
              new BlockPos(x, ground, z),
              builder -> builder.addPiece(new SkyTree(x, ground, z, layout))));
    }
    if (y - 10 < c.heightAccessor().getMinBuildHeight()
        || y + 18 >= c.heightAccessor().getMaxBuildHeight()) return Optional.empty();
    int base = y - 10;
    long seed = c.random().nextLong();
    return Optional.of(
        new GenerationStub(
            new BlockPos(x, y, z),
            builder -> builder.addPiece(new Halls(kind, x - 37, base, z - 37, seed))));
  }
}
