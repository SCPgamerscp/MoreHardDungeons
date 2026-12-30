package mhd;

import static mhd.HolyKnightAliceEntity.Action.*;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class AliceTests {
  static HolyKnightAliceEntity create(GameTestHelper h) {
    var a = Main.ALICE.get().create(h.getLevel());
    a.moveTo(h.absolutePos(new BlockPos(3, 2, 3)).atY(215), 0, 0);
    return a;
  }

  static LivingEntity dummy(GameTestHelper h, HolyKnightAliceEntity a, int x, int z) {
    var d = EntityType.HUSK.create(h.getLevel());
    d.setNoAi(true);
    d.moveTo(a.position().add(x, 0, z));
    d.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
    d.setHealth(100);
    h.getLevel().addFreshEntity(d);
    return d;
  }

  @GameTest(template = "test_cell")
  public static void chalice(GameTestHelper h) {
    var l = h.getLevel();
    var spot = h.absolutePos(new BlockPos(3, 1, 3)).atY(219);
    var s = Main.GRAIL_ALTAR.get().defaultBlockState();
    l.setBlockAndUpdate(spot, s);
    var p = h.makeMockSurvivalPlayer();
    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HolyGear.GRAIL.get(), 3));
    var hit = new BlockHitResult(Vec3.atCenterOf(spot), Direction.UP, spot, false);
    l.setBlockAndUpdate(spot.above(2), Blocks.STONE.defaultBlockState());
    s.use(l, p, InteractionHand.MAIN_HAND, hit);
    h.assertTrue(p.getMainHandItem().getCount() == 3, "obstruction");
    l.removeBlock(spot.above(2), false);
    for (int i = 0; i < 2; i++) s.use(l, p, InteractionHand.MAIN_HAND, hit);
    var list = l.getEntitiesOfClass(HolyKnightAliceEntity.class, new AABB(spot).inflate(4));
    h.assertTrue(
        p.getMainHandItem().getCount() == 1 && list.size() == 2, "cost or cooldown " + list.size());
    for (var a : list) a.discard();
    l.removeBlock(spot, false);
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void holyGuards(GameTestHelper h) {
    var a = create(h);
    var l = h.getLevel();
    var p = a.blockPosition();
    var v = Guard.CASTLE_VINDICATOR.make(l, p, true);
    var s = Guard.CASTLE_SKELETON.make(l, p, true);
    h.assertTrue(
        v.getMainHandItem().is(Items.NETHERITE_SWORD)
            && v.getMainHandItem().getEnchantmentLevel(Enchantments.SHARPNESS) == 50,
        "sword");
    h.assertTrue(
        s.getMainHandItem().is(Items.BOW)
            && s.getMainHandItem().getEnchantmentLevel(Enchantments.POWER_ARROWS) == 50,
        "bow");
    for (var m : List.of(v, s)) {
      h.assertTrue(m.getMainHandItem().getTag().getBoolean("Unbreakable"), "breakable");
      m.setTarget(a);
      h.assertTrue(m.getTarget() == null, "target");
      float hp = m.getHealth();
      a.applyHolyTrueDamage(m, true);
      h.assertTrue(m.getHealth() == hp, "friend");
      h.assertFalse(a.hurt(a.damageSources().mobAttack(m), 100), "friendly fire");
    }
    s.setTarget(v);
    h.assertTrue(
        s.getTarget() == null && !v.hurt(v.damageSources().mobAttack(s), 20), "guard ally");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void defense(GameTestHelper h) {
    var a = create(h);
    var d = dummy(h, a, 0, 2);
    h.assertTrue(
        a.getMaxHealth() == 1000
            && a.getArmorValue() == 25
            && a.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 20,
        "stats");
    var src = a.damageSources().mobAttack(d);
    h.assertTrue(
        a.limited(src, 200) == 100
            && a.limited(src, 40) == 40
            && a.limited(a.damageSources().indirectMagic(d, d), 100) == 1,
        "reduction");
    a.begin(PARRY);
    h.assertFalse(a.hurt(src, 200), "parry ignored");
    h.assertTrue(a.action() == COUNTER && d.getHealth() == 80 && a.getHealth() == 1000, "counter");
    a.begin(VICTORY);
    a.invulnerableTime = 0;
    a.hurt(src, 2000);
    h.assertTrue(
        a.getHealth() >= 900 && a.getHealth() < 1000 && a.action() == VICTORY, "charge vulnerable");
    a.setHealth(289);
    for (int i = 0; i < 199; i++) a.brain(d);
    h.assertTrue(a.frame() == 199 && a.action() == VICTORY, "interrupted charge");
    a.brain(d);
    h.assertTrue(a.isDrinkingPotion() && !a.hurt(src, 150), "invulnerability");
    for (int i = 0; i < 20; i++) a.brain(d);
    var copy = create(h);
    copy.load(a.saveWithoutId(new CompoundTag()));
    for (int i = 0; i < 15; i++) copy.brain(d);
    h.assertTrue(
        copy.getHealth() == 1000
            && copy.potions() == 63
            && copy.action() == VICTORY
            && copy.frame() == 200,
        "heal reload");
    copy.brain(d);
    h.assertTrue(d.getHealth() == 60, "resumed beam");
    copy.absence(true);
    copy.getEntityData().set(HolyKnightAliceEntity.POTIONS, 30);
    copy.setHealth(500);
    for (int i = 0; i < 99; i++) copy.absence(false);
    h.assertTrue(copy.getHealth() == 500, "early reset");
    for (int i = 0; i < 210; i++) copy.absence(false);
    h.assertTrue(copy.potions() == 32 && copy.getHealth() == 1000, "one reset");
    d.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void tempest(GameTestHelper h) {
    var a = create(h);
    var target = dummy(h, a, 0, 5);
    a.begin(TEMPEST);
    for (int i = 0; i < 70; i++) a.brain(target);
    target.moveTo(a.position().add(-4, 0, 0));
    var second = dummy(h, a, 0, 4);
    for (int i = 0; i < 30; i++) a.brain(target);
    h.assertTrue(second.getHealth() == 100, "early hit");
    for (int i = 0; i < 5; i++) a.brain(target);
    h.assertTrue(
        second.getHealth() == 60 && target.getHealth() == 100, "locked sector and rapid hit");
    target.discard();
    second.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void ultimate(GameTestHelper h) {
    var a = create(h);
    var d = dummy(h, a, 0, 6);
    d.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING, 64));
    d.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 500, 49));
    a.begin(VICTORY);
    for (int i = 0; i < 200; i++) a.brain(d);
    h.assertTrue(d.getHealth() == 100, "early damage");
    for (int i = 1; i <= 5; i++) {
      a.brain(d);
      h.assertTrue(d.getHealth() == 100 - i * 20, "beam tick " + i);
    }
    h.assertTrue(!d.isAlive() && d.getOffhandItem().getCount() == 64, "totem bypass");
    d.discard();
    for (int i = 5; i < 200; i++) a.brain(null);
    h.assertTrue(a.action() == NONE, "fire duration");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void aliceLoot(GameTestHelper h) {
    var a = create(h);
    var l = h.getLevel();
    l.addFreshEntity(a);
    a.begin(DRINK);
    a.kill();
    var drops = l.getEntitiesOfClass(ItemEntity.class, a.getBoundingBox().inflate(1));
    var p = h.makeMockSurvivalPlayer();
    int cakes = 0, gear = 0;
    for (var e : drops) {
      var s = e.getItem();
      if (s.is(HolyGear.CAKE.get())) cakes += s.getCount();
      else {
        h.assertTrue(s.getTag().getBoolean("Unbreakable") && !s.isDamageableItem(), "durability");
        var slot =
            s.getItem() instanceof ArmorItem ai ? ai.getEquipmentSlot() : EquipmentSlot.MAINHAND;
        p.setItemSlot(slot, s.copy());
        p.getAttributes().addTransientAttributeModifiers(s.getAttributeModifiers(slot));
        gear++;
      }
      e.discard();
    }
    h.assertTrue(cakes == 320 && gear == 5, "loot " + cakes + " / " + gear);
    h.assertTrue(
        p.getArmorValue() == 80 && p.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 80,
        "armor " + p.getArmorValue() + " / " + p.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
    h.assertTrue(
        p.getAttributeValue(Attributes.ATTACK_DAMAGE) == 60,
        "attack " + p.getAttributeValue(Attributes.ATTACK_DAMAGE));
    var stack = new ItemStack(HolyGear.CAKE.get(), 64);
    stack.finishUsingItem(l, p);
    h.assertTrue(
        stack.getCount() == 63
            && p.getEffect(MobEffects.REGENERATION).getAmplifier() == 9
            && p.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() == 3
            && p.getEffect(MobEffects.REGENERATION).getDuration() == 6000,
        "cake");
    HolyGear.armor(
        new net.minecraftforge.event.TickEvent.PlayerTickEvent(
            net.minecraftforge.event.TickEvent.Phase.END, p));
    h.assertTrue(p.getEffect(MobEffects.DAMAGE_BOOST).getAmplifier() == 9, "set bonus");
    a.discard();
    h.succeed();
  }

  static void flights(GameTestHelper h) {
    var l = h.getLevel();
    var list = LightArts.flights.get(l);
    if (list != null) list.removeIf(b -> b.step(l));
  }

  @GameTest(template = "test_cell")
  public static void swordTechniques(GameTestHelper h) {
    for (var m : List.of(SLASH, IAI, WAVE, CROSS, THRUST, RAIN, RAY, RING, FALL)) {
      var a = create(h);
      int range = m == SLASH ? 3 : 8;
      var d = dummy(h, a, 0, range);
      a.begin(m);
      for (int i = 0; i < m.duration + 13; i++) {
        if (d.invulnerableTime > 0) d.invulnerableTime--;
        if (i < m.duration) a.brain(d);
        flights(h);
      }
      h.assertTrue(
          a.action() == NONE && d.getHealth() <= 80, "missed " + m + " hp=" + d.getHealth());
      if (m == SLASH || m == CROSS)
        h.assertTrue(d.getHealth() == 60, "second strike " + m + " hp=" + d.getHealth());
      if (m == THRUST) h.assertTrue(a.distanceTo(d) < 2, "lunge");
      d.discard();
      a.discard();
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void pursuit(GameTestHelper h) {
    var a = create(h);
    var d = dummy(h, a, 0, 16);
    var l = h.getLevel();
    var landing = d.blockPosition().offset(0, -1, -2);
    l.setBlockAndUpdate(landing, Blocks.QUARTZ_BLOCK.defaultBlockState());
    a.brain(d);
    h.assertTrue(
        a.action() == BLINK
            && a.distanceTo(d) < 3
            && a.getEntityData().get(HolyKnightAliceEntity.BLINK_CD) == 80,
        "blink");
    for (int i = 0; i < 6; i++) a.brain(d);
    h.assertTrue(a.action() == SLASH, "follow up");
    l.removeBlock(landing, false);
    d.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void playerBlade(GameTestHelper h) {
    var a = create(h);
    var p = h.makeMockSurvivalPlayer();
    p.moveTo(a.position());
    p.setXRot(0);
    p.setYRot(0);
    var s = HolyGear.SWORD.get().getDefaultInstance();
    p.setItemInHand(InteractionHand.MAIN_HAND, s);
    var d = dummy(h, a, 0, 6);
    s.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
    for (int i = 0; i < 14; i++) flights(h);
    h.assertTrue(
        d.getHealth() == 40 && p.getCooldowns().isOnCooldown(s.getItem()), "wave " + d.getHealth());
    p.getCooldowns().removeCooldown(s.getItem());
    p.setShiftKeyDown(true);
    s.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
    h.assertTrue(p.isUsingItem(), "charge");
    s.getItem().onUseTick(h.getLevel(), p, s, 201);
    h.assertTrue(d.getHealth() == 40, "charge early");
    s.getItem().onUseTick(h.getLevel(), p, s, 200);
    h.assertTrue(!d.isAlive(), "fire");
    s.getItem().releaseUsing(s, h.getLevel(), p, 198);
    h.assertTrue(p.getCooldowns().isOnCooldown(s.getItem()), "beam cooldown");
    d.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void geckoAlice(GameTestHelper h) throws Exception {
    var gson = software.bernie.geckolib.util.JsonUtil.GEO_GSON;
    var base = java.nio.file.Path.of("../src/main/resources/assets/more_hard_dungeons");
    var geo =
        gson.fromJson(
            java.nio.file.Files.readString(base.resolve("geo/holy_knight_alice.geo.json")),
            software.bernie.geckolib.loading.json.raw.Model.class);
    var clips =
        gson.fromJson(
            com.google.gson.JsonParser.parseString(
                    java.nio.file.Files.readString(
                        base.resolve("animations/holy_knight_alice.animation.json")))
                .getAsJsonObject()
                .get("animations"),
            software.bernie.geckolib.loading.object.BakedAnimations.class);
    h.assertTrue(
        geo.minecraftGeometry()[0].bones().length == 65 && clips.animations().size() == 36,
        "model or clip count");
    for (var name :
        List.of(
            "excalibur_fire",
            "tempest_rush",
            "death",
            "walk",
            "face.normal",
            "face.rage",
            "face.pray")) h.assertTrue(clips.getAnimation(name) != null, "missing clip " + name);
    for (var move : HolyKnightAliceEntity.Action.values()) {
      var clip = clips.getAnimation(move.clip);
      h.assertTrue(clip != null, "clip " + move);
      if (move != NONE && move != PARRY && move != TEMPEST && move != VICTORY)
        h.assertTrue(
            Math.abs(clip.length() - move.duration) < .001,
            "duration " + move + " " + clip.length());
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void aliceRecovery(GameTestHelper h) {
    var a = create(h);
    var v = dummy(h, a, 0, 3);
    for (var action :
        List.of(
            SLASH, IAI, PARRY, WAVE, CROSS, THRUST, RAIN, RAY, RING, FALL, TEMPEST, VICTORY,
            COUNTER)) {
      a.begin(action);
      a.finish();
      h.assertTrue(a.recovery == 60, "recovery " + action);
    }
    var src = a.damageSources().mobAttack(v);
    for (int tick = 1; tick < 60; tick++) {
      a.invulnerableTime = 0;
      a.hurt(src, 1);
      a.brain(v);
      h.assertTrue(
          a.action() == NONE && a.recovery == 60 - tick && v.getHealth() == 100, "rest " + tick);
      if (tick == 24) {
        var saved = a.saveWithoutId(new CompoundTag());
        a = create(h);
        a.load(saved);
      }
    }
    a.brain(v);
    h.assertTrue(a.action() != NONE && a.recovery == 0, "ready after 60 ticks");
    a.finish();
    a.setHealth(270);
    for (int i = 0; i < 59; i++) a.brain(v);
    h.assertTrue(
        a.action() == NONE && a.recovery == 1 && a.potions() == 63, "heal did not erase rest");
    a.brain(v);
    h.assertTrue(a.action() != NONE, "resume after rest and heal");
    v.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void fixedVictory(GameTestHelper h) {
    var a = create(h);
    var v = dummy(h, a, 8, 0);
    a.face(v);
    a.begin(VICTORY);
    var start = a.origin;
    var axis = a.aim;
    h.assertTrue(
        a.warningSeconds() == 10 && a.bar.getName().getString().contains("10"), "initial warning");
    v.moveTo(a.position().add(0, 0, 8));
    var onAxis = dummy(h, a, 8, 0);
    for (int f = 1; f <= 200; f++) {
      a.brain(v);
      h.assertTrue(a.aim.distanceToSqr(axis) < 1e-10 && a.origin.equals(start), "tracking at " + f);
      h.assertTrue(a.warningSeconds() == (219 - f) / 20, "seconds " + f);
      if (f == 65) {
        var save = a.saveWithoutId(new CompoundTag());
        a = create(h);
        a.load(save);
        h.assertTrue(a.warningSeconds() == 7, "resumed countdown");
      }
      if (f == 80) a.moveTo(a.position().add(0, 0, 4));
    }
    h.assertTrue(v.getHealth() == 100 && onAxis.getHealth() == 100, "no early hits");
    a.brain(v);
    h.assertTrue(onAxis.getHealth() == 80 && v.getHealth() == 100, "original path");
    for (int i = 1; i < 200; i++) a.brain(v);
    h.assertTrue(
        a.action() == NONE
            && a.recovery == 60
            && v.getHealth() == 100
            && !a.bar.getName().getString().contains("Firing"),
        "stays safe");
    v.discard();
    onAxis.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void fixedAfterDrink(GameTestHelper h) {
    var a = create(h);
    var v = dummy(h, a, 0, 6);
    a.face(v);
    a.begin(VICTORY);
    a.setHealth(280);
    var old = a.saveWithoutId(new CompoundTag());
    old.remove("AliceFixedCast");
    old.putDouble("OriginX", -500);
    a.load(old);
    h.assertTrue(a.origin.distanceToSqr(HolyKnightAliceEntity.center(a)) < 1e-6, "migration");
    v.moveTo(a.position().add(7, 0, 0));
    var witness = dummy(h, a, 0, 6);
    for (int f = 1; f <= 200; f++) a.brain(v);
    for (int f = 0; f < 35; f++) {
      h.assertTrue(
          a.isDrinkingPotion() && a.warningSeconds() == (54 - f) / 20, "potion countdown " + f);
      a.brain(v);
    }
    a.brain(v);
    h.assertTrue(witness.getHealth() == 80 && v.getHealth() == 100, "no retarget after drink");
    witness.discard();
    v.discard();
    h.succeed();
  }
}
