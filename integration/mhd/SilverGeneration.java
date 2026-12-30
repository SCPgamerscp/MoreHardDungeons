package mhd;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class SilverGeneration {
  @GameTest(template = "test_cell", timeoutTicks = 800)
  public static void castleWorlds(GameTestHelper h) {
    for (var dim : List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
      var l = h.getLevel().getServer().getLevel(dim);
      var placement =
          (RandomSpreadStructurePlacement)
              l.registryAccess()
                  .registryOrThrow(Registries.STRUCTURE_SET)
                  .get(Main.key("silver_holy_castle"))
                  .placement();
      boolean found = false;
      for (int r = 3; r <= 30; r++) {
        var cp = placement.getPotentialStructureChunk(l.getSeed(), r * 64, 192);
        var part =
            l.getChunk(cp.x, cp.z, net.minecraft.world.level.chunk.ChunkStatus.STRUCTURE_STARTS);
        var start =
            part.getAllStarts().values().stream()
                .filter(
                    s ->
                        s.isValid()
                            && s.getStructure() instanceof Fortress f
                            && f.kind == Kind.SILVER_HOLY_CASTLE)
                .findFirst()
                .orElse(null);
        if (start == null) continue;
        var b = start.getBoundingBox();
        var o = new BlockPos(b.minX() + 48, b.minY() + 9, b.minZ() + 48);
        h.assertTrue(
            l.getBlockState(o.offset(SilverCastle.ALTAR)).is(Main.GRAIL_ALTAR.get()),
            "altar " + dim);
        Set<BlockPos> distinct = new HashSet<>();
        for (int i = 0; i < 200; i++) {
          var p = o.offset(SilverCastle.cage(i));
          h.assertTrue(
              distinct.add(p) && l.getBlockEntity(p) instanceof SpawnerBlockEntity,
              "cage " + i + " " + p + " " + dim);
          var t = l.getBlockEntity(p).saveWithoutMetadata();
          var entity = t.getCompound("SpawnData").getCompound("entity");
          h.assertTrue(
              entity
                      .getCompound("ForgeData")
                      .getString(Guard.TAG)
                      .equals(i % 2 == 0 ? "castle_vindicator" : "castle_skeleton")
                  && t.getShort("SpawnCount") == 9,
              "type " + i);
        }
        for (int i = 0; i < 10; i++) {
          var chest = (ChestBlockEntity) l.getBlockEntity(o.offset(SilverCastle.chest(i)));
          h.assertTrue(
              chest != null && chest.hasAnyOf(Set.of(HolyGear.GRAIL.get())),
              "grail " + i + " " + dim);
        }
        System.out.println(
            "CASTLE_GENERATED " + dim.location() + " " + o + " cages=" + distinct.size());
        found = true;
        break;
      }
      h.assertTrue(found, "castle not found " + dim);
    }
    h.succeed();
  }
}
