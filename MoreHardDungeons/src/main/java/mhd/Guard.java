package mhd;

import static mhd.Kind.*;
import static net.minecraft.world.effect.MobEffects.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Main.ID)
public enum Guard {
  KATAKOMBE_ZOMBIE(CATACOMBS, EntityType.ZOMBIE),
  KATAKOMBE_HUSK(CATACOMBS, EntityType.HUSK),
  KATAKOMBE_DROWNED(CATACOMBS, EntityType.DROWNED),
  KATAKOMBE_SKELETON(CATACOMBS, EntityType.SKELETON),
  KATAKOMBE_STRAY(CATACOMBS, EntityType.STRAY),
  KATAKOMBE_WITHER_SKELETON(CATACOMBS, EntityType.WITHER_SKELETON),
  KATAKOMBE_ZOMBIE_VILLAGER(CATACOMBS, EntityType.ZOMBIE_VILLAGER),
  PIGLIN_BERSERK(PIG, EntityType.PIGLIN),
  HOGLIN_BERSERK(PIG, EntityType.HOGLIN),
  ZOGLIN_BERSERK(PIG, EntityType.ZOGLIN),
  HOSTILE_IRON_GOLEM(GOLEM, EntityType.IRON_GOLEM),
  HOSTILE_SNOW_GOLEM(GOLEM, EntityType.SNOW_GOLEM),
  DEEP_WARDEN(WARDEN, EntityType.WARDEN),
  ICE_STRAY(ICE, EntityType.STRAY),
  ILLAGER_VINDICATOR(CASTLE, EntityType.VINDICATOR),
  ILLAGER_PILLAGER(CASTLE, EntityType.PILLAGER),
  ILLAGER_EVOKER(CASTLE, EntityType.EVOKER),
  ILLAGER_RAVAGER(CASTLE, EntityType.RAVAGER),
  ILLAGER_ILLUSIONER(CASTLE, EntityType.ILLUSIONER),
  SKYTREE_SPIDER(SKYTREE, EntityType.SPIDER),
  SKYTREE_CAVE_SPIDER(SKYTREE, EntityType.CAVE_SPIDER),
  SKYTREE_SILVERFISH(SKYTREE, EntityType.SILVERFISH),
  SKYTREE_ENDERMITE(SKYTREE, EntityType.ENDERMITE),
  SKYTREE_BEE(SKYTREE, EntityType.BEE),
  ARENA_IRON_GOLEM(MUSCLE_ARENA, EntityType.IRON_GOLEM),
  CASTLE_VINDICATOR(SILVER_HOLY_CASTLE, EntityType.VINDICATOR),
  CASTLE_SKELETON(SILVER_HOLY_CASTLE, EntityType.SKELETON),
  MARIA_COW(CATHEDRAL_OF_MERCY, EntityType.COW),
  MARIA_PIG(CATHEDRAL_OF_MERCY, EntityType.PIG),
  MARIA_SHEEP(CATHEDRAL_OF_MERCY, EntityType.SHEEP),
  MARIA_RABBIT(CATHEDRAL_OF_MERCY, EntityType.RABBIT),
  MARIA_CHICKEN(CATHEDRAL_OF_MERCY, EntityType.CHICKEN);
  static final String TAG = Main.ID + ":mob_id", READY = Main.ID + ":equipped";
  static final Map<String, Guard> IDS = new LinkedHashMap<>();
  static final Map<Kind, List<Guard>> BY_KIND = new EnumMap<>(Kind.class);

  static {
    for (Guard g : values()) {
      IDS.put(g.id(), g);
      BY_KIND.computeIfAbsent(g.kind, k -> new ArrayList<>()).add(g);
    }
  }

  final Kind kind;
  final EntityType<? extends Mob> type;

  Guard(Kind kind, EntityType<? extends Mob> type) {
    this.kind = kind;
    this.type = type;
  }

  String id() {
    return name().toLowerCase(Locale.ROOT);
  }

  static Guard of(Entity e) {
    if (!(e instanceof Mob)) return null;
    if (e instanceof IronGolem && e.getTags().contains(Main.ID + ":arena_iron_golem"))
      return ARENA_IRON_GOLEM;
    Guard g = IDS.get(e.getPersistentData().getString(TAG));
    return g != null && e.getType() == g.type ? g : null;
  }

  Mob make(ServerLevel level, BlockPos p, boolean persist) {
    Mob mob = type.create(level);
    if (mob != null) {
      mob.moveTo(p.getX() + .5, p.getY(), p.getZ() + .5, 180, 0);
      mob.getPersistentData().putString(TAG, id());
      if (persist) mob.setPersistenceRequired();
      equip(mob);
    }
    return mob;
  }

