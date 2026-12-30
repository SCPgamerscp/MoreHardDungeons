package mhd;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class PigDungeonTests {
  private static final Guard[] LIVE = {Guard.PIGLIN_BERSERK, Guard.HOGLIN_BERSERK};
  private static final String IMMUNE = "IsImmuneToZombification";

  private static void removeImmunity(Mob m) {
    if (m instanceof Piglin p) p.setImmuneToZombification(false);
    if (m instanceof Hoglin h) h.setImmuneToZombification(false);
  }

  private static boolean immune(Mob mob) {
    return mob.saveWithoutId(new CompoundTag()).getBoolean(IMMUNE);
  }

  private static EntityType<? extends Mob> target(Guard g) {
    return g == Guard.PIGLIN_BERSERK ? EntityType.ZOMBIFIED_PIGLIN : EntityType.ZOGLIN;
  }

  @GameTest(template = "test_cell")
  public static void netherReload(GameTestHelper h) {
    var l = h.getLevel().getServer().getLevel(Level.NETHER);
    for (Guard g : LIVE) {
      var p = new BlockPos(4, 60, 4);
      var initial = g.make(l, p, true);
      h.assertTrue(immune(initial), "initial immunity " + g);
      var tag = new CompoundTag();
      initial.save(tag);
      tag.remove(IMMUNE);
      tag.putInt("TimeInOverworld", 300);
      var existing = (Mob) EntityType.loadEntityRecursive(tag, l, e -> e);
      h.assertTrue(
          !immune(existing) && existing.getPersistentData().getBoolean(Guard.READY),
          "invalid old fixture");
      h.assertTrue(l.addFreshEntity(existing) && immune(existing), "reload " + g);
      h.assertTrue(
          existing.getUUID().equals(initial.getUUID()) && existing.isPersistenceRequired(),
          "replaced existing guard");
      removeImmunity(existing);
      int[] timer = {300};
      h.assertTrue(
          !ForgeEventFactory.canLivingConvert(existing, target(g), value -> timer[0] = value)
              && timer[0] == 0
              && immune(existing),
          "Forge conversion " + g);
      removeImmunity(existing);
      h.assertTrue(
          existing.convertTo(target(g), true) == null && existing.isAlive() && immune(existing),
          "direct conversion " + g);
      h.assertTrue(
          ForgeEventFactory.canLivingConvert(existing, EntityType.COW, value -> {}),
          "other conversion affected");
      existing.discard();
      var vanilla = g.type.create(l);
      vanilla.moveTo(p, 0, 0);
      l.addFreshEntity(vanilla);
      h.assertTrue(
          !immune(vanilla) && ForgeEventFactory.canLivingConvert(vanilla, target(g), v -> {}),
          "vanilla guard affected");
      var replacement = vanilla.convertTo(target(g), false);
      h.assertTrue(replacement != null, "vanilla conversion prevented");
      replacement.discard();
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void pigSpawnerMigration(GameTestHelper h) {
    var l = h.getLevel();
    var p = h.absolutePos(new BlockPos(3, 2, 3));
    l.setBlockAndUpdate(p, Blocks.SPAWNER.defaultBlockState());
    var cage = (SpawnerBlockEntity) l.getBlockEntity(p);
    for (var g : Guard.BY_KIND.get(Kind.PIG)) {
      boolean live = g != Guard.ZOGLIN_BERSERK;
      var egg = Rewards.GIFTS.get(g.id() + "_egg").get().getTag().getCompound("EntityTag");
      h.assertTrue(egg.getBoolean(IMMUNE) == live, "egg immunity " + g);
      var old = Halls.spawnData(g);
      var entity = old.getCompound("SpawnData").getCompound("entity");
      h.assertTrue(entity.getBoolean(IMMUNE) == live, "new cage " + g);
      entity.remove(IMMUNE);
      if (live) entity.putInt("TimeInOverworld", 299);
      var weighted = new ListTag();
      var choice = new CompoundTag();
      choice.putInt("weight", 1);
      choice.put("data", old.getCompound("SpawnData").copy());
      weighted.add(choice);
      old.put("SpawnPotentials", weighted);
      old.putShort("Delay", (short) 73);
      cage.load(old);
      var copy = cage.saveWithoutMetadata();
      for (var t :
          new CompoundTag[] {
            copy.getCompound("SpawnData").getCompound("entity"),
            copy.getList("SpawnPotentials", 10)
                .getCompound(0)
                .getCompound("data")
                .getCompound("entity")
          }) {
        h.assertTrue(
            t.getBoolean(IMMUNE) == live && t.getInt("TimeInOverworld") == 0,
            "legacy spawn tag " + g);
        var template = EntityType.loadEntityRecursive(t, l, e -> e);
        h.assertTrue(Guard.of(template) == g && immune((Mob) template) == live, "wrong mob " + g);
      }
      h.assertTrue(
          copy.getShort("Delay") == 73
              && copy.getShort("SpawnCount") == 9
              && copy.getShort("MaxNearbyEntities") == 18,
          "spawner changed");
      var plain = Halls.spawnData(g);
      var n = plain.getCompound("SpawnData").getCompound("entity");
      n.remove("ForgeData");
      n.remove(IMMUNE);
      cage.load(plain);
      h.assertTrue(
          !cage.saveWithoutMetadata()
              .getCompound("SpawnData")
              .getCompound("entity")
              .getBoolean(IMMUNE),
          "untagged spawner changed");
    }
    h.succeed();
  }

  @GameTest(template = "test_cell", timeoutTicks = 400)
  public static void sustainedImmunity(GameTestHelper h) {
    var l = h.getLevel();
    Mob[] pair = new Mob[2];
    for (int i = 0; i < pair.length; i++) {
      var g = LIVE[i];
      var n = Halls.spawnData(g).getCompound("SpawnData").getCompound("entity");
      n.remove(IMMUNE);
      Mob m = (Mob) EntityType.loadEntityRecursive(n, l, e -> e);
      pair[i] = m;
      m.moveTo(h.absolutePos(new BlockPos(2 + 3 * i, 3, 3)), 0, 0);
      m.setPersistenceRequired();
      m.setNoGravity(true);
      m.setInvulnerable(true);
      m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
          .setBaseValue(0);
      h.assertTrue(l.addFreshEntity(m) && immune(m), "old cage spawn");
      removeImmunity(m);
    }
    h.runAfterDelay(
        12,
        () -> {
          for (Mob m : pair) {
            h.assertTrue(immune(m), "immunity not restored by tick " + m.getType());
            removeImmunity(m);
          }
        });
    h.runAfterDelay(
        330,
        () -> {
          for (int i = 0; i < pair.length; i++) {
            Mob m = pair[i];
            h.assertTrue(
                m.isAlive() && m.tickCount > 300 && Guard.of(m) == LIVE[i] && immune(m),
                "guard after 330 ticks " + LIVE[i] + " age=" + m.tickCount);
            h.assertTrue(
                m.saveWithoutId(new CompoundTag()).getInt("TimeInOverworld") == 0,
                "timer not reset");
            m.discard();
          }
          h.succeed();
        });
  }
}
