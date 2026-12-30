package mhd;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class ArenaGeneration {
  @GameTest(template = "test_cell", timeoutTicks = 500)
  public static void colosseum(GameTestHelper h) {
    for (var dim : List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
      var l = h.getLevel().getServer().getLevel(dim);
      var placement =
          (RandomSpreadStructurePlacement)
              l.registryAccess()
                  .registryOrThrow(Registries.STRUCTURE_SET)
                  .get(Main.key("muscle_arena"))
                  .placement();
      boolean found = false;
      for (int r = 3; r <= 26; r++) {
        var cp = placement.getPotentialStructureChunk(l.getSeed(), r * 64, -192);
        var chunk =
            l.getChunk(cp.x, cp.z, net.minecraft.world.level.chunk.ChunkStatus.STRUCTURE_STARTS);
        var start =
            chunk.getAllStarts().values().stream()
                .filter(
                    st ->
                        st.isValid()
                            && st.getStructure() instanceof Fortress fort
                            && fort.kind == Kind.MUSCLE_ARENA)
                .findFirst()
                .orElse(null);
        if (start == null) continue;
        var b = start.getBoundingBox();
        var o = new BlockPos(b.minX() + Arena.R, b.minY() + Arena.DEPTH, b.minZ() + Arena.R);
        h.assertTrue(
            l.getBlockEntity(o.above(2)) instanceof MuscleSummonerBlock.Source, "summoner " + dim);
        h.assertTrue(l.getBlockState(o.above(2).north()).is(Blocks.LEVER), "lever " + dim);
        for (int i = 3; i <= 8; i++) h.assertTrue(l.isEmptyBlock(o.above(i)), "headroom " + dim);
        for (int i = 0; i < 6; i++) {
          int side = i % 2 == 0 ? 1 : -1;
          var at = i < 4 ? o.offset(side * 26, 5, i < 2 ? 26 : -26) : o.offset(side * 39, -7, 0);
          h.assertTrue(
              l.getBlockEntity(at) instanceof ChestBlockEntity box
                  && Main.key("chests/muscle_arena" + (i >= 4 ? "_vault" : ""))
                      .toString()
                      .equals(box.saveWithoutMetadata().getString("LootTable"))
                  && l.isEmptyBlock(at.above())
                  && l.getBlockState(at.below()).isSolid(),
              "arena chest " + i + " in " + dim + " " + at);
        }
        Set<BlockPos> cages = new HashSet<>();
        for (int i = 0; i < 100; i++) {
          var at = o.offset(Arena.cage(i));
          h.assertTrue(
              cages.add(at) && l.getBlockEntity(at) instanceof SpawnerBlockEntity,
              "spawner " + i + " " + at + " " + dim);
          var tag = l.getBlockEntity(at).saveWithoutMetadata();
          var mob =
              tag.getCompound("SpawnData")
                  .getCompound("entity")
                  .getCompound("ForgeData")
                  .getString(Guard.TAG);
          h.assertTrue(
              mob.equals("arena_iron_golem")
                  && tag.getShort("SpawnCount") == 9
                  && tag.getShort("MaxNearbyEntities") == 18,
              "cage " + i);
        }
        System.out.println(
            "ARENA_GENERATED " + dim.location() + " " + o + " cages=" + cages.size());
        found = true;
        break;
      }
      h.assertTrue(found, "no land arena " + dim);
    }
    h.succeed();
  }
}