  static ItemStack enchanted(Item item, Object... ench) {
    ItemStack out = new ItemStack(item);
    for (int i = 0; i < ench.length; i += 2) out.enchant((Enchantment) ench[i], (int) ench[i + 1]);
    return out;
  }

  static ItemStack armor(Item item) {
    ItemStack a =
        enchanted(
            item,
            ALL_DAMAGE_PROTECTION,
            20,
            FIRE_PROTECTION,
            20,
            BLAST_PROTECTION,
            20,
            PROJECTILE_PROTECTION,
            20,
            THORNS,
            20,
            UNBREAKING,
            20,
            MENDING,
            1);
    if (item == Items.NETHERITE_BOOTS) {
      a.enchant(FALL_PROTECTION, 20);
      a.enchant(DEPTH_STRIDER, 20);
    }
    if (item == Items.NETHERITE_HELMET) {
      a.enchant(RESPIRATION, 20);
      a.enchant(AQUA_AFFINITY, 1);
    }
    return a;
  }

  static ItemStack melee(Item item) {
    return enchanted(
        item,
        SHARPNESS,
        20,
        SMITE,
        20,
        BANE_OF_ARTHROPODS,
        20,
        FIRE_ASPECT,
        20,
        KNOCKBACK,
        2,
        UNBREAKING,
        20,
        MENDING,
        1);
  }

  static ItemStack bow() {
    return enchanted(
        Items.BOW,
        POWER_ARROWS,
        20,
        FLAMING_ARROWS,
        1,
        INFINITY_ARROWS,
        1,
        MENDING,
        1,
        UNBREAKING,
        20);
  }

  static ItemStack crossbow() {
    return enchanted(Items.CROSSBOW, QUICK_CHARGE, 3, PIERCING, 5, POWER_ARROWS, 5);
  }

  static final String SHOW_WEAPON = Main.ID + ":show_weapon";
  private static final String GEAR_VERSION = Main.ID + ":gear_version";

  ItemStack weapon() {
    ItemStack hand =
        switch (this) {
          case KATAKOMBE_STRAY, KATAKOMBE_SKELETON -> bow();
          case KATAKOMBE_HUSK, KATAKOMBE_WITHER_SKELETON -> melee(Items.NETHERITE_AXE);
          case KATAKOMBE_ZOMBIE, KATAKOMBE_DROWNED, KATAKOMBE_ZOMBIE_VILLAGER ->
              melee(Items.NETHERITE_SWORD);
          case PIGLIN_BERSERK -> new ItemStack(Items.GOLDEN_SWORD);
          case CASTLE_VINDICATOR -> enchanted(Items.NETHERITE_SWORD, SHARPNESS, 50);
          case CASTLE_SKELETON -> enchanted(Items.BOW, POWER_ARROWS, 50);
          case ICE_STRAY -> enchanted(Items.BOW, POWER_ARROWS, 30);
          case ILLAGER_PILLAGER -> crossbow();
          case ILLAGER_VINDICATOR -> new ItemStack(Items.NETHERITE_AXE);
          case ILLAGER_ILLUSIONER -> new ItemStack(Items.BOW);
          default -> ItemStack.EMPTY;
        };

    if (kind == SILVER_HOLY_CASTLE) hand.getOrCreateTag().putBoolean("Unbreakable", true);
    if (this == CASTLE_VINDICATOR || this == ILLAGER_VINDICATOR || this == ILLAGER_ILLUSIONER)
      hand.getOrCreateTag().putBoolean(SHOW_WEAPON, true);
    return hand;
  }

  boolean usesWeapon() {
    return kind == SILVER_HOLY_CASTLE
        || kind == CATACOMBS
        || this == PIGLIN_BERSERK
        || this == ICE_STRAY
        || this == ILLAGER_VINDICATOR
        || this == ILLAGER_PILLAGER
        || this == ILLAGER_ILLUSIONER;
  }

  private void setWeapon(Mob mob) {
    ItemStack hand = weapon();
    if (!hand.isEmpty()) mob.setItemSlot(EquipmentSlot.MAINHAND, hand);
    mob.getPersistentData().putInt(GEAR_VERSION, 2);
  }

