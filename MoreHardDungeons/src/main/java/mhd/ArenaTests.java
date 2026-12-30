package mhd;

import static mhd.MuscleKingEntity.Move.*;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class ArenaTests {
  static MuscleKingEntity king(GameTestHelper h, int dx) {
    var k = Main.KING.get().create(h.getLevel());
    k.moveTo(h.absolutePos(new BlockPos(3 + dx, 2, 3)).atY(240), 0, 0);
    return k;
  }

  @GameTest(template = "test_cell")
  public static void attackInterval(GameTestHelper h) {
    var a = king(h, 0);
    var target = king(h, 2);
    a.begin(STRAIGHT);
    for (int i = 0; i < STRAIGHT.length; i++) a.brain(target);
    int delay = a.recovery;
    h.assertTrue(a.move() == NONE && delay >= 60 && delay <= 100, "3-5 seconds after attack");
    for (int i = 0; i < 25; i++) a.brain(target);
    var loaded = king(h, 0);
    loaded.load(a.saveWithoutId(new CompoundTag()));
    h.assertTrue(loaded.recovery == delay - 25, "saved recovery");
    for (int i = 25; i < delay - 1; i++) {
      loaded.brain(target);
      h.assertTrue(loaded.move() == NONE, "early melee " + i);
    }
    loaded.brain(target);
    h.assertTrue(loaded.move() != NONE, "melee did not resume");
    // The last frame of a combo is the start of recovery.
    a = king(h, 0);
    a.begin(POSE);
    for (int i = 0; i < 140; i++) a.brain(target);
    h.assertTrue(a.move() == NONE && a.recovery >= 60 && a.recovery <= 100, "sonic recovery");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void pursuitInterval(GameTestHelper h) {
    for (int delay : new int[] {60, 100}) {
      var a = king(h, 0);
      var target = king(h, 21);
      a.begin(STRAIGHT);
      for (int i = 0; i < STRAIGHT.length; i++) a.brain(target);
      h.assertTrue(
          a.move() == NONE && a.getEntityData().get(MuscleKingEntity.TELEPORT) == 0,
          "teleport interrupted move");
      a.recovery = delay;
      for (int i = 1; i < delay; i++) {
        a.brain(target);
        h.assertTrue(a.move() == NONE && a.distanceTo(target) == 21, "early teleport " + i);
      }
      a.brain(target);
      h.assertTrue(
          a.move() == DROP && a.distanceTo(target) == 6, "teleport must resume at " + delay);
      for (int i = 0; i < DROP.length; i++) a.brain(target);
      h.assertTrue(a.move() == NONE && a.recovery >= 60 && a.recovery <= 100, "drop recovery");
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void interruptedInterval(GameTestHelper h) {
    var a = king(h, 0);
    var b = king(h, 2);
    a.begin(CLAP);
    for (int i = 0; i < 13; i++) a.brain(b);
    a.setHealth(500);
    a.brain(b);
    h.assertTrue(
        a.isDrinkingProtein() && a.recovery >= 60 && a.recovery <= 100, "interrupted attack");
    int delay = a.recovery;
    for (int i = 1; i < 40; i++) a.brain(b);
    h.assertTrue(
        !a.isDrinkingProtein() && a.getHealth() == 1000 && a.recovery == delay - 39,
        "drink shortened interval");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void duel(GameTestHelper h) {
    var l = h.getLevel();
    var a = king(h, 0);
    var b = king(h, 3);
    l.addFreshEntity(a);
    l.addFreshEntity(b);
    var guard = Guard.ARENA_IRON_GOLEM.make(l, a.blockPosition().north(3), true);
    l.addFreshEntity(guard);
    h.assertTrue(
        a.getTarget() == null && b.getTarget() == null && !a.isAlliedTo(b), "neutral kings");
    h.assertTrue(
        a.getMaxHealth() == 1000
            && a.getArmorValue() == 30
            && a.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 20,
        "stats");
    a.face(b);
    a.begin(STRAIGHT);
    for (int i = 0; i < 10; i++) a.advance(b);
    h.assertTrue(
        b.getTarget() == a && b.getHealth() == 950, "retaliation and cap " + b.getHealth());
    h.assertTrue(
        b.hurt(a.damageSources().mobAttack(a), 1000) && b.getTarget() == a && b.getHealth() >= 900,
        "melee");
    b.face(a);
    b.begin(UPPERCUT);
    for (int i = 0; i < 13; i++) b.advance(a);
    h.assertTrue(a.getHealth() == 950 && a.getTarget() == b, "counter");
    var floor = a.blockPosition().below();
    l.setBlockAndUpdate(floor, Blocks.GLASS.defaultBlockState());
    a.blast();
    h.assertTrue(
        l.getBlockState(floor).is(Blocks.GLASS)
            && b.getHealth() >= 850
            && b.getHealth() < 900
            && guard.getHealth() == 100,
        "blast and allies " + b.getHealth());
    guard.setTarget(a);
    a.setTarget(guard);
    h.assertTrue(
        guard.getTarget() != a && a.getTarget() != guard && a.isAlliedTo(guard), "guard ally");
    a.applyMuscleTrueDamage(guard, 15, 1, 1);
    h.assertTrue(guard.getHealth() == 100, "guard damage");
    guard.setHealth(50);
    guard.removeAllEffects();
    Guard.ARENA_IRON_GOLEM.maintain(guard, true);
    h.assertTrue(
        guard.getHealth() == 53 && guard.getEffect(MobEffects.DAMAGE_BOOST).getAmplifier() == 6,
        "golem");
    b.setHealth(540);
    a.applyMuscleTrueDamage(b, 0, 2, 1);
    h.assertTrue(b.getHealth() == 490 && b.isDrinkingProtein(), "drink threshold");
    a.applyMuscleTrueDamage(b, 0, 2, 1);
    h.assertTrue(
        b.getHealth() == 490 && b.getDeltaMovement().lengthSqr() < .001,
        "drink immunity and knockback resistance");
    a.discard();
    b.discard();
    guard.discard();
    l.removeBlock(floor, false);
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void rushWarning(GameTestHelper h) {
    var l = h.getLevel();
    var a = king(h, 0);
    var b = king(h, 3);
    l.addFreshEntity(b);
    a.face(b);
    a.begin(RUSH);
    for (int i = 0; i < 46; i++) a.brain(b);
    var copy = king(h, 0);
    copy.load(a.saveWithoutId(new CompoundTag()));
    h.assertTrue(copy.move() == WINDUP && copy.frame() == 46, "load windup");
    for (int i = 46; i < 99; i++) copy.brain(b);
    h.assertTrue(
        b.getTarget() == null && b.getHealth() == 1000 && copy.move() == WINDUP, "no early aggro");
    for (int i = 0; i < 100; i++) {
      copy.brain(b);
      h.assertTrue(
          copy.move() == RUSH && b.getHealth() == 1000 - 50 * (1 + i / 10),
          "rush tick " + i + " hp " + b.getHealth());
    }
    copy.brain(b);
    h.assertTrue(copy.move() == NONE && b.isDrinkingProtein() && b.getTarget() == copy, "finish");
    h.assertTrue(copy.recovery >= 60 && copy.recovery <= 100, "rush recovery");
    b.discard();
    var escape = king(h, 3);
    l.addFreshEntity(escape);
    a.begin(RUSH);
    for (int i = 0; i < 60; i++) a.brain(escape);
    escape.moveTo(a.blockPosition().east(7), 0, 0);
    for (int i = 60; i <= 200; i++) a.brain(escape);
    h.assertTrue(escape.getHealth() == 1000 && escape.getTarget() == null, "out of reach");
    escape.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void royalDefense(GameTestHelper h) {
    var l = h.getLevel();
    var k = king(h, 0);
    var shooter = EntityType.SKELETON.create(l);
    for (int dx : new int[] {2, 15}) {
      shooter.moveTo(k.blockPosition().east(dx), 0, 0);
      var arrow = new Arrow(l, shooter);
      arrow.setPos(k.position().add(.2, 2, 0));
      arrow.setDeltaMovement(-2, 0, 0);
      var event = new ProjectileImpactEvent(arrow, new EntityHitResult(k));
      MinecraftForge.EVENT_BUS.post(event);
      h.assertTrue(
          event.getImpactResult() == ProjectileImpactEvent.ImpactResult.SKIP_ENTITY
              && arrow.getOwner() == k
              && arrow.getDeltaMovement().x > 0
              && Math.abs(arrow.getDeltaMovement().length() - 6) < .001,
          "reflect " + dx);
      h.assertFalse(k.hurt(l.damageSources().arrow(arrow, shooter), 100), "arrow hurt");
    }
    h.assertFalse(k.hurt(l.damageSources().mobAttack(shooter), 20), "ranged");
    h.assertFalse(
        k.isAffectedByPotions() || k.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 6)),
        "potion");
    shooter.moveTo(k.blockPosition().east(), 0, 0);
    k.hurt(l.damageSources().mobAttack(shooter), 10000);
    h.assertTrue(k.getHealth() < 1000 && k.getHealth() >= 950, "hit cap " + k.getHealth());
    k.setHealth(500);
    k.begin(RUSH);
    k.brain(shooter);
    h.assertTrue(
        k.isDrinkingProtein() && !k.hurt(l.damageSources().generic(), 400), "drink immunity");
    var copy = king(h, 1);
    copy.load(k.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.frame() == 1 && copy.isDrinkingProtein() && copy.proteins() == 32, "reload drink");
    for (int i = 1; i < 40; i++) copy.brain(shooter);
    h.assertTrue(
        copy.getHealth() == 1000 && copy.proteins() == 31 && !copy.isDrinkingProtein(), "drink");
    copy.getEntityData().set(MuscleKingEntity.PROTEIN, 12);
    copy.setHealth(601);
    for (int i = 0; i < 300; i++) copy.brain(null);
    h.assertTrue(copy.getHealth() == 1000 && copy.proteins() == 15, "reset once");
    shooter.moveTo(copy.blockPosition().east(21), 0, 0);
    copy.brain(shooter);
    h.assertTrue(
        copy.move() == DROP
            && copy.getEntityData().get(MuscleKingEntity.TELEPORT) == 100
            && copy.getY() == shooter.getY() + 6,
        "drop "
            + copy.move()
            + " "
            + copy.position()
            + " "
            + shooter.position()
            + " "
            + copy.getEntityData().get(MuscleKingEntity.TELEPORT));
    h.succeed();
  }

  @GameTest(template = "test_cell", timeoutTicks = 180)
  public static void duelAI(GameTestHelper h) {
    var l = h.getLevel();
    var a = king(h, 0);
    var b = king(h, 3);
    var floor = a.blockPosition().above(48);
    BlockPos.betweenClosed(floor.offset(-4, 0, -4), floor.offset(7, 0, 4))
        .forEach(p -> l.setBlockAndUpdate(p, Blocks.OBSIDIAN.defaultBlockState()));
    a.moveTo(floor.above(), 0, 0);
    b.moveTo(floor.above().east(3), 0, 0);
    l.addFreshEntity(a);
    l.addFreshEntity(b);
    h.runAtTickTime(
        8,
        () -> {
          h.assertTrue(
              a.getTarget() == null
                  && b.getTarget() == null
                  && a.getHealth() == 1000
                  && b.getHealth() == 1000,
              "peace");
          b.hurt(l.damageSources().mobAttack(a), 40);
          h.assertTrue(b.getTarget() == a, "aggro");
        });
    h.succeedWhen(
        () -> {
          h.assertTrue(
              a.getHealth() < 1000 && a.getTarget() == b,
              "AI counterattack " + a.getHealth() + " " + b.move() + " " + a.tickCount);
          a.discard();
          b.discard();
          BlockPos.betweenClosed(floor.offset(-4, 0, -4), floor.offset(7, 0, 4))
              .forEach(p -> l.removeBlock(p, false));
        });
  }

  @GameTest(template = "test_cell")
  public static void sonicDelayReload(GameTestHelper h) {
    var l = h.getLevel();
    var a = king(h, 0);
    var target = EntityType.IRON_GOLEM.create(l);
    target.moveTo(a.blockPosition().south(4), 0, 0);
    l.addFreshEntity(target);
    a.begin(POSE);
    for (int i = 0; i < 30 + 40 + 17; i++) a.brain(target);
    var loaded = king(h, 0);
    loaded.load(a.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        loaded.frame() == 57 && loaded.attackClip().equals("attack_sonic_charge"),
        "charge restored");
    for (int i = 0; i < 23; i++) loaded.brain(target);
    h.assertTrue(target.getHealth() == 100 && loaded.frame() == 80, "early beam");
    loaded.brain(target);
    h.assertTrue(target.getHealth() == 85, "expected one shot");
    var old = loaded.saveWithoutId(new CompoundTag());
    old.remove("SonicHasChargePhase");
    old.putInt("attackTick", 41);
    var migrated = king(h, 0);
    migrated.load(old);
    h.assertTrue(
        migrated.frame() == 81 && migrated.attackClip().equals("attack_sonic_boom"), "legacy shot");
    for (int i = 0; i < 29; i++) migrated.brain(target);
    h.assertTrue(
        migrated.move() == NONE
            && target.getHealth() == 85
            && migrated.recovery >= 60
            && migrated.recovery <= 100,
        "no second shot");
    target.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void royalStrikes(GameTestHelper h) {
    var l = h.getLevel();
    var a = king(h, 0);
    var victim = EntityType.IRON_GOLEM.create(l);
    victim.moveTo(a.blockPosition().south(3), 0, 0);
    victim.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING, 64));
    victim.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 6000, 49));
    a.face(victim);
    a.begin(CLAP);
    l.addFreshEntity(victim);
    for (int i = 0; i < 13; i++) a.advance(victim);
    h.assertTrue(victim.getHealth() == 93 && victim.getActiveEffects().isEmpty(), "clap");
    a.begin(POSE);
    for (int i = 0; i < 30; i++) a.advance(victim);
    h.assertTrue(a.move() == SONIC && a.frame() == 0, "combo");
    for (int i = 0; i < 40; i++) a.advance(victim);
    h.assertTrue(
        victim.getDeltaMovement().z < 0 && a.attackClip().equals("attack_inhale"), "inhale");
    victim.setDeltaMovement(Vec3.ZERO);
    for (int i = 1; i <= 40; i++) {
      a.brain(victim);
      h.assertTrue(
          a.move() == SONIC
              && a.attackClip().equals("attack_sonic_charge")
              && victim.getDeltaMovement().equals(Vec3.ZERO)
              && victim.getHealth() == 93,
          "charge must not pull or hit at tick " + i);
    }
    a.advance(victim);
    h.assertTrue(
        a.frame() == 81 && a.attackClip().equals("attack_sonic_boom") && victim.getHealth() == 78,
        "15 damage beam " + victim.getHealth());
    a.begin(RUSH);
    for (int i = 0; i < 99; i++) a.advance(victim);
    h.assertTrue(victim.getHealth() == 78 && a.move() == WINDUP, "rush full grace");
    a.advance(victim);
    h.assertTrue(victim.getHealth() == 53 && a.move() == RUSH, "rush first hit");
    for (int i = 0; i < 20; i++) a.advance(victim);
    h.assertTrue(victim.getHealth() == 3, "third punch");
    for (int i = 0; i < 10; i++) a.advance(victim);
    h.assertTrue(
        victim.isDeadOrDying() && victim.getOffhandItem().getCount() == 64, "totem bypass");
    victim.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void altar(GameTestHelper h) {
    var l = h.getLevel();
    var p = h.absolutePos(new BlockPos(3, 2, 3)).atY(200);
    l.setBlockAndUpdate(p, Main.ALTAR.get().defaultBlockState());
    var altar = (MuscleSummonerBlock.Source) l.getBlockEntity(p);
    var red = p.east();
    l.setBlockAndUpdate(red, Blocks.REDSTONE_BLOCK.defaultBlockState());
    var area = new AABB(p).inflate(4, 18, 4);
    h.assertTrue(
        l.getEntitiesOfClass(MuscleKingEntity.class, area).size() == 1
            && altar.cooldownEndTick == l.getGameTime() + 12000,
        "first");
    var loot = net.minecraft.world.level.block.Block.getDrops(l.getBlockState(p), l, p, altar);
    h.assertTrue(
        loot.size() == 1
            && loot.get(0).is(Main.ALTAR.get().asItem())
            && loot.get(0).getTagElement("BlockEntityTag").getLong("CooldownEndTick")
                == altar.cooldownEndTick,
        "pickup");
    var data = altar.saveWithoutMetadata();
    var copy = new MuscleSummonerBlock.Source(p, l.getBlockState(p));
    copy.load(data);
    h.assertTrue(copy.powered && copy.cooldownEndTick == altar.cooldownEndTick, "persist");
    l.removeBlock(red, false);
    l.setBlockAndUpdate(red, Blocks.REDSTONE_BLOCK.defaultBlockState());
    h.assertTrue(l.getEntitiesOfClass(MuscleKingEntity.class, area).size() == 1, "cooldown");
    altar.cooldownEndTick = l.getGameTime();
    altar.power(l, true);
    h.assertTrue(l.getEntitiesOfClass(MuscleKingEntity.class, area).size() == 1, "level retrigger");
    l.removeBlock(red, false);
    l.setBlockAndUpdate(red, Blocks.REDSTONE_BLOCK.defaultBlockState());
    var kings = l.getEntitiesOfClass(MuscleKingEntity.class, area);
    h.assertTrue(
        kings.size() == 2,
        "multiple "
            + kings.size()
            + " "
            + altar.powered
            + " "
            + altar.cooldownEndTick
            + " "
            + l.getGameTime()
            + " "
            + p
            + " "
            + kings.get(0).position());
    kings.forEach(Entity::discard);
    l.removeBlock(red, false);
    l.removeBlock(p, false);
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void prize(GameTestHelper h) {
    var l = h.getLevel();
    var k = king(h, 0);
    l.addFreshEntity(k);
    k.begin(DRINK);
    k.kill();
    h.assertFalse(k.isAlive(), "kill command");
    var boxes =
        l.getEntitiesOfClass(
            ItemEntity.class,
            k.getBoundingBox().inflate(1),
            e -> e.getItem().is(Items.SHULKER_BOX));
    h.assertTrue(boxes.size() >= 20 && boxes.size() <= 25, "boxes " + boxes.size());
    for (var e : boxes) {
      var list = e.getItem().getTagElement("BlockEntityTag").getList("Items", 10);
      h.assertTrue(list.size() == 27, "slots");
      for (int i = 0; i < 27; i++) {
        var t = list.getCompound(i);
        var s = ItemStack.of(t);
        h.assertTrue(
            s.is(Main.PROTEIN.get()) && s.getCount() == 64 && t.getByte("Slot") == i, "slot " + i);
      }
      e.discard();
    }
    var user = h.makeMockSurvivalPlayer();
    var drink = new ItemStack(Main.PROTEIN.get(), 64);
    h.assertTrue(drink.finishUsingItem(l, user).getCount() == 63, "serving");
    for (var effect : List.of(MobEffects.DAMAGE_RESISTANCE, MobEffects.DAMAGE_BOOST))
      h.assertTrue(
          user.getEffect(effect).getAmplifier() == 49
              && user.getEffect(effect).getDuration() == 6000,
          "effect");
    k.discard();
    h.succeed();
  }
}
