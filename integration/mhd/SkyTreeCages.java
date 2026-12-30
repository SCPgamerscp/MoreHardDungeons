package mhd;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class SkyTreeCages {
  @GameTest(template = "test_cell", timeoutTicks = 400)
  public static void towerWaves(GameTestHelper h) {
    var l = h.getLevel();
    var placement =
        (RandomSpreadStructurePlacement)
            l.registryAccess()
                .registryOrThrow(Registries.STRUCTURE_SET)
                .get(Main.key("skytree"))
                .placement();
    for (int r = 10; r < 22; r++) {
      var c = placement.getPotentialStructureChunk(l.getSeed(), r * 39, 390);
      if (!placement.isStructureChunk(l.getChunkSource().getGeneratorState(), c.x, c.z)) continue;
      l.getChunk(c.x, c.z);
      var starts =
          l.structureManager()
              .startsForStructure(c, s -> s instanceof Fortress f && f.kind == Kind.SKYTREE);
      if (starts.isEmpty()) continue;
      var box = starts.get(0).getBoundingBox();
      var center = new BlockPos(box.minX() + 37, box.minY() + 9, box.minZ() + 37);
      for (int x = 0; x <= 1; x++) {
        l.setChunkForced(c.x + x, c.z, true);
        l.getChunk(c.x + x, c.z);
      }
      h.runAfterDelay(
          20,
          () -> {
            var player = new FakePlayer(l, new GameProfile(UUID.randomUUID(), "TowerTest"));
            player.moveTo(center, 0, 0);
            l.addNewPlayer(player);
            try {
              var initial = EnumSet.noneOf(Guard.class);
              for (var m :
                  l.getEntitiesOfClass(Mob.class, AABB.of(box), e -> Guard.of(e) != null)) {
                var g = Guard.of(m);
                if (g.kind == Kind.SKYTREE) initial.add(g);
              }
              System.out.println("TOWER_INITIAL " + initial);
              h.assertTrue(
                  initial.containsAll(Guard.BY_KIND.get(Kind.SKYTREE)), "initial " + initial);
              var core = (Curse.Source) l.getBlockEntity(center.south(8));
              core.pulse(l, Kind.SKYTREE);
              h.assertTrue(
                  player.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 5,
                  "natural curse");
              var bee = (Bee) Guard.SKYTREE_BEE.make(l, center.east(2), true);
              l.addFreshEntity(bee);
              for (int n = 0; n < 6; n++) bee.targetSelector.tick();
              h.assertTrue(bee.getTarget() == player, "bee targeting");
              bee.discard();
              Set<Guard> spawned = EnumSet.noneOf(Guard.class);
              for (int f = 0; f < 5; f++) {
                var p = center.offset(f % 2 == 0 ? 8 : -8, 10 * f, 0);
                var cage = (SpawnerBlockEntity) l.getBlockEntity(p);
                player.moveTo(p.above(2), 0, 0);
                var area = new AABB(p).inflate(7);
                var before = l.getEntitiesOfClass(Mob.class, area);
                var tag = cage.saveWithoutMetadata().getCompound("SpawnData").getCompound("entity");
                var g = Guard.IDS.get(tag.getCompound("ForgeData").getString(Guard.TAG));
                for (int t = 0; t < 4; t++) {
                  int delay = cage.saveWithoutMetadata().getShort("Delay");
                  for (int tick = 0; tick <= delay + 5; tick++)
                    SpawnerBlockEntity.serverTick(l, p, l.getBlockState(p), cage);
                  var added =
                      l.getEntitiesOfClass(
                          Mob.class, area, m -> !before.contains(m) && Guard.of(m) == g);
                  if (added.isEmpty()) continue;
                  spawned.add(g);
                  System.out.println("TOWER_CAGE " + g + " new=" + added.size());
                  for (var mob : added) {
                    h.assertTrue(
                        mob.getHealth() == mob.getMaxHealth()
                            && mob.getAbsorptionAmount() == 80
                            && mob.getMainHandItem().isEmpty(),
                        "spawn stats "
                            + g
                            + " "
                            + mob.getHealth()
                            + "/"
                            + mob.getMaxHealth()
                            + " absorption="
                            + mob.getAbsorptionAmount());
                    mob.discard();
                  }
                  break;
                }
              }
              h.assertTrue(
                  spawned.containsAll(Guard.BY_KIND.get(Kind.SKYTREE)), "cages " + spawned);
            } finally {
              l.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
              for (int x = 0; x <= 1; x++) l.setChunkForced(c.x + x, c.z, false);
            }
            h.succeed();
          });
      return;
    }
    h.fail("No tower");
  }
}
