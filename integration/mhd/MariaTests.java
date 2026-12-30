package mhd;

import static mhd.NunMariaEntity.Clock.*;
import static net.minecraft.world.effect.MobEffects.*;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class MariaTests {
  @GameTest(template = "test_cell")
  public static void mariaEggName(GameTestHelper h) {
    var level = h.getLevel();
    var player = h.makeMockSurvivalPlayer();
    var egg = Rewards.GIFTS.get("nun_maria_egg").get();
    var label = egg.getHoverName();
    h.assertTrue(label.equals(Component.translatable("item.more_hard_dungeons.nun_maria_egg")),
        "egg item lost its name");
    var base = h.absolutePos(new BlockPos(3, 1, 3)).atY(283);
    var original = level.getBlockState(base);
    level.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
    try {
      player.setItemInHand(InteractionHand.MAIN_HAND, egg.copy());
      var hit = new BlockHitResult(Vec3.atBottomCenterOf(base.above()), Direction.UP, base, false);
      player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
      var bosses = level.getEntitiesOfClass(NunMariaEntity.class, new AABB(base).inflate(3));
      h.assertTrue(bosses.size() == 1, "Maria did not spawn from the egg");
      var maria = bosses.get(0);
      var normal = create(h, 283);
      maria.updateBar();
      h.assertTrue(!maria.hasCustomName() && maria.getName().equals(normal.getName()),
          "egg label became an entity name");
      h.assertTrue(maria.bar.getName().getString().equals(normal.bar.getName().getString()),
          "different normal boss bars");
      var old = maria.saveWithoutId(new CompoundTag());
      old.putString("CustomName", Component.Serializer.toJson(label));
      old.putInt("PotionCount", 9);
      maria.discard();
      var restored = create(h, 283);
      restored.load(old);
      normal.set(POTIONS, 9);
      normal.updateBar();
      h.assertTrue(!restored.hasCustomName() && restored.potions() == 9
          && restored.bar.getName().getString().equals(normal.bar.getName().getString()),
          "legacy egg name in phase two");
      var custom = Component.literal("Maria II");
      restored.setCustomName(custom);
      var renamed = create(h, 283);
      renamed.load(restored.saveWithoutId(new CompoundTag()));
      h.assertTrue(custom.equals(renamed.getCustomName()), "player name lost");
    } finally {
      level.setBlockAndUpdate(base, original);
    }
    h.succeed();
  }

  static NunMariaEntity create(GameTestHelper h, int y) {
    var m = Main.MARIA.get().create(h.getLevel());
    m.moveTo(h.absolutePos(new BlockPos(3, 1, 3)).atY(y), 0, 0);
    return m;
  }

  static Mob dummy(NunMariaEntity m, EntityType<? extends Mob> type, int d) {
    var t = type.create(m.level());
    t.moveTo(m.position().add(d, 0, 0));
    t.setNoAi(true);
    t.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
    t.setHealth(100);
    m.level().addFreshEntity(t);
    return t;
  }

  @GameTest(template = "test_cell")
  public static void mariaDefense(GameTestHelper h) {
    var l = h.getLevel();
    var m = create(h, 210);
    var a = dummy(m, EntityType.HUSK, 1);
    h.assertTrue(
        m.potions() == 100
            && m.getHealth() == 1000
            && m.getArmorValue() == 20
            && m.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 20,
        "attributes");
    m.hurt(m.damageSources().mobAttack(a), 8000);
    h.assertTrue(
        m.getHealth() >= 950 && m.getHealth() < 1000 && m.getTarget() == a, "cap / retaliation");
    m.set(POTIONS, 11);
    m.setHealth(300);
    for (int i = 0; i < 12; i++) m.brain(l, a);
    h.assertTrue(m.isDrinkingPotion() && !m.hurt(m.damageSources().magic(), 400), "invincible");
    var copy = create(h, 210);
    copy.load(m.saveWithoutId(new CompoundTag()));
    h.assertTrue(copy.get(DRINK) == 23 && copy.potions() == 11, "saved drink");
    for (int i = 0; i < 23; i++) copy.brain(l, a);
    h.assertTrue(
        copy.getHealth() == 1000
            && copy.potions() == 10
            && copy.isNoMercyMode()
            && copy.announced
            && copy.bar.getColor() == net.minecraft.world.BossEvent.BossBarColor.RED,
        "rage");
    var r = copy.getEffect(DAMAGE_RESISTANCE);
    h.assertTrue(r.getAmplifier() == 3 && r.getDuration() == 3600, "resistance");
    copy.absence(true);
    copy.setHealth(450);
    for (int i = 0; i < 99; i++) copy.absence(false);
    h.assertTrue(copy.getHealth() == 450, "early reset");
    for (int i = 0; i < 201; i++) copy.absence(false);
    h.assertTrue(
        copy.getHealth() == 1000 && copy.potions() == 13 && !copy.isNoMercyMode() && copy.announced,
        "only one reset");
    copy.set(POTIONS, 0);
    copy.setHealth(250);
    copy.brain(l, null);
    h.assertFalse(copy.isDrinkingPotion(), "empty");
    a.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void mariaBell(GameTestHelper h) {
    var l = h.getLevel();
    var at = h.absolutePos(new BlockPos(3, 1, 3)).atY(246);
    var s = Main.BELL.get().defaultBlockState();
    l.setBlockAndUpdate(at, s);
    var p = h.makeMockSurvivalPlayer();
    var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
    for (int i = 0; i < 2; i++) s.use(l, p, InteractionHand.MAIN_HAND, hit);
    s.attack(l, at, p);
    for (int i = 0; i < 2; i++) {
      l.setBlockAndUpdate(at.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
      l.setBlockAndUpdate(at.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
      l.removeBlock(at.east(), false);
      l.removeBlock(at.west(), false);
    }
    var list = l.getEntitiesOfClass(NunMariaEntity.class, new AABB(at).inflate(3));
    h.assertTrue(list.size() == 5, "bell count " + list.size());
    list.forEach(Entity::discard);
    l.destroyBlock(at, true);
    h.assertTrue(
        l.getEntitiesOfClass(
                    ItemEntity.class,
                    new AABB(at).inflate(1),
                    e -> e.getItem().is(Main.BELL.get().asItem()))
                .size()
            == 1,
        "bell drop");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void mariaWaves(GameTestHelper h) {
    var l = h.getLevel();
    var m = create(h, 231);
    var t = dummy(m, EntityType.HUSK, 2);
    for (int n : new int[] {15, 50}) {
      m.set(POTIONS, n == 15 ? 100 : 10);
      m.summon(l, t);
      var allies =
          l.getEntitiesOfClass(
              Mob.class,
              m.getBoundingBox().inflate(12),
              v ->
                  v.getPersistentData().hasUUID(MariaMinionHandler.OWNER)
                      && v.getPersistentData()
                          .getUUID(MariaMinionHandler.OWNER)
                          .equals(m.getUUID()));
      h.assertTrue(allies.size() == n, "wave " + allies.size());
      for (var g : Guard.BY_KIND.get(Kind.CATHEDRAL_OF_MERCY))
        h.assertTrue(
            allies.stream().filter(a -> Guard.of(a) == g).count() == n / 5, "species " + g);
      for (var a : allies) {
        h.assertTrue(
            a.getEffect(DAMAGE_BOOST).getAmplifier() == 4 && a.getTarget() == t, "direct target");
        a.setTarget(m);
        h.assertTrue(a.getTarget() != m, "ally");
        a.removeAllEffects();
        Guard.of(a).maintain(a, false);
        h.assertTrue(a.hasEffect(DAMAGE_BOOST), "restore");
        a.discard();
      }
    }
    t.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void mariaMixture(GameTestHelper h) {
    var l = h.getLevel();
    var m = create(h, 260);
    l.addFreshEntity(m);
    var a = dummy(m, EntityType.HUSK, 1);
    var b = dummy(m, EntityType.COW, -1);
    var c = Guard.MARIA_COW.make(l, m.blockPosition(), false);
    l.addFreshEntity(c);
    var mix = Main.MIX.get().create(l);
    mix.launch(m, b);
    l.addFreshEntity(mix);
    mix.onHit(new EntityHitResult(b));
    for (var e : List.of(a, b)) {
      h.assertTrue(e.getHealth() == 76, "instant " + e.getHealth());
      h.assertTrue(
          e.getEffect(WEAKNESS).getAmplifier() == 1
              && e.getEffect(MOVEMENT_SLOWDOWN).getAmplifier() == 2,
          "common");
      h.assertTrue(e.getEffect(e == a ? WITHER : POISON).getAmplifier() == 2, "split");
    }
    for (var e : List.of(m, c)) {
      h.assertTrue(
          e.getHealth() == e.getMaxHealth() && !e.hasEffect(WEAKNESS) && !e.hasEffect(POISON),
          "ally splash");
    }
    h.assertTrue(
        !c.hurt(m.damageSources().mobAttack(m), 100)
            && !m.hurt(m.damageSources().mobAttack(c), 100),
        "friendly fire");
    for (var e : List.of(a, b, c, m)) e.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void mariaPursuit(GameTestHelper h) {
    var l = h.getLevel();
    var m = create(h, 240);
    var t = dummy(m, EntityType.HUSK, 26);
    var origin = m.position();
    var dest = m.blockPosition().east(10).below();
    l.setBlockAndUpdate(dest, Blocks.STONE.defaultBlockState());
    m.start(SUMMON_CD);
    m.brain(l, t);
    h.assertTrue(
        m.distanceToSqr(origin) == 100 && m.get(TELEPORT_CD) == 100, "step " + m.position());
    h.assertTrue(m.get(THROW_CD) >= 40 && m.get(THROW_CD) <= 50, "normal throw");
    m.set(POTIONS, 10);
    m.set(THROW_CD, 1);
    for (int i = 0; i < 30; i++) m.brain(l, t);
    var mix = l.getEntitiesOfClass(MariaMixedPotionEntity.class, m.getBoundingBox().inflate(2));
    h.assertTrue(mix.size() == 3 && m.get(TELEPORT_CD) == 70, "rate " + mix.size());
    mix.forEach(Entity::discard);
    l.removeBlock(dest, false);
    t.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void mariaRewards(GameTestHelper h) {
    var m = create(h, 227);
    var l = h.getLevel();
    l.addFreshEntity(m);
    m.hurt(m.damageSources().genericKill(), Float.MAX_VALUE);
    int crosses = 0, bottles = 0;
    for (var e : l.getEntitiesOfClass(ItemEntity.class, m.getBoundingBox().inflate(3))) {
      if (e.getItem().is(Main.CROSS.get())) crosses += e.getItem().getCount();
      if (e.getItem().is(Main.FULL_HEAL.get())) bottles += e.getItem().getCount();
      e.discard();
    }
    h.assertTrue(crosses == 1 && bottles == 200, "loot " + crosses + " " + bottles);
    var p = h.makeMockSurvivalPlayer();
    p.setHealth(2);
    p.getInventory().items.set(0, new ItemStack(Main.CROSS.get(), 2));
    p.getInventory().items.set(20, new ItemStack(Main.CROSS.get()));
    p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Main.CROSS.get()));
    MariaFullHealPotionItem.applyCross(p);
    h.assertTrue(
        p.getHealth() == 14 && p.getEffect(DAMAGE_RESISTANCE).getAmplifier() == 3,
        "cross " + p.getHealth());
    var stack = new ItemStack(Main.FULL_HEAL.get(), 64);
    stack.finishUsingItem(l, p);
    h.assertTrue(
        stack.getCount() == 63
            && stack.getMaxStackSize() == 64
            && p.getHealth() == 20
            && p.getEffect(DAMAGE_RESISTANCE).getDuration() == 3600,
        "bottle");
    m.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void geckoMaria(GameTestHelper h) throws Exception {
    var gson = software.bernie.geckolib.util.JsonUtil.GEO_GSON;
    var base = java.nio.file.Path.of("../src/main/resources/assets/more_hard_dungeons");
    var geo =
        gson.fromJson(
            java.nio.file.Files.readString(base.resolve("geo/nun_maria.geo.json")),
            software.bernie.geckolib.loading.json.raw.Model.class);
    var clips =
        gson.fromJson(
            com.google.gson.JsonParser.parseString(
                    java.nio.file.Files.readString(
                        base.resolve("animations/nun_maria.animation.json")))
                .getAsJsonObject()
                .get("animations"),
            software.bernie.geckolib.loading.object.BakedAnimations.class);
    h.assertTrue(
        geo.minecraftGeometry()[0].bones().length == 88 && clips.animations().size() == 31,
        "model or clip count");
    for (String n :
        List.of(
            "idle",
            "walk",
            "summon_cast",
            "throw_potion",
            "drink_potion",
            "phase_no_mercy",
            "teleport",
            "death",
            "face_fallen",
            "aura_on",
            "aura_off",
            "face_default_blink")) h.assertTrue(clips.getAnimation(n) != null, "missing " + n);
    h.succeed();
  }

  @GameTest(template = "test_cell", timeoutTicks = 180)
  public static void mariaMelee(GameTestHelper h) {
    var m = create(h, 274);
    var l = h.getLevel();
    var p = m.blockPosition();
    for (int x = -3; x <= 8; x++)
      for (int z = -3; z <= 15; z++)
        l.setBlockAndUpdate(p.offset(x, -1, z), Blocks.STONE.defaultBlockState());
    var enemies = new LinkedHashMap<Guard, Mob>();
    var attackers = new ArrayList<Mob>();
    int z = 0;
    for (var g : Guard.BY_KIND.get(Kind.CATHEDRAL_OF_MERCY)) {
      var v = dummy(m, EntityType.COW, 4);
      v.moveTo(p.offset(4, 0, z), 0, 0);
      var a = g.make(l, p.offset(0, 0, z), true);
      a.setTarget(v);
      l.addFreshEntity(a);
      attackers.add(a);
      enemies.put(g, v);
      z += 3;
    }
    h.runAfterDelay(
        95,
        () -> {
          String result =
              enemies.entrySet().stream()
                  .map(e -> e.getKey() + "=" + e.getValue().getHealth())
                  .toList()
                  .toString();
          System.out.println("MARIA_MELEE " + result);
          boolean pass = enemies.values().stream().allMatch(e -> e.getHealth() <= 81);
          attackers.forEach(Entity::discard);
          enemies.values().forEach(Entity::discard);
          for (int x = -3; x <= 8; x++)
            for (int i = -3; i <= 15; i++) l.removeBlock(p.offset(x, -1, i), false);
          h.assertTrue(pass, "melee " + result);
          h.succeed();
        });
  }

  @GameTest(template = "test_cell")
  public static void mariaFlight(GameTestHelper h) {
    var m = create(h, 291);
    var l = h.getLevel();
    var p = m.blockPosition();
    var v = dummy(m, EntityType.COW, 10);
    var a = Guard.MARIA_COW.make(l, p.east(8), true);
    a.setNoAi(true);
    l.addFreshEntity(a);
    var mix = Main.MIX.get().create(l);
    mix.launch(m, v);
    l.addFreshEntity(mix);
    for (int i = 0; i < 12 && !mix.isRemoved(); i++) mix.tick();
    h.assertTrue(
        mix.isRemoved()
            && v.getHealth() == 76
            && v.hasEffect(POISON)
            && !a.hasEffect(WEAKNESS)
            && a.getHealth() == a.getMaxHealth(),
        "flight " + mix.position() + " hp " + v.getHealth());
    a.discard();
    v.discard();
    mix.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void mariaVsBoss(GameTestHelper h) {
    var l = h.getLevel();
    var m = create(h, 282);
    var a = Main.ALICE.get().create(l);
    var k = Main.KING.get().create(l);
    a.moveTo(m.position().add(2, 0, 0));
    k.moveTo(m.position().add(-2, 0, 0));
    a.applyHolyTrueDamage(m, true);
    h.assertTrue(m.getTarget() == a && m.getHealth() >= 950 && m.getHealth() < 1000, "alice aggro");
    float before = m.getHealth();
    k.applyMuscleTrueDamage(m, 0, 0, 0);
    System.out.println(
        "MARIA_VS_BOSSES hp="
            + before
            + " -> "
            + m.getHealth()
            + " retaliation="
            + (m.getTarget() == k));
    h.assertTrue(m.getTarget() == k, "king aggro");
    h.assertTrue(m.getHealth() >= before - 50 && m.getHealth() < before, "king damage");
    m.setHealth(300);
    m.tryDrink();
    a.applyHolyTrueDamage(m, true);
    k.applyMuscleTrueDamage(m, 0, 0, 0);
    h.assertTrue(m.getHealth() == 300, "invulnerability");
    h.succeed();
  }

  static List<Mob> flock(NunMariaEntity m) {
    return m.level()
        .getEntitiesOfClass(
            Mob.class,
            m.getBoundingBox().inflate(96),
            v ->
                v.isAlive()
                    && v.getPersistentData().hasUUID(MariaMinionHandler.OWNER)
                    && v.getPersistentData().getUUID(MariaMinionHandler.OWNER).equals(m.getUUID()));
  }

  static void checkCap(GameTestHelper h, NunMariaEntity m, int n) {
    var animals = flock(m);
    h.assertTrue(animals.size() == n, "expected " + n + " got " + animals.size());
    for (var g : Guard.BY_KIND.get(Kind.CATHEDRAL_OF_MERCY)) {
      h.assertTrue(animals.stream().filter(a -> Guard.of(a) == g).count() == n / 5, "species " + g);
    }
  }

  @GameTest(template = "test_cell")
  public static void mariaCap(GameTestHelper h) {
    var l = h.getLevel();
    var m = create(h, 302);
    var t = dummy(m, EntityType.HUSK, 2);
    var second = create(h, 302);
    var guard = Guard.MARIA_PIG.make(l, m.blockPosition(), true);
    l.addFreshEntity(guard);
    try {
      m.summon(l, t);
      second.summon(l, t);
      checkCap(h, m, 15);
      checkCap(h, second, 15);
      h.assertFalse(m.summon(l, t), "full flock must skip");
      var survivors = flock(m);
      var cow =
          survivors.stream().filter(e -> Guard.of(e) == Guard.MARIA_COW).findFirst().orElseThrow();
      cow.kill();
      var sheep =
          survivors.stream()
              .filter(e -> Guard.of(e) == Guard.MARIA_SHEEP)
              .findFirst()
              .orElseThrow();
      sheep.discard();
      h.assertTrue(m.summon(l, t), "replacement");
      checkCap(h, m, 15);
      h.assertTrue(
          flock(m).stream().filter(survivors::contains).count() == 13, "only losses replaced");
      m.set(POTIONS, 10);
      m.summon(l, t);
      m.summon(l, t);
      checkCap(h, m, 50);
      checkCap(h, second, 15);
      var animals = flock(m);
      animals.get(0).discard();
      m.summon(l, t);
      checkCap(h, m, 50);
      h.assertTrue(flock(m).stream().filter(animals::contains).count() == 49, "rage replacement");
      m.absence(true);
      for (int i = 0; i < 100; i++) m.absence(false);
      checkCap(h, m, 15);
      checkCap(h, second, 15);
      h.assertTrue(guard.isAlive(), "ownerless guard should remain");
      System.out.println("MARIA_CAP 15 + 15, replaced 2, rage 50, replaced 1, reset 15");
    } finally {
      flock(m).forEach(Entity::discard);
      flock(second).forEach(Entity::discard);
      guard.discard();
      t.discard();
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void mariaRoster(GameTestHelper h) {
    var l = h.getLevel();
    var m = create(h, 309);
    var t = dummy(m, EntityType.HUSK, 2);
    m.summon(l, t);
    var away = flock(m).get(0);
    var nbt = away.saveWithoutId(new CompoundTag());
    away.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
    var data = MariaFlock.load(MariaFlock.get(l).save(new CompoundTag()));
    h.assertTrue(data.missing(l, m).isEmpty() && !m.summon(l, t), "unloaded animals retain slots");
    var reloaded = Guard.of(away).type.create(l);
    reloaded.load(nbt);
    h.assertTrue(l.addFreshEntity(reloaded), "reload");
    checkCap(h, m, 15);
    var extra = Guard.MARIA_RABBIT.make(l, m.blockPosition(), false);
    extra.getPersistentData().putUUID(MariaMinionHandler.OWNER, m.getUUID());
    h.assertFalse(l.addFreshEntity(extra), "old extra rejected");
    flock(m).forEach(Entity::discard);
    t.discard();
    h.succeed();
  }
}