  private void equip(Mob m) {
    // Equipment may be initialized even when the saved immunity is missing.
    Zombification.protect(m, this);
    if (m.getPersistentData().getBoolean(READY)) {
      // Migrate only old default equipment. Preserve player-supplied custom weapons.
      var held = m.getMainHandItem();
      boolean old = m.getPersistentData().getInt(GEAR_VERSION) < 2;
      if (held.isEmpty()
          || old
              && this == ILLAGER_VINDICATOR
              && held.is(Items.IRON_AXE)
              && !held.isEnchanted()
              && !held.hasCustomHoverName()) setWeapon(m);
      else if (old) {
        if (this == ILLAGER_VINDICATOR || this == ILLAGER_ILLUSIONER) {
          var marked = held.copy();
          marked.getOrCreateTag().putBoolean(SHOW_WEAPON, true);
          m.setItemSlot(EquipmentSlot.MAINHAND, marked);
        }
        m.getPersistentData().putInt(GEAR_VERSION, 2);
      }
      return;
    }
    if (this == DEEP_WARDEN)
      m.getBrain()
          .setMemoryWithExpiry(
              net.minecraft.world.entity.ai.memory.MemoryModuleType.DIG_COOLDOWN,
              net.minecraft.util.Unit.INSTANCE,
              1200L);
    if (kind == CATACOMBS) {
      m.setItemSlot(EquipmentSlot.HEAD, armor(Items.NETHERITE_HELMET));
      m.setItemSlot(EquipmentSlot.CHEST, armor(Items.NETHERITE_CHESTPLATE));
      m.setItemSlot(EquipmentSlot.LEGS, armor(Items.NETHERITE_LEGGINGS));
      m.setItemSlot(EquipmentSlot.FEET, armor(Items.NETHERITE_BOOTS));
    }
    if (this == ICE_STRAY)
      for (EquipmentSlot s : EquipmentSlot.values()) m.setItemSlot(s, ItemStack.EMPTY);
    setWeapon(m);
    m.getPersistentData().putBoolean(READY, true);
    maintain(m, false);
    if (kind == SKYTREE) m.setHealth(m.getMaxHealth());
  }

  static void buff(Mob m, MobEffect e, int level) {
    MobEffectInstance old = m.getEffect(e);
    if (old == null || old.getAmplifier() < level - 1)
      m.addEffect(new MobEffectInstance(e, -1, level - 1, false, true));
  }

  void maintain(Mob m, boolean second) {
    if (kind == CATHEDRAL_OF_MERCY) buff(m, DAMAGE_BOOST, 5);
    if (second && m.getMainHandItem().isEmpty() && usesWeapon()) setWeapon(m);
    if (this == ARENA_IRON_GOLEM) {
      buff(m, DAMAGE_BOOST, 7);
      if (second) m.heal(3);
    }
    if (kind == SKYTREE) {
      buff(m, DAMAGE_BOOST, 7);
      buff(m, REGENERATION, 5);
      if (!m.hasEffect(HEALTH_BOOST)) buff(m, HEALTH_BOOST, 20);
      if (!m.hasEffect(ABSORPTION)) buff(m, ABSORPTION, 20);
      if (m instanceof Bee b && b.getTarget() instanceof Player p) {
        b.setPersistentAngerTarget(p.getUUID());
        b.setRemainingPersistentAngerTime(400);
      }
    }
    if (kind == PIG || kind == CASTLE) {
      // Undead reject vanilla regeneration. Reproduce its IV pulse for zoglins.
      if (this == ZOGLIN_BERSERK) {
        if (m.tickCount % 6 == 0 && m.tickCount > 0) m.heal(1);
      } else buff(m, REGENERATION, 4);
      if (kind == PIG || this == ILLAGER_VINDICATOR) buff(m, DAMAGE_BOOST, kind == PIG ? 5 : 7);
    }
    if (this == HOSTILE_IRON_GOLEM) {
      buff(m, DAMAGE_BOOST, 3);
      if (second) m.heal(2);
    }
    if (this == HOSTILE_SNOW_GOLEM && !m.hasEffect(ABSORPTION)) buff(m, ABSORPTION, 20);
    if (this == ICE_STRAY && second) m.heal(3);
  }

