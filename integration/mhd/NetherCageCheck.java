package mhd;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class NetherCageCheck {
  @GameTest(template = "test_cell", timeoutTicks = 400)
  public static void generatedNetherCages(GameTestHelper h) {
    var l = h.getLevel().getServer().getLevel(Level.NETHER);
    var placement =
        (RandomSpreadStructurePlacement)
            l.registryAccess()
                .registryOrThrow(Registries.STRUCTURE_SET)
                .get(Main.key("nether"))
                .placement();
    var c = placement.getPotentialStructureChunk(l.getSeed(), -80, 40);
    l.getChunk(c.x, c.z);
    var box =
        l.structureManager()
            .startsForStructure(c, s -> s instanceof Fortress f && f.kind == Kind.PIG)
            .get(0)
            .getBoundingBox();
    List<BlockPos> cages = new ArrayList<>();
    for (int room : new int[] {0, 2, 4}) {
      var p =
          new BlockPos(
              box.minX() + 7 + room * 15, box.minY() + (room == 2 ? 2 : 1), box.minZ() + 9);
      var chunk = new ChunkPos(p);
      l.setChunkForced(chunk.x, chunk.z, true);
      l.getChunkAt(p);
      cages.add(p);
    }
    h.runAfterDelay(
        25,
        () -> {
          EnumSet<Guard> spawned = EnumSet.noneOf(Guard.class);
          var before = l.getEntitiesOfClass(Mob.class, AABB.of(box), m -> Guard.of(m) != null);
          int count = 0;
          for (var m : before) {
            var g = Guard.of(m);
            if (g == Guard.PIGLIN_BERSERK || g == Guard.HOGLIN_BERSERK) {
              count++;
              h.assertTrue(
                  m.saveWithoutId(new CompoundTag()).getBoolean("IsImmuneToZombification"),
                  "initial mob " + g);
            }
          }
          System.out.println("NETHER_INITIAL protected=" + count + " tagged=" + before.size());
          var player =
              new FakePlayer(
                  l, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "MHDVerifier"));
          player.moveTo(cages.get(0).above(2), 0, 0);
          l.addNewPlayer(player);
          try {
            for (var p : cages) {
              var cage = (SpawnerBlockEntity) l.getBlockEntity(p);
              var spawn = cage.saveWithoutMetadata();
              var tag = spawn.getCompound("SpawnData").getCompound("entity");
              var g = Guard.IDS.get(tag.getCompound("ForgeData").getString(Guard.TAG));
              h.assertTrue(
                  tag.getBoolean("IsImmuneToZombification") == (g != Guard.ZOGLIN_BERSERK),
                  "template " + g);
              player.moveTo(p.above(2), 0, 0);
              var area = new AABB(p).inflate(7);
              var old = l.getEntitiesOfClass(Mob.class, area);
              for (int t = 0; t <= spawn.getShort("Delay") + 12; t++)
                SpawnerBlockEntity.serverTick(l, p, l.getBlockState(p), cage);
              var added =
                  l.getEntitiesOfClass(Mob.class, area, m -> !old.contains(m) && Guard.of(m) == g);
              System.out.println("NETHER_CAGE " + g + " new=" + added.size());
              for (var m : added) {
                spawned.add(g);
                h.assertTrue(
                    m.saveWithoutId(new CompoundTag()).getBoolean("IsImmuneToZombification")
                        == (g != Guard.ZOGLIN_BERSERK),
                    "spawned " + g);
                m.discard();
              }
            }
          } finally {
            l.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            for (var p : cages) {
              var chunk = new ChunkPos(p);
              l.setChunkForced(chunk.x, chunk.z, false);
            }
          }
          h.assertTrue(spawned.containsAll(Guard.BY_KIND.get(Kind.PIG)), "missing mobs " + spawned);
          h.succeed();
        });
  }
}
