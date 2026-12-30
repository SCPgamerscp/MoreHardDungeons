package mhd;

import com.google.common.collect.*;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = Main.ID)
public final class HolyGear {
  static RegistryObject<Item> item(String key, Supplier<Item> factory) {
    var r = Main.ITEMS.register(key, factory);
    Rewards.GIFTS.put(key, () -> r.get().getDefaultInstance());
    return r;
  }

  static ItemStack unique(Item i) {
    ItemStack stack = new ItemStack(i);
    stack.getOrCreateTag().putBoolean("Unbreakable", true);
    return stack;
  }

  static final RegistryObject<Item> GRAIL =
      item(
          "holy_grail",
          () ->
              new Item(new Item.Properties().rarity(Rarity.RARE)) {
                public void appendHoverText(
                    ItemStack s, Level l, List<Component> t, TooltipFlag f) {
                  t.add(Component.translatable("hint.more_hard_dungeons.grail"));
                }
              });
  static final RegistryObject<Item> SWORD = item("holy_sword_alice", Blade::new);
  static final RegistryObject<Item> CAKE =
      item(
          "holy_cake",
          () ->
              new Item(
                  new Item.Properties()
                      .food(
                          new FoodProperties.Builder()
                              .nutrition(8)
                              .saturationMod(1f)
                              .alwaysEat()
                              .effect(
                                  () -> new MobEffectInstance(MobEffects.REGENERATION, 6000, 9), 1)
                              .effect(
                                  () ->
                                      new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 6000, 3),
                                  1)
                              .build())));
  static final Map<EquipmentSlot, RegistryObject<Item>> SUIT = new EnumMap<>(EquipmentSlot.class);

  static void init() {
    item("holy_grail_altar", () -> new BlockItem(Main.GRAIL_ALTAR.get(), new Item.Properties()));
    for (var t : ArmorItem.Type.values())
      SUIT.put(t.getSlot(), item("holy_knight_" + t.getName(), () -> new Plate(t)));
    Rewards.GIFTS.put(
        "holy_knight_alice_egg",
        () -> {
          ItemStack egg = new ItemStack(Items.VINDICATOR_SPAWN_EGG);
          egg.getOrCreateTagElement("EntityTag").putString("id", Main.ID + ":holy_knight_alice");
          egg.setHoverName(Component.translatable("item.more_hard_dungeons.holy_knight_alice_egg"));
          return egg;
        });
  }

  @SubscribeEvent
  public static void armor(TickEvent.PlayerTickEvent event) {
    Player p = event.player;
    if (event.phase != TickEvent.Phase.END || p.level().isClientSide || !p.isAlive()) return;
    for (var e : SUIT.entrySet()) if (!p.getItemBySlot(e.getKey()).is(e.getValue().get())) return;
    var buff = p.getEffect(MobEffects.DAMAGE_BOOST);
    if (buff == null || buff.getAmplifier() < 9 || buff.getAmplifier() == 9 && buff.endsWithin(2))
      p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 4, 9, true, false, true));
  }

  enum Silver implements ArmorMaterial {
    INSTANCE;

    public int getDurabilityForType(ArmorItem.Type t) {
      return 0;
    }

    public int getDefenseForType(ArmorItem.Type t) {
      return 20;
    }

    public int getEnchantmentValue() {
      return 25;
    }

    public SoundEvent getEquipSound() {
      return SoundEvents.ARMOR_EQUIP_DIAMOND;
    }

    public Ingredient getRepairIngredient() {
      return Ingredient.EMPTY;
    }

    public String getName() {
      return Main.ID + ":holy_knight";
    }

    public float getToughness() {
      return 20;
    }

    public float getKnockbackResistance() {
      return 0;
    }
  }

  static UUID id(EquipmentSlot s) {
    return new UUID(0x411ce427cab33L, 0x42ac0000L + s.ordinal());
  }

  // Identify our modifiers by UUID, also on clients where modifier names are not synced.
  public static double armorValue(AttributeInstance a, double vanilla) {
    if (vanilla < 20
        || a.getAttribute() != Attributes.ARMOR && a.getAttribute() != Attributes.ARMOR_TOUGHNESS)
      return vanilla;
    int n = 0;
    for (EquipmentSlot s : SUIT.keySet()) if (a.getModifier(id(s)) != null) n++;
    if (n == 0) return vanilla;
    double base = a.getBaseValue();
    for (var m : a.getModifiers(AttributeModifier.Operation.ADDITION)) base += m.getAmount();
    double total = base;
    for (var m : a.getModifiers(AttributeModifier.Operation.MULTIPLY_BASE))
      total += base * m.getAmount();
    for (var m : a.getModifiers(AttributeModifier.Operation.MULTIPLY_TOTAL))
      total *= 1 + m.getAmount();
    return Math.max(vanilla, Math.min(80, total));
  }

  static class Plate extends ArmorItem {
    final Multimap<Attribute, AttributeModifier> bonus;

    Plate(Type t) {
      super(Silver.INSTANCE, t, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
      var mod =
          new AttributeModifier(
              id(t.getSlot()), "Holy Knight", 20, AttributeModifier.Operation.ADDITION);
      bonus = ImmutableMultimap.of(Attributes.ARMOR, mod, Attributes.ARMOR_TOUGHNESS, mod);
    }

    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
      return slot == getEquipmentSlot() ? bonus : ImmutableMultimap.of();
    }

    public boolean isDamageable(ItemStack s) {
      return false;
    }

    public ItemStack getDefaultInstance() {
      return unique(this);
    }

    public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
      t.add(Component.translatable("hint.more_hard_dungeons.set"));
    }
  }

  static class Blade extends SwordItem {
    Blade() {
      super(Tiers.NETHERITE, 55, -2.4f, new Item.Properties().rarity(Rarity.EPIC));
    }

    public boolean isDamageable(ItemStack s) {
      return false;
    }

    public ItemStack getDefaultInstance() {
      return unique(this);
    }

    public boolean hurtEnemy(ItemStack s, LivingEntity t, LivingEntity u) {
      return true;
    }

    public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
      t.add(Component.translatable("hint.more_hard_dungeons.blade"));
    }

    public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand hand) {
      if (p.isShiftKeyDown()) {
        p.startUsingItem(hand);
        if (!l.isClientSide) p.playSound(Main.CHARGE.get(), 1, 1);
      } else if (!l.isClientSide) {
        LightArts.wave(p, p.getLookAngle(), false);
        p.getCooldowns().addCooldown(this, 20);
      }
      return InteractionResultHolder.consume(p.getItemInHand(hand));
    }

    public int getUseDuration(ItemStack s) {
      return 400;
    }

    public UseAnim getUseAnimation(ItemStack s) {
      return UseAnim.SPEAR;
    }

    public void onUseTick(Level level, LivingEntity owner, ItemStack s, int left) {
      if (!(owner instanceof Player p) || level.isClientSide) return;
      if (left > 200) {
        if (left % 5 == 0)
          p.displayClientMessage(
              Component.translatable("hint.more_hard_dungeons.charge", (400 - left) / 2), true);
        LightArts.charge(p);
      } else {
        if (left == 200) p.playSound(Main.BEAM.get(), 2, 1);
        LightArts.beam(p, p.getEyePosition(), p.getLookAngle(), 32, 2.6, true);
      }
    }

    public void releaseUsing(ItemStack s, Level l, LivingEntity user, int left) {
      if (user instanceof Player p && left <= 200) p.getCooldowns().addCooldown(this, 400);
    }

    public ItemStack finishUsingItem(ItemStack s, Level l, LivingEntity user) {
      releaseUsing(s, l, user, 0);
      return s;
    }
  }
}