  @SubscribeEvent
  public static void join(EntityJoinLevelEvent event) {
    if (event.getLevel().isClientSide) return;
    if (event.getEntity() instanceof AbstractArrow a
        && a.shotFromCrossbow()
        && !event.loadedFromDisk()
        && a.getOwner() instanceof LivingEntity shooter) {
      for (var stack : shooter.getHandSlots())
        if (stack.is(Items.CROSSBOW)) {
          int power = stack.getEnchantmentLevel(POWER_ARROWS);
          if (power > 0) {
            a.setBaseDamage(a.getBaseDamage() + .5 * power + .5);
            break;
          }
        }
    }
    Guard g = of(event.getEntity());
    if (g == null) return;
    Mob m = (Mob) event.getEntity();
    g.equip(m);
    if (g.kind == CATHEDRAL_OF_MERCY) MariaMinionHandler.attach((PathfinderMob) m);
    if (g.kind == SKYTREE
        && (m instanceof Bee || m instanceof net.minecraft.world.entity.monster.Spider)) {
      // Standard bees require anger, spiders normally drop their target in daylight.
      m.targetSelector.removeAllGoals(goal -> true);
      m.targetSelector.addGoal(
          0, new NearestAttackableTargetGoal<>(m, Player.class, 1, true, false, null));
      m.goalSelector.removeAllGoals(
          goal -> goal instanceof net.minecraft.world.entity.ai.goal.MeleeAttackGoal);
      m.goalSelector.addGoal(
          0, new net.minecraft.world.entity.ai.goal.MeleeAttackGoal((PathfinderMob) m, 1.0, true));
    }
    if (g.kind == SILVER_HOLY_CASTLE) m.addTag(Main.ID + ":" + g.id());
    if (g == ARENA_IRON_GOLEM) m.addTag(Main.ID + ":arena_iron_golem");
    if ((g.kind == GOLEM || g == ARENA_IRON_GOLEM) && m instanceof AbstractGolem golem) {
      golem.targetSelector.removeAllGoals(goal -> true);
      golem.targetSelector.addGoal(
          1, new NearestAttackableTargetGoal<>(golem, Player.class, 1, true, false, null));
      golem.targetSelector.addGoal(2, new HurtByTargetGoal(golem));
    }
  }

  @SubscribeEvent
  public static void living(LivingEvent.LivingTickEvent e) {
    if (e.getEntity().level().isClientSide || !(e.getEntity() instanceof Mob m)) return;
    Guard g = of(m);
    if (g != null && m.isAlive()) {
      Zombification.protect(m, g);
      g.maintain(m, m.tickCount % 20 == 0);
    }
  }

  static boolean holy(Entity a) {
    if (a instanceof HolyKnightAliceEntity) return true;
    Guard g = of(a);
    return g == CASTLE_VINDICATOR || g == CASTLE_SKELETON;
  }

  static boolean ally(Entity a, Entity b) {
    if (MariaMinionHandler.ally(a) && MariaMinionHandler.ally(b)) return true;
    if (holy(a) && holy(b)) return true;
    if ((a instanceof MuscleKingEntity && MuscleKingEntity.friend(b))
        || (b instanceof MuscleKingEntity && MuscleKingEntity.friend(a))) return true;
    return a instanceof AbstractGolem
        && b instanceof AbstractGolem
        && of(a) != null
        && of(b) != null;
  }

  @SubscribeEvent
  public static void targeting(LivingChangeTargetEvent e) {
    if (ally(e.getEntity(), e.getNewTarget())) e.setCanceled(true);
  }

  @SubscribeEvent
  public static void protect(LivingAttackEvent e) {
    if (ally(e.getSource().getEntity(), e.getEntity())) e.setCanceled(true);
  }

  @SubscribeEvent
  public static void hit(ProjectileImpactEvent event) {
    if (event.getProjectile() instanceof Snowball ball
        && !ball.level().isClientSide
        && of(ball.getOwner()) == HOSTILE_SNOW_GOLEM
        && event.getRayTraceResult() instanceof EntityHitResult hit) {
      if (!ally(ball.getOwner(), hit.getEntity()))
        hit.getEntity().hurt(ball.damageSources().thrown(ball, ball.getOwner()), 12);
      event.setImpactResult(ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);
      ball.level().broadcastEntityEvent(ball, (byte) 3);
      ball.discard();
    }
  }

  public static boolean towerBee(Entity e) {
    return of(e) == SKYTREE_BEE;
  }

  @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
  public static void toxic(LivingHurtEvent event) {
    if (event.getEntity().level().isClientSide || event.getAmount() <= 0) return;
    Guard g = of(event.getSource().getEntity());
    if (g != null && g.kind == SKYTREE)
      event
          .getEntity()
          .addEffect(new MobEffectInstance(POISON, 200, 6), event.getSource().getEntity());
  }

  @SubscribeEvent
  public static void healing(LivingHealEvent event) {
    if (event.getEntity().hasEffect(Main.HEALING.get())) event.setAmount(event.getAmount() * 3f);
  }
}
