package mhd;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class WandTests {
  @GameTest(template = "test_cell")
  public static void wandCooldownSwitch(GameTestHelper h) {
    var l = h.getLevel();
    var p =
        new net.minecraftforge.common.util.FakePlayer(
            l, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "WandTest"));
    var s = new ItemStack(Main.WAND.get());
    p.setItemInHand(InteractionHand.MAIN_HAND, s);
    p.getCooldowns().addCooldown(s.getItem(), 10);
    p.setShiftKeyDown(true);
    p.gameMode.useItem(p, l, s, InteractionHand.MAIN_HAND);
    h.assertTrue(
        PotionWandItem.mode(s) == 1
            && s.getDamageValue() == 0
            && p.getCooldowns().isOnCooldown(s.getItem()),
        "cycle during cooldown");
    p.setShiftKeyDown(false);
    p.gameMode.useItem(p, l, s, InteractionHand.MAIN_HAND);
    h.assertTrue(s.getDamageValue() == 0, "cooldown bypassed");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void wandFloorHit(GameTestHelper h) {
    var l = h.getLevel();
    var floor = h.absolutePos(new BlockPos(3, 1, 3)).atY(269);
    var old = l.getBlockState(floor);
    l.setBlockAndUpdate(floor, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
    var pos = Vec3.atBottomCenterOf(floor.above());
    var p = dummy(h, EntityType.COW, pos);
    var target = dummy(h, EntityType.PIG, pos.add(1.5, 0, 0));
    p.setXRot(90);
    try {
      for (int mode = 0; mode < 4; mode++) {
        p.setHealth(50);
        target.setHealth(50);
        p.invulnerableTime = target.invulnerableTime = 0;
        var shot = WandPotions.launch(p, mode);
        l.addFreshEntity(shot);
        shot.tick();
        h.assertTrue(shot.isRemoved(), "bottle missed floor " + mode);
        var clouds = l.getEntitiesOfClass(AreaEffectCloud.class, p.getBoundingBox());
        h.assertTrue(clouds.size() == mode % 2, "unexpected cloud count " + mode);
        if (!clouds.isEmpty()) {
          var cloud = clouds.get(0);
          h.assertTrue(
              cloud.getType() == EntityType.AREA_EFFECT_CLOUD
                  && cloud.position().distanceTo(pos) < .15,
              "cloud location");
          for (int i = 0; i < 5; i++) advance(cloud);
          cloud.discard();
        }
        h.assertTrue(
            p.getHealth() == (mode < 2 ? 66 : 50) && target.getHealth() == (mode < 2 ? 66 : 26),
            "floor impact " + mode + " hp " + p.getHealth() + " " + target.getHealth());
      }
      var ordinary = new AreaEffectCloud(l, pos.x, pos.y, pos.z);
      ordinary.setOwner(p);
      MobEffects.HEAL.applyInstantenousEffect(ordinary, p, p, 2, .5);
      h.assertTrue(p.getHealth() == 58, "vanilla cloud potency");
      MobEffects.HARM.applyInstantenousEffect(ordinary, p, p, 2, .5);
      h.assertTrue(p.getHealth() == 46, "vanilla cloud owner damage");
    } finally {
      p.discard();
      target.discard();
      l.setBlockAndUpdate(floor, old);
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void wandUse(GameTestHelper h) {
    var p = h.makeMockSurvivalPlayer();
    p.moveTo(h.absolutePos(new BlockPos(3, 1, 3)).atY(302), 0, 0);
    var s = Rewards.GIFTS.get("potion_wand").get();
    h.assertTrue(
        s.is(Main.WAND.get())
            && s.getMaxStackSize() == 1
            && s.getMaxDamage() == 100000
            && s.isEnchantable(),
        "wand attributes");
    var hand = InteractionHand.MAIN_HAND;
    p.setItemInHand(hand, s);
    p.setShiftKeyDown(true);
    for (int i = 1; i <= 4; i++) {
      s.use(h.getLevel(), p, hand);
      h.assertTrue(
          PotionWandItem.mode(ItemStack.of(s.save(new CompoundTag()))) == i % 4
              && s.getDamageValue() == 0
              && !p.getCooldowns().isOnCooldown(s.getItem()),
          "mode " + i);
    }
    p.setShiftKeyDown(false);
    s.setDamageValue(99998);
    s.use(h.getLevel(), p, hand);
    s.use(h.getLevel(), p, hand);
    var shots = h.getLevel().getEntitiesOfClass(ThrownPotion.class, p.getBoundingBox().inflate(1));
    h.assertTrue(
        shots.size() == 1
            && s.getDamageValue() == 99999
            && ItemStack.of(s.save(new CompoundTag())).getDamageValue() == 99999,
        "shot or wear");
    var shot = shots.get(0);
    h.assertTrue(
        Math.abs(shot.getDeltaMovement().length() - 3) < .15 && shot.getType() == EntityType.POTION,
        "ballistics");
    shot.discard();
    for (int i = 0; i < 10; i++) {
      h.assertTrue(p.getCooldowns().isOnCooldown(s.getItem()), "cooldown ended at " + i);
      p.getCooldowns().tick();
    }
    h.assertTrue(!p.getCooldowns().isOnCooldown(s.getItem()), "cooldown > 10t");
    for (var e : List.of(Enchantments.UNBREAKING, Enchantments.MENDING)) {
      var menu = new AnvilMenu(9, p.getInventory());
      menu.getSlot(0).set(s.copy());
      menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(e, 1)));
      menu.createResult();
      s = menu.getSlot(2).getItem().copy();
      h.assertTrue(
          EnchantmentHelper.getEnchantments(s).containsKey(e) && s.getDamageValue() == 99999,
          "anvil " + e);
    }
    h.assertTrue(EnchantmentHelper.getEnchantments(s).size() == 2, "missing enchantment");
    h.succeed();
  }

  static void advance(AreaEffectCloud cloud) {
    // ServerLevel.tickNonPassenger increments the entity age before tick().
    cloud.tickCount++;
    cloud.tick();
  }

  @GameTest(template = "test_cell")
  public static void wandVanillaBottles(GameTestHelper h) {
    var p = h.makeMockSurvivalPlayer();
    p.moveTo(h.absolutePos(new BlockPos(3, 1, 3)).atY(275), 0, 0);
    var s = new ItemStack(Main.WAND.get());
    p.setItemInHand(InteractionHand.MAIN_HAND, s);
    for (int mode = 0; mode < 4; mode++) {
      s.getOrCreateTag().putInt("WandMode", mode);
      s.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
      var shot =
          h.getLevel().getEntitiesOfClass(ThrownPotion.class, p.getBoundingBox().inflate(1)).get(0);
      var bottle = shot.getItem();
      var effects = PotionUtils.getMobEffects(bottle);
      h.assertTrue(
          shot.getClass() == ThrownPotion.class
              && shot.getType() == EntityType.POTION
              && bottle.is(mode % 2 == 0 ? Items.SPLASH_POTION : Items.LINGERING_POTION)
              && effects.size() == 1
              && effects.get(0).getAmplifier() == 2
              && effects.get(0).getEffect() == (mode < 2 ? MobEffects.HEAL : MobEffects.HARM),
          "wrong vanilla bottle " + mode);
      shot.discard();
      p.getCooldowns().removeCooldown(s.getItem());
    }
    for (var item : List.of(Items.SPLASH_POTION, Items.LINGERING_POTION)) {
      var ordinary = new ThrownPotion(h.getLevel(), p);
      ordinary.setItem(new ItemStack(item));
      h.assertTrue(
          !ForgeEventFactory.onProjectileImpact(ordinary, hit(p.position()))
              && !ordinary.isRemoved(),
          "ordinary potion intercepted");
    }
    h.succeed();
  }

  static Mob dummy(GameTestHelper h, EntityType<? extends Mob> type, Vec3 pos) {
    var m = type.create(h.getLevel());
    m.moveTo(pos);
    m.setNoAi(true);
    m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
    m.setHealth(50);
    h.getLevel().addFreshEntity(m);
    return m;
  }

  static BlockHitResult hit(Vec3 pos) {
    return new BlockHitResult(pos, Direction.UP, BlockPos.containing(pos), false);
  }

  @GameTest(template = "test_cell")
  public static void wandSplash(GameTestHelper h) {
    var l = h.getLevel();
    var pos = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3)).atY(299));
    var owner = dummy(h, EntityType.COW, pos);
    var near = dummy(h, EntityType.PIG, pos.add(3.75, 0, 0));
    var far = dummy(h, EntityType.COW, pos.add(3.6, 0, 3.6));
    var undead = dummy(h, EntityType.HUSK, pos.add(1, 0, 0));
    ForgeEventFactory.onProjectileImpact(WandPotions.launch(owner, 0), hit(pos));
    h.assertTrue(
        owner.getHealth() == 66
            && near.getHealth() == 66
            && undead.getHealth() == 26
            && far.getHealth() == 50,
        "healing/inversion/range");
    var shot = WandPotions.launch(owner, 2);
    var king = Main.KING.get().create(l);
    king.moveTo(pos.add(2, 0, 0));
    ForgeEventFactory.onProjectileImpact(shot, new EntityHitResult(king));
    h.assertTrue(shot.getOwner() == king && shot.getDeltaMovement().length() > 8, "reflection");
    var reloaded = EntityType.POTION.create(l);
    reloaded.load(shot.saveWithoutId(new CompoundTag()));
    ForgeEventFactory.onProjectileImpact(reloaded, hit(pos));
    h.assertTrue(
        owner.getHealth() == 66
            && near.getHealth() == 42
            && undead.getHealth() == 42
            && far.getHealth() == 50,
        "reflected harm/reload");
    for (var e : List.of(owner, near, far, undead)) e.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void wandCloud(GameTestHelper h) {
    var l = h.getLevel();
    var pos = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3)).atY(293));
    var owner = dummy(h, EntityType.COW, pos);
    var near = dummy(h, EntityType.PIG, pos.add(2.99, 0, 0));
    var far = dummy(h, EntityType.COW, pos.add(3.01, 0, 0));
    for (int mode : new int[] {1, 3}) {
      var shot = WandPotions.launch(owner, mode);
      ForgeEventFactory.onProjectileImpact(shot, hit(pos));
      var list = l.getEntitiesOfClass(AreaEffectCloud.class, owner.getBoundingBox());
      h.assertTrue(list.size() == 1, "spawn cloud " + mode);
      var cloud = list.get(0);
      for (int i = 0; i < 5; i++) advance(cloud);
      h.assertTrue(
          near.getHealth() == (mode == 1 ? 66 : 58)
              && owner.getHealth() == (mode == 1 ? 66 : 82)
              && far.getHealth() == 50,
          "first pulse " + mode + " hp " + near.getHealth() + " owner " + owner.getHealth());
      for (int i = 5; i < 20; i++) advance(cloud);
      h.assertTrue(near.getHealth() == (mode == 1 ? 66 : 58), "reapplied too soon");
      var restored = EntityType.AREA_EFFECT_CLOUD.create(l);
      restored.load(cloud.saveWithoutId(new CompoundTag()));
      cloud.discard();
      near.invulnerableTime = 0;
      for (int i = 0; i < 5; i++) advance(restored);
      h.assertTrue(
          near.getHealth() == (mode == 1 ? 82 : 34) && owner.getHealth() == 82,
          "reload pulse " + mode);
      h.assertTrue(restored.getDuration() == 6000 && restored.getRadius() == 3, "hit shrink");
      if (mode == 3) {
        near.discard();
        for (int i = 25; i < 5999; i++) advance(restored);
        h.assertTrue(
            !restored.isRemoved() && restored.getRadius() == 3 && owner.getHealth() == 82,
            "5 min duration");
        advance(restored);
        h.assertTrue(restored.isRemoved(), "expiry");
      }
      restored.discard();
    }
    owner.discard();
    far.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void wandBosses(GameTestHelper h) {
    var l = h.getLevel();
    var pos = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3)).atY(286));
    var owner = dummy(h, EntityType.COW, pos);
    var king = Main.KING.get().create(l);
    var alice = Main.ALICE.get().create(l);
    var maria = Main.MARIA.get().create(l);
    for (var m : List.of(king, alice, maria)) {
      m.moveTo(pos);
      l.addFreshEntity(m);
      m.setHealth(800);
    }
    alice.begin(HolyKnightAliceEntity.Action.VICTORY);
    ForgeEventFactory.onProjectileImpact(WandPotions.launch(owner, 2), hit(pos));
    h.assertTrue(
        king.getHealth() == 800
            && alice.getHealth() < 800
            && alice.getHealth() > 799
            && maria.getHealth() == 776,
        "defenses " + king.getHealth() + " " + alice.getHealth() + " " + maria.getHealth());
    ForgeEventFactory.onProjectileImpact(WandPotions.launch(owner, 0), hit(pos));
    h.assertTrue(king.getHealth() == 800 && owner.getHealth() == 66, "king potion immunity");
    for (var m : List.of(king, alice, maria, owner)) m.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell", timeoutTicks = 500)
  public static void wandLoot(GameTestHelper h) {
    var l = h.getLevel();
    var params =
        new LootParams.Builder(l)
            .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
            .create(LootContextParamSets.CHEST);
    var ids = new ArrayList<ResourceLocation>();
    for (var k : Kind.values())
      for (String end : List.of("", "_vault")) ids.add(Main.key("chests/" + k.id() + end));
    for (String v :
        List.of(
            "simple_dungeon",
            "abandoned_mineshaft",
            "desert_pyramid",
            "jungle_temple",
            "village/village_weaponsmith",
            "shipwreck_treasure",
            "pillager_outpost",
            "stronghold_corridor",
            "nether_bridge",
            "bastion_treasure",
            "end_city_treasure",
            "ancient_city")) ids.add(new ResourceLocation("minecraft", "chests/" + v));
    for (var id : ids) {
      var table = l.getServer().getLootData().getElement(LootDataType.TABLE, id);
      h.assertTrue(table != null, "table " + id);
      for (var wand : List.of(Main.WAND.get(), Main.DOMAIN_WAND.get())) {
        int total = 0;
        for (int seed = 1; seed <= 256; seed++) {
          long n = table.getRandomItems(params, seed).stream().filter(s -> s.is(wand)).count();
          h.assertTrue(n <= 1, "duplicate " + id);
          total += n;
        }
        System.out.println(wand + " loot " + id + " " + total + "/256");
        double expected =
            id.getNamespace().equals("minecraft") ? .3 : id.getPath().endsWith("_vault") ? .5 : .35;
        h.assertTrue(Math.abs(total / 256.0 - expected) < .14, "loot " + id + " " + total);
      }
    }
    h.succeed();
  }
}
