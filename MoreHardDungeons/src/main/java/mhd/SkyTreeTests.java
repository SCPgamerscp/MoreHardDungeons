package mhd;

import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class SkyTreeTests {
  @GameTest(template = "test_cell")
  public static void insects(GameTestHelper h) {
    var level = h.getLevel();
    var p = h.absolutePos(new BlockPos(3, 2, 3));
    for (Guard g : Guard.BY_KIND.get(Kind.SKYTREE)) {
      var mob = g.make(level, p, true);
      level.addFreshEntity(mob);
      float base =
          (float)
              mob.getAttributeBaseValue(
                  net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
      h.assertTrue(
          mob.getHealth() == base + 80
              && mob.getMaxHealth() == base + 80
              && mob.getAbsorptionAmount() == 80,
          "initial stats " + g);
      mob.setHealth(2);
      mob.setAbsorptionAmount(1);
      g.maintain(mob, false);
      h.assertTrue(mob.getAbsorptionAmount() == 1 && mob.getHealth() == 2, "refill " + g);
      mob.removeAllEffects();
      g.maintain(mob, false);
      h.assertTrue(
          mob.getHealth() == 2
              && mob.getMaxHealth() == base + 80
              && mob.getAbsorptionAmount() == 80
              && mob.getEffect(MobEffects.DAMAGE_BOOST).getAmplifier() == 6
              && mob.getEffect(MobEffects.REGENERATION).getAmplifier() == 4,
          "reapply " + g);
      for (int i = 0; i < 2; i++) {
        var victim = h.spawn(EntityType.IRON_GOLEM, 3, 2, 4);
        h.assertTrue(mob.doHurtTarget(victim), "hit " + g);
        var poison = victim.getEffect(MobEffects.POISON);
        h.assertTrue(
            poison != null && poison.getDuration() == 200 && poison.getAmplifier() == 6,
            "poison " + g + " " + poison);
        if (mob instanceof Bee bee) h.assertFalse(bee.hasStung(), "lost stinger");
        victim.discard();
      }
      mob.discard();
    }
    var bee = h.spawn(EntityType.BEE, 3, 2, 3);
    var cow = h.spawn(EntityType.COW, 3, 2, 4);
    bee.doHurtTarget(cow);
    h.assertTrue(bee.hasStung(), "ordinary bee changed");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void elixirs(GameTestHelper h) {
    var user = h.makeMockSurvivalPlayer();
    for (String id :
        new String[] {"regen_stew", "resistance_stew", "resistance_4", "healing_boost"}) {
      user.removeAllEffects();
      var item = Rewards.GIFTS.get(id).get();
      item.setCount(64);
      var remaining = item.finishUsingItem(h.getLevel(), user);
      h.assertTrue(remaining.getCount() == 63 && remaining.getMaxStackSize() == 64, id);
      var effect =
          user.getEffect(
              id.equals("healing_boost")
                  ? Main.HEALING.get()
                  : id.equals("regen_stew")
                      ? MobEffects.REGENERATION
                      : MobEffects.DAMAGE_RESISTANCE);
      h.assertTrue(
          effect != null
              && effect.getAmplifier() == (id.equals("resistance_4") ? 3 : 0)
              && effect.getDuration() == (id.endsWith("stew") ? 12000 : 3600),
          "duration " + id);
    }
    user.setHealth(1);
    user.heal(2);
    h.assertTrue(user.getHealth() == 7, "heal");
    MobEffects.REGENERATION.applyEffectTick(user, 0);
    h.assertTrue(user.getHealth() == 10, "regen");
    user.setHealth(1);
    MobEffects.HEAL.applyInstantenousEffect(null, null, user, 0, 1);
    h.assertTrue(user.getHealth() == 13, "instant health");
    user.removeAllEffects();
    user.heal(1);
    h.assertTrue(user.getHealth() == 14, "normal heal");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void totems(GameTestHelper h) {
    for (var hand : InteractionHand.values()) {
      var player = h.makeMockSurvivalPlayer();
      player.setItemInHand(hand, new ItemStack(Items.TOTEM_OF_UNDYING, 64));
      h.assertTrue(player.getItemInHand(hand).getMaxStackSize() == 64, "stack " + hand);
      player.hurt(player.damageSources().generic(), 1000);
      var stack = player.getItemInHand(hand);
      h.assertTrue(
          player.isAlive()
              && player.getHealth() == 1
              && stack.is(Items.TOTEM_OF_UNDYING)
              && stack.getCount() == 63,
          "resurrection " + hand + " hp " + player.getHealth() + " " + stack);
    }
    h.succeed();
  }

  @GameTest(template = "test_cell", timeoutTicks = 500)
  public static void skyRoute(GameTestHelper h) {
    var l = h.getLevel();
    var placement =
        (RandomSpreadStructurePlacement)
            l.registryAccess()
                .registryOrThrow(Registries.STRUCTURE_SET)
                .get(Main.key("skytree"))
                .placement();
    for (int region = 10; region < 22; region++) {
      var cp = placement.getPotentialStructureChunk(l.getSeed(), region * 39, 390);
      if (!placement.isStructureChunk(l.getChunkSource().getGeneratorState(), cp.x, cp.z)) continue;
      l.getChunk(cp.x, cp.z);
      var starts =
          l.structureManager()
              .startsForStructure(cp, s -> s instanceof Fortress f && f.kind == Kind.SKYTREE);
      if (starts.isEmpty()) continue;
      var box = starts.get(0).getBoundingBox();
      var o = new BlockPos(box.minX() + 37, box.minY() + 8, box.minZ() + 37);
      h.assertTrue(
          box.maxY() <= 319 && l.getBlockState(o.above(148)).is(Blocks.SEA_LANTERN), "spire");
      for (int z = -37; z <= -9; z++) checkWalk(h, o.offset(0, 0, z));
      for (int x = -6; x <= 0; x++) checkWalk(h, o.offset(x, 0, -9));
      for (int z = -9; z <= -5; z++) checkWalk(h, o.offset(-6, 0, z));
      for (int x = -6; x < 0; x++) checkWalk(h, o.offset(x, 120, 0));
      for (int f = 0; f <= 12; f++) {
        int s = f % 2 == 0 ? 1 : -1;
        var c = o.above(10 * f);
        if (f < 12) {
          for (int y = 1; y <= 10; y++)
            for (int lane = 4; lane <= 6; lane++) {
              var stair = c.offset((y - 6) * s, y, -lane * s);
              var state = l.getBlockState(stair);
              h.assertTrue(
                  state.is(Blocks.QUARTZ_STAIRS)
                      && state.getValue(StairBlock.FACING)
                          == (s == 1 ? Direction.EAST : Direction.WEST),
                  "step " + stair);
              for (int t = 1; t <= 2; t++)
                h.assertTrue(l.isEmptyBlock(stair.above(t)), "headroom " + stair);
            }
          for (int z = -5; z <= 5; z++) {
            var landing = c.offset(6 * s, 10, z);
            h.assertTrue(
                !l.isEmptyBlock(landing)
                    && l.isEmptyBlock(landing.above())
                    && l.isEmptyBlock(landing.above(2)),
                "landing " + landing);
          }
        }
        var chest = f == 12 ? c.above() : c.offset(-s * 8, 1, 0);
        h.assertTrue(
            l.getBlockEntity(chest) instanceof ChestBlockEntity be
                && !be.isEmpty()
                && l.isEmptyBlock(chest.above()),
            "chest " + f);
        h.assertTrue(
            l.getBlockEntity(c.offset(8 * s, 1, 0)) instanceof SpawnerBlockEntity, "spawner " + f);
        if (f % 2 == 0)
          h.assertTrue(
              l.getBlockEntity(c.offset(0, 1, f % 4 == 0 ? 8 : -8)) instanceof Curse.Source core
                  && core.owner == null,
              "curse " + f);
      }
      h.succeed();
      return;
    }
    h.fail("Tower not generated");
  }

  private static void checkWalk(GameTestHelper h, BlockPos p) {
    var l = h.getLevel();
    var feet = l.getBlockState(p.above());
    h.assertTrue(
        !l.isEmptyBlock(p)
            && (feet.isAir() || feet.is(Blocks.SNOW) && feet.getValue(SnowLayerBlock.LAYERS) == 1)
            && l.isEmptyBlock(p.above(2)),
        "walk " + p + " " + feet);
  }

  @GameTest(template = "test_cell")
  public static void trapSphere(GameTestHelper h) {
    var level = h.getLevel();
    var pos = h.absolutePos(new BlockPos(3, 2, 3));
    var block = Main.CURSES.get(Kind.SKYTREE).get();
    level.setBlockAndUpdate(pos, block.defaultBlockState());
    var source = (Curse.Source) level.getBlockEntity(pos);
    var mob = h.spawn(EntityType.COW, 2, 3, 3);
    source.pulse(level, Kind.SKYTREE);
    h.assertFalse(mob.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "natural hit mob");
    source.owner = mob.getUUID();
    source.pulse(level, Kind.SKYTREE);
    h.assertFalse(mob.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "owner slowed");
    block.setPlacedBy(
        level, pos, block.defaultBlockState(), h.makeMockSurvivalPlayer(), ItemStack.EMPTY);
    var center = net.minecraft.world.phys.Vec3.atCenterOf(pos);
    mob.moveTo(center.x + 20, center.y + 20, center.z);
    source.pulse(level, Kind.SKYTREE);
    h.assertFalse(mob.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "outside sphere");
    mob.moveTo(center.x, center.y + 28, center.z);
    source.pulse(level, Kind.SKYTREE);
    h.assertTrue(
        mob.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
            && mob.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 5,
        "edge of sphere");
    mob.discard();
    h.succeed();
  }
}
