package mhd;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.*;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib.animatable.GeoItem;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class DomainTests {
  static Player player(GameTestHelper h, int y) {
    var p = h.makeMockSurvivalPlayer();
    p.moveTo(h.absolutePos(new BlockPos(3, 1, 3)).atY(y), 0, 0);
    return p;
  }

  static AreaEffectCloud start(
      GameTestHelper h, Player p, int mode, int radius, InteractionHand hand) {
    ItemStack stack = Rewards.GIFTS.get("domain_expansion_wand").get();
    DomainExpansionWandItem.configure(stack, radius, mode);
    p.setItemInHand(hand, stack);
    stack.use(h.getLevel(), p, hand);
    var list =
        h.getLevel()
            .getEntitiesOfClass(AreaEffectCloud.class, p.getBoundingBox(), c -> c.getOwner() == p);
    h.assertTrue(
        p.isUsingItem()
            && list.size() == 1
            && list.get(0).getClass() == AreaEffectCloud.class
            && list.get(0).getType() == EntityType.AREA_EFFECT_CLOUD
            && list.get(0).getRadius() == radius,
        "single channel radius " + radius + " count " + list.size());
    return list.get(0);
  }

  static Mob dummy(GameTestHelper h, EntityType<? extends Mob> kind, Vec3 pos) {
    var m = WandTests.dummy(h, kind, pos);
    m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
    m.setHealth(500);
    m.invulnerableTime = 18;
    return m;
  }

  @GameTest(template = "test_cell")
  public static void domainVanillaCloud(GameTestHelper h) {
    var l = h.getLevel();
    h.assertTrue(
        !ForgeRegistries.ENTITY_TYPES.containsKey(Main.key("domain_area_effect_cloud")),
        "legacy entity still registered");
    var p = player(h, 230);
    var bystander = dummy(h, EntityType.COW, p.position().add(1, 0, 0));
    try {
      for (int mode = 0; mode < 2; mode++) {
        var c = start(h, p, mode, 6, InteractionHand.MAIN_HAND);
        var saved = c.saveWithoutId(new CompoundTag());
        var effects = saved.getList("Effects", Tag.TAG_COMPOUND);
        h.assertTrue(effects.size() == 1, "effects count " + mode);
        var inst = MobEffectInstance.load(effects.getCompound(0));
        h.assertTrue(
            inst != null
                && inst.getEffect() == (mode == 1 ? MobEffects.HARM : MobEffects.HEAL)
                && inst.getAmplifier() == 4
                && c.getColor() == (mode == 1 ? DomainClouds.HARM_COLOR : DomainClouds.HEAL_COLOR)
                && c.getDuration() == 20
                && c.getWaitTime() == 0
                && c.getRadiusPerTick() == 0f
                && c.getPersistentData().hasUUID(DomainClouds.CASTER),
            "vanilla cloud nbt " + mode);
        p.releaseUsingItem();
        h.assertTrue(c.isRemoved(), "release " + mode);
        for (int i = 0; i < 10; i++) p.getCooldowns().tick();
        // Restoring a saved domain cloud without an active channel must discard immediately.
        var orphan = EntityType.AREA_EFFECT_CLOUD.create(l);
        orphan.load(saved);
        orphan.moveTo(p.position());
        bystander.setHealth(500);
        orphan.tick();
        h.assertTrue(
            orphan.isRemoved() && bystander.getHealth() == 500, "orphan cloud cleanup " + mode);
      }
      // Ordinary vanilla AreaEffectCloud must remain untouched by the domain tick mixin.
      var plain = new AreaEffectCloud(l, bystander.getX(), bystander.getY(), bystander.getZ());
      plain.setWaitTime(0);
      plain.setDuration(100);
      plain.setRadius(3f);
      plain.addEffect(new MobEffectInstance(MobEffects.HEAL, 1, 2));
      bystander.setHealth(500);
      bystander.invulnerableTime = 0;
      for (int i = 0; i < 5; i++) WandTests.advance(plain);
      h.assertTrue(!plain.isRemoved() && bystander.getHealth() == 508, "plain cloud " + bystander.getHealth());
      plain.discard();
    } finally {
      bystander.discard();
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void domainPulses(GameTestHelper h) {
    var p = player(h, 238);
    var pos = p.position();
    var near = dummy(h, EntityType.COW, pos.add(.99, 0, 0));
    var undead = dummy(h, EntityType.HUSK, pos.add(-.99, 0, 0));
    var far = dummy(h, EntityType.COW, pos.add(.9, 0, .9));
    var above = dummy(h, EntityType.COW, pos.add(0, .51, 0));
    var c = start(h, p, 0, 1, InteractionHand.OFF_HAND);
    p.setHealth(1);
    p.invulnerableTime = 15;
    DomainClouds.apply(c, p, p, false);
    h.assertTrue(p.getHealth() == 20 && p.invulnerableTime == 15, "heal self");
    c.tick();
    c.tick();
    h.assertTrue(
        near.getHealth() == 628
            && undead.getHealth() == 308
            && near.invulnerableTime == 18
            && undead.invulnerableTime == 18,
        "heal " + near.getHealth() + " undead " + undead.getHealth());
    h.assertTrue(far.getHealth() == 500 && above.getHealth() == 500, "disk boundary");
    p.setPos(pos.add(0, 0, 6));
    c.tick();
    h.assertTrue(c.position().equals(p.position()) && near.getHealth() == 628, "follow");
    p.releaseUsingItem();
    h.assertTrue(c.isRemoved(), "release");
    var item = Main.DOMAIN_WAND.get();
    for (int i = 0; i < 10; i++) {
      h.assertTrue(p.getCooldowns().isOnCooldown(item), "cooldown tick " + i);
      p.getCooldowns().tick();
    }
    h.assertTrue(!p.getCooldowns().isOnCooldown(item), "long cooldown");
    p.setPos(pos);
    c = start(h, p, 1, 1, InteractionHand.MAIN_HAND);
    DomainClouds.apply(c, p, p, true);
    h.assertTrue(p.getHealth() == 20, "self harm");
    c.tick();
    c.tick();
    h.assertTrue(
        near.getHealth() == 436 && undead.getHealth() == 436,
        "harm " + near.getHealth() + " undead " + undead.getHealth());
    p.getInventory().selected = 1;
    c.tick();
    h.assertTrue(c.isRemoved() && p.getCooldowns().isOnCooldown(item), "switch");
    for (var m : List.of(near, undead, far, above)) m.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void domainDefense(GameTestHelper h) {
    var p = player(h, 252);
    var other = player(h, 252);
    var c = start(h, p, 1, 32, InteractionHand.MAIN_HAND);
    var second = start(h, other, 0, 8, InteractionHand.MAIN_HAND);
    var king = Main.KING.get().create(h.getLevel());
    var alice = Main.ALICE.get().create(h.getLevel());
    var maria = Main.MARIA.get().create(h.getLevel());
    for (var m : List.of(king, alice, maria)) {
      m.moveTo(p.position());
      m.setHealth(800);
      m.invulnerableTime = 15;
    }
    alice.begin(HolyKnightAliceEntity.Action.VICTORY);
    DomainClouds.apply(c, p, king, true);
    DomainClouds.apply(second, other, king, false);
    DomainClouds.apply(c, p, alice, true);
    DomainClouds.apply(c, p, maria, true);
    h.assertTrue(king.getHealth() == 800, "king");
    h.assertTrue(Math.abs(alice.getHealth() - 799.04) < .01, "alice " + alice.getHealth());
    h.assertTrue(maria.getHealth() == 750, "maria " + maria.getHealth());
    maria.setHealth(290);
    maria.tryDrink();
    DomainClouds.apply(c, p, maria, true);
    h.assertTrue(maria.getHealth() == 290, "drink protection");
    p.releaseUsingItem();
    h.assertTrue(c.isRemoved() && !second.isRemoved(), "independent channels");
    other.stopUsingItem();
    second.tick();
    h.assertTrue(second.isRemoved(), "interruption");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void domainPlayers(GameTestHelper h) {
    var p = player(h, 267);
    var rival = player(h, 267);
    rival.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
    rival.setHealth(400);
    rival.invulnerableTime = 20;
    var c = start(h, p, 1, 32, InteractionHand.MAIN_HAND);
    DomainClouds.apply(c, p, rival, true);
    float first = rival.getHealth();
    DomainClouds.apply(c, p, rival, true);
    h.assertTrue(
        first < 400 && rival.getHealth() < first && rival.invulnerableTime == 20,
        "PvP " + first + " / " + rival.getHealth());
    h.assertTrue(!DomainClouds.start(p, InteractionHand.MAIN_HAND), "duplicate channel");
    var near = dummy(h, EntityType.COW, p.position().add(31.99, 0, 0));
    var far = dummy(h, EntityType.COW, p.position().add(32.01, 0, 0));
    c.tick();
    h.assertTrue(
        near.getHealth() == 404 && far.getHealth() == 500 && c.getRadius() == 32, "max radius");
    p.setHealth(0);
    c.tick();
    h.assertTrue(c.isRemoved() && p.getCooldowns().isOnCooldown(Main.DOMAIN_WAND.get()), "death");
    near.discard();
    far.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void domainConfig(GameTestHelper h) {
    var p =
        new net.minecraftforge.common.util.FakePlayer(
            h.getLevel(), new com.mojang.authlib.GameProfile(UUID.randomUUID(), "DomainTest"));
    var hand = InteractionHand.OFF_HAND;
    var s = new ItemStack(Main.DOMAIN_WAND.get());
    p.setItemInHand(hand, s);
    h.assertTrue(
        s.getMaxStackSize() == 1
            && !s.isDamageableItem()
            && DomainExpansionWandItem.radius(s) == 8
            && DomainExpansionWandItem.mode(s) == 0,
        "defaults");
    long id = GeoItem.getOrAssignId(s, h.getLevel());
    new SyncDomainWandPacket(hand, id, 70, 2).apply(p);
    var copy = ItemStack.of(s.save(new CompoundTag()));
    h.assertTrue(
        DomainExpansionWandItem.radius(copy) == 32 && DomainExpansionWandItem.mode(copy) == 1,
        "maximum");
    new SyncDomainWandPacket(hand, id + 1, 9, 0).apply(p);
    h.assertTrue(DomainExpansionWandItem.radius(s) == 32, "stale packet");
    new SyncDomainWandPacket(hand, id, -5, -1).apply(p);
    h.assertTrue(
        DomainExpansionWandItem.radius(s) == 1 && DomainExpansionWandItem.mode(s) == 0, "minimum");
    for (var e :
        List.of(
            Enchantments.SHARPNESS,
            Enchantments.SMITE,
            Enchantments.BANE_OF_ARTHROPODS,
            Enchantments.KNOCKBACK,
            Enchantments.FIRE_ASPECT,
            Enchantments.SWEEPING_EDGE,
            Enchantments.MOB_LOOTING)) {
      var menu = new AnvilMenu(9, p.getInventory());
      menu.getSlot(0).set(s.copy());
      menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(e, 1)));
      menu.createResult();
      h.assertTrue(
          EnchantmentHelper.getEnchantments(menu.getSlot(2).getItem()).containsKey(e),
          "anvil " + e);
    }
    h.succeed();
  }
}
