package mhd;

import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class DungeonTests {
  @GameTest(template = "test_cell")
  public static void anvil(GameTestHelper h) {
    var p = h.makeMockSurvivalPlayer();
    var menu = new AnvilMenu(9, p.getInventory());
    var book = Rewards.GIFTS.get("sharpness_20").get();
    book.setRepairCost(31);
    menu.getSlot(0).set(book.copy());
    menu.getSlot(1).set(book.copy());
    menu.createResult();
    var result = menu.getSlot(2).getItem();
    h.assertTrue(menu.getCost() >= 40 && !result.isEmpty(), "40+ result missing");
    h.assertTrue(
        EnchantmentHelper.getEnchantments(result).getOrDefault(Enchantments.SHARPNESS, 0) == 21,
        "20+20 not 21");
    menu.getSlot(0).set(Rewards.GIFTS.get("smite_sword").get());
    menu.getSlot(1).set(book.copy());
    menu.createResult();
    var ench = EnchantmentHelper.getEnchantments(menu.getSlot(2).getItem());
    h.assertTrue(
        ench.getOrDefault(Enchantments.SMITE, 0) == 15
            && ench.getOrDefault(Enchantments.SHARPNESS, 0) == 20,
        "incompatible pair");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void spawners(GameTestHelper h) {
    var l = h.getLevel();
    var p = h.absolutePos(new BlockPos(3, 2, 3));
    l.setBlockAndUpdate(p, Blocks.SPAWNER.defaultBlockState());
    var sp = (SpawnerBlockEntity) l.getBlockEntity(p);
    for (var g : Guard.values()) {
      sp.load(Halls.spawnData(g));
      var spawn = sp.saveWithoutMetadata().getCompound("SpawnData");
      var t = spawn.getCompound("entity");
      h.assertTrue(
          spawn.contains("custom_spawn_rules")
              && t.getCompound("ForgeData").getString(Guard.TAG).equals(g.id()),
          "spawn tag " + g);
      Mob mob = (Mob) EntityType.loadEntityRecursive(t, l, e -> e);
      h.assertTrue(mob != null && Guard.of(mob) == g, "guard from NBT " + g);
      mob.moveTo(p.getX() + .5, p.getY() + 1, p.getZ() + .5);
      h.assertTrue(
          l.addFreshEntity(mob) && mob.getPersistentData().getBoolean(Guard.READY), "join " + g);
      h.assertFalse(t.getCompound("ForgeData").contains(Guard.READY), "shared spawner state " + g);
      if (g.kind == Kind.CATACOMBS)
        h.assertTrue(mob.getItemBySlot(EquipmentSlot.HEAD).is(Items.NETHERITE_HELMET), "armor");
      if (g == Guard.ICE_STRAY)
        h.assertTrue(
            mob.getMainHandItem().getEnchantmentLevel(Enchantments.POWER_ARROWS) == 30, "ice bow");
      if (g == Guard.HOSTILE_SNOW_GOLEM) {
        mob.setAbsorptionAmount(2);
        g.maintain(mob, true);
        h.assertTrue(mob.getAbsorptionAmount() == 2, "absorption refilled");
        mob.removeEffect(MobEffects.ABSORPTION);
        g.maintain(mob, false);
        h.assertTrue(mob.getAbsorptionAmount() >= 80, "lost absorption");
      }
      if (g.kind == Kind.CASTLE) {
        mob.removeAllEffects();
        g.maintain(mob, false);
        h.assertTrue(mob.hasEffect(MobEffects.REGENERATION), "regen missing");
      }
      mob.discard();
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void ownership(GameTestHelper h) {
    var l = h.getLevel();
    var p = h.absolutePos(new BlockPos(3, 2, 3));
    var k = Kind.GOLEM;
    var state = Main.CURSES.get(k).get().defaultBlockState();
    l.setBlockAndUpdate(p, state);
    var source = (Curse.Source) l.getBlockEntity(p);
    var mob = h.spawn(EntityType.COW, 3, 3, 4);
    source.pulse(l, k);
    h.assertFalse(mob.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "natural hit");
    source.owner = mob.getUUID();
    source.pulse(l, k);
    h.assertFalse(mob.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "owner hit");
    var owner = h.makeMockPlayer();
    state.getBlock().setPlacedBy(l, p, state, owner, ItemStack.EMPTY);
    var copy = new Curse.Source(p, state);
    copy.load(source.saveWithoutMetadata());
    h.assertTrue(owner.getUUID().equals(copy.owner), "uuid");
    copy.pulse(l, k);
    h.assertTrue(mob.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "trap missed");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void layouts(GameTestHelper h) {
    var l = h.getLevel();
    for (Kind k : Kind.values()) {
      h.assertTrue(
          l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Main.key(k.id()))
              instanceof Fortress,
          "registry " + k);
      for (String end : new String[] {"", "_vault"})
        h.assertTrue(
            l.getServer()
                    .getLootData()
                    .getElement(LootDataType.TABLE, Main.key("chests/" + k.id() + end))
                != null,
            "loot " + k);
    }
    for (int i = 0; i < 1000; i++)
      for (var maze : Halls.routes(i)) {
        int edges = 0;
        for (int n = 0; n < 25; n++) {
          h.assertTrue(maze.exits[n] != 0, "isolated");
          edges += Integer.bitCount(maze.exits[n]);
        }
        h.assertTrue(edges == 48 && maze.length >= 12, "maze");
      }
    h.succeed();
  }

  @GameTest(template = "test_cell", timeoutTicks = 400)
  public static void worldgen(GameTestHelper h) {
    var l = h.getLevel();
    for (String set : new String[] {"surface", "deep", "nether"}) {
      var level =
          set.equals("nether") ? l.getServer().getLevel(net.minecraft.world.level.Level.NETHER) : l;
      var placement =
          (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement)
              level
                  .registryAccess()
                  .registryOrThrow(Registries.STRUCTURE_SET)
                  .get(Main.key(set))
                  .placement();
      var cp = placement.getPotentialStructureChunk(level.getSeed(), 80, 80);
      level.getChunk(cp.x, cp.z);
      var starts = level.structureManager().startsForStructure(cp, s -> s instanceof Fortress);
      var start =
          starts.stream()
              .filter(
                  s ->
                      s.getChunkPos().equals(cp)
                          && (((Fortress) s.getStructure()).kind == Kind.WARDEN)
                              == set.equals("deep"))
              .findFirst();
      h.assertTrue(start.isPresent(), "Missing " + set + " " + cp);
      var box = start.orElseThrow().getBoundingBox();
      var vault = new BlockPos(box.minX() + 37, box.minY() + 2, box.minZ() + 7);
      h.assertTrue(level.getBlockEntity(vault) instanceof ChestBlockEntity, "vault " + set);
      var loot = (ChestBlockEntity) level.getBlockEntity(vault);
      h.assertTrue(!loot.isEmpty(), "empty vault " + set);
      var spawner =
          start.get().getStructure() instanceof Fortress f && f.kind == Kind.WARDEN
              ? vault.offset(-30, -1, 2)
              : vault.offset(0, 0, 2);
      h.assertTrue(level.getBlockEntity(spawner) instanceof SpawnerBlockEntity, "spawner " + set);
      var core = vault.offset(-2, -1, -3);
      h.assertTrue(
          level.getBlockEntity(core) instanceof Curse.Source s && s.owner == null,
          "missing core " + set);
      h.assertTrue(level.getBlockState(vault.offset(0, 9, -7)).isAir(), "gate " + set);
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void combat(GameTestHelper h) {
    var level = h.getLevel();
    var p = h.absolutePos(new BlockPos(3, 2, 3));
    var snow = Guard.HOSTILE_SNOW_GOLEM.make(level, p, true);
    var iron = Guard.HOSTILE_IRON_GOLEM.make(level, p.east(), true);
    var ice = Guard.ICE_STRAY.make(level, p.west(), true);
    level.addFreshEntity(snow);
    level.addFreshEntity(iron);
    level.addFreshEntity(ice);
    iron.setHealth(6);
    ice.setHealth(5);
    Guard.HOSTILE_IRON_GOLEM.maintain(iron, true);
    Guard.ICE_STRAY.maintain(ice, true);
    h.assertTrue(iron.getHealth() == 8 && ice.getHealth() == 8, "heal");
    for (Mob victim : new Mob[] {iron, ice}) {
      var ball = new net.minecraft.world.entity.projectile.Snowball(level, snow);
      if (victim == ice) ice.setHealth(20);
      net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
          new net.minecraftforge.event.entity.ProjectileImpactEvent(
              ball, new net.minecraft.world.phys.EntityHitResult(victim)));
      h.assertTrue(victim.getHealth() == 8, "snowball " + victim + " " + victim.getHealth());
    }
    iron.setTarget(snow);
    h.assertTrue(iron.getTarget() == null, "ally retaliation");
    snow.discard();
    iron.discard();
    ice.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void supplies(GameTestHelper h) {
    var user = h.makeMockSurvivalPlayer();
    for (String id : new String[] {"regeneration", "instant_health", "endless_stew"}) {
      var item = Rewards.GIFTS.get(id).get();
      h.assertTrue(item.getMaxStackSize() == 64, "stack " + id);
      user.setHealth(1);
      item.setCount(2);
      item.finishUsingItem(h.getLevel(), user);
      h.assertTrue(item.getCount() == 1, "use " + id);
      if (id.equals("instant_health"))
        h.assertTrue(user.getHealth() == user.getMaxHealth(), "healing");
      else {
        var eff =
            user.getEffect(
                id.equals("regeneration") ? MobEffects.REGENERATION : MobEffects.SATURATION);
        h.assertTrue(eff != null && eff.getDuration() == 12000, "duration " + id);
      }
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void weaponsAndEggs(GameTestHelper h) {
    var l = h.getLevel();
    var p = h.absolutePos(new BlockPos(3, 2, 3));
    for (Guard g : Guard.values()) {
      ItemStack egg = Rewards.GIFTS.get(g.id() + "_egg").get();
      h.assertTrue(egg.getItem() instanceof SpawnEggItem, "not vanilla egg " + g);
      var type = ((SpawnEggItem) egg.getItem()).getType(egg.getTag());
      h.assertTrue(type == g.type, "type " + g);
      var mob = (Mob) type.spawn(l, egg, null, p, MobSpawnType.SPAWN_EGG, false, false);
      h.assertTrue(mob != null && Guard.of(mob) == g, "spawn egg " + g);
      var hand = mob.getMainHandItem();
      h.assertTrue(hand.isEmpty() != g.usesWeapon(), "unexpected equipment " + g);
      if (g == Guard.ILLAGER_VINDICATOR) {
        h.assertTrue(
            hand.is(Items.NETHERITE_AXE) && hand.getTag().getBoolean(Guard.SHOW_WEAPON),
            "axe invisible");
        mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        g.maintain(mob, true);
        h.assertTrue(mob.getMainHandItem().is(Items.NETHERITE_AXE), "no replacement");
      }
      if (g == Guard.ILLAGER_ILLUSIONER) h.assertTrue(hand.is(Items.BOW), "no bow");
      if (g == Guard.PIGLIN_BERSERK) h.assertTrue(hand.is(Items.GOLDEN_SWORD), "no sword");
      mob.discard();
    }
    var old = EntityType.VINDICATOR.create(l);
    old.moveTo(p, 0, 0);
    old.getPersistentData().putString(Guard.TAG, "illager_vindicator");
    old.getPersistentData().putBoolean(Guard.READY, true);
    old.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
    l.addFreshEntity(old);
    h.assertTrue(old.getMainHandItem().is(Items.NETHERITE_AXE), "old vindicator not upgraded");
    old.discard();
    var plain = EntityType.VINDICATOR.create(l);
    plain.moveTo(p, 0, 0);
    plain.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
    l.addFreshEntity(plain);
    h.assertTrue(plain.getMainHandItem().is(Items.IRON_AXE), "vanilla changed");
    plain.discard();
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void waves(GameTestHelper h) {
    var l = h.getLevel();
    var p = h.absolutePos(new BlockPos(3, 2, 3));
    l.setBlockAndUpdate(p, Blocks.SPAWNER.defaultBlockState());
    var sp = (SpawnerBlockEntity) l.getBlockEntity(p);
    for (var g : Guard.values()) {
      for (int i = 0; i < 3; i++) {
        var nbt = Halls.spawnData(g);
        if (i > 0) {
          nbt.putShort("MaxNearbyEntities", (short) 6);
          nbt.putShort("SpawnCount", (short) (g == Guard.DEEP_WARDEN ? 1 : 3));
          nbt.putShort("Delay", (short) 83);
          var entity = nbt.getCompound("SpawnData").getCompound("entity");
          entity.remove("HandItems");
          if (i == 2) entity.remove("ForgeData");
        }
        sp.load(nbt);
        var t = sp.saveWithoutMetadata();
        h.assertTrue(t.getShort("MaxNearbyEntities") == (i == 2 ? 6 : 18), "cap " + g);
        h.assertTrue(
            t.getShort("SpawnCount") == ((g == Guard.DEEP_WARDEN ? 1 : 3) * (i == 2 ? 1 : 3)),
            "count " + g);
        h.assertTrue(
            t.getShort("MinSpawnDelay") == 200
                && t.getShort("MaxSpawnDelay") == 500
                && t.getShort("Delay") == (i == 0 ? 40 : 83),
            "delay");
      }
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void vanillaStacks(GameTestHelper h) {
    var user = h.makeMockSurvivalPlayer();
    for (var item :
        new Item[] {
          Items.POTION,
          Items.SPLASH_POTION,
          Items.LINGERING_POTION,
          Items.SUSPICIOUS_STEW,
          Items.RABBIT_STEW,
          Items.MUSHROOM_STEW,
          Items.BEETROOT_SOUP
        }) {
      var stack = new ItemStack(item, 64);
      h.assertTrue(stack.getMaxStackSize() == 64, "stack " + item);
      if (item instanceof ThrowablePotionItem) continue;
      var empty = item == Items.POTION ? Items.GLASS_BOTTLE : Items.BOWL;
      int before = user.getInventory().countItem(empty);
      var result = stack.finishUsingItem(h.getLevel(), user);
      h.assertTrue(result.getCount() == 63 && result.is(item), "lost stack " + item);
      h.assertTrue(user.getInventory().countItem(empty) == before + 1, "lost container " + item);
      stack.setCount(1);
      h.assertTrue(stack.finishUsingItem(h.getLevel(), user).is(empty), "last serving " + item);
    }
    h.assertTrue(new ItemStack(Items.NETHERITE_AXE).getMaxStackSize() == 1, "other items affected");
    var swift = Rewards.GIFTS.get("swift_soup").get();
    swift.finishUsingItem(h.getLevel(), user);
    h.assertTrue(user.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier() == 3, "speed IV");
    for (String id : Rewards.LEGACY) {
      var data = new net.minecraft.nbt.CompoundTag();
      data.putString("id", Main.ID + ":" + id);
      data.putByte("Count", (byte) 12);
      var out = ItemStack.of(data);
      h.assertTrue(
          out.getCount() == 12 && ItemStack.isSameItemSameTags(out, Rewards.GIFTS.get(id).get()),
          "old id " + id);
      h.assertTrue(
          net.minecraft.core.registries.BuiltInRegistries.ITEM
              .getKey(out.getItem())
              .getNamespace()
              .equals("minecraft"),
          "custom item " + id);
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void tenMinutePotions(GameTestHelper h) {
    var user = h.makeMockSurvivalPlayer();
    for (String key : java.util.List.of("regeneration_5_10m", "resistance_4_10m")) {
      var stack = Rewards.GIFTS.get(key).get();
      h.assertTrue(stack.is(Items.POTION) && stack.getMaxStackSize() == 64, "vanilla stack " + key);
      stack.setCount(64);
      var remaining = stack.finishUsingItem(h.getLevel(), user);
      boolean regen = key.equals("regeneration_5_10m");
      var effect = user.getEffect(regen ? MobEffects.REGENERATION : MobEffects.DAMAGE_RESISTANCE);
      h.assertTrue(
          remaining.getCount() == 63
              && effect != null
              && effect.getDuration() == 12000
              && effect.getAmplifier() == (regen ? 4 : 3),
          "drink " + key);
    }
    h.assertTrue(user.getActiveEffects().size() == 2, "both buffs");
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void vanillaLoot(GameTestHelper h) {
    var l = h.getLevel();
    var params =
        new net.minecraft.world.level.storage.loot.LootParams.Builder(l)
            .withParameter(
                net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                net.minecraft.world.phys.Vec3.ZERO)
            .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
    var seen = new java.util.HashSet<String>();
    for (var k : Kind.values())
      for (String extra : new String[] {"", "_vault"}) {
        var table =
            l.getServer()
                .getLootData()
                .getElement(LootDataType.TABLE, Main.key("chests/" + k.id() + extra));
        var potions = java.util.List.of("regeneration_5_10m", "resistance_4_10m");
        var found = new java.util.HashSet<String>();
        for (int roll = 1; roll <= 32; roll++) {
          int count = 0;
          var items = table.getRandomItems(params, roll);
          h.assertTrue(!items.isEmpty(), "empty " + k + extra);
          for (ItemStack s : items) {
            h.assertTrue(
                s.is(Main.WAND.get())
                    || s.is(Main.DOMAIN_WAND.get())
                    || (k == Kind.SILVER_HOLY_CASTLE && s.is(HolyGear.GRAIL.get()))
                    || net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .getKey(s.getItem())
                        .getNamespace()
                        .equals("minecraft"),
                "custom loot " + s);
            if (!s.hasTag() || !s.getTag().contains("MHDReward")) continue;
            String key = s.getTag().getString("MHDReward");
            if (potions.contains(key)) {
              count += s.getCount();
              found.add(key);
            }
            seen.add(key);
            h.assertTrue(
                ItemStack.isSameItemSameTags(s, Rewards.GIFTS.get(key).get()),
                "gift doesn't stack with loot " + key);
          }
          h.assertTrue(count == (extra.isEmpty() ? 1 : 2), "potion count " + k + extra);
          if (!extra.isEmpty())
            h.assertTrue(
                items.stream()
                        .anyMatch(
                            s ->
                                ItemStack.isSameItemSameTags(
                                    s, Rewards.GIFTS.get(potions.get(0)).get()))
                    && items.stream()
                        .anyMatch(
                            s ->
                                ItemStack.isSameItemSameTags(
                                    s, Rewards.GIFTS.get(potions.get(1)).get())),
                "vault pair " + k);
        }
        h.assertTrue(found.containsAll(potions), "potion variety " + k + extra);
      }
    h.assertTrue(seen.size() == 14, "missing rewards " + seen);
    h.succeed();
  }
}
