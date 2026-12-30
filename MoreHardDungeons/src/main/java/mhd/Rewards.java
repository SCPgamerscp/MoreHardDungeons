package mhd;

import static net.minecraft.world.item.enchantment.Enchantments.*;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.MissingMappingsEvent;

@Mod.EventBusSubscriber(modid = Main.ID)
public class Rewards {
  static final Map<String, Supplier<ItemStack>> GIFTS = new LinkedHashMap<>();
  static final Set<String> LEGACY = new HashSet<>();

  private static void prize(String name, Item item, String snbt) {
    try {
      var tag = TagParser.parseTag(snbt);
      LEGACY.add(name);
      GIFTS.put(
          name,
          () -> {
            ItemStack s = new ItemStack(item);
            s.setTag(tag.copy());
            return s;
          });
    } catch (Exception e) {
      throw new IllegalArgumentException(name, e);
    }
  }

  public static ItemStack convert(CompoundTag data) {
    String key = data.getString("id");
    if (!key.startsWith(Main.ID + ":")) return null;
    String name = key.substring(Main.ID.length() + 1);
    if (!LEGACY.contains(name)) return null;
    ItemStack out = GIFTS.get(name).get();
    if (data.contains("tag", 10)) out.getOrCreateTag().merge(data.getCompound("tag"));
    out.setCount(data.getByte("Count"));
    return out;
  }

  @SubscribeEvent
  public static void oldIds(MissingMappingsEvent event) {
    for (var entry : event.getMappings(Registries.ITEM, Main.ID))
      if (LEGACY.contains(entry.getKey().getPath())) entry.ignore();
  }

  private static ItemStack egg(Guard g) {
    var base = SpawnEggItem.byId(g.type);
    // Vanilla 1.20.1 has no Illusioner egg. EntityTag.id selects the actual mob.
    ItemStack stack = new ItemStack(base == null ? Items.EVOKER_SPAWN_EGG : base);
    CompoundTag entity = stack.getOrCreateTagElement("EntityTag");
    entity.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(g.type).toString());
    entity.putBoolean("PersistenceRequired", true);
    CompoundTag forge = new CompoundTag();
    forge.putString(Guard.TAG, g.id());
    entity.put("ForgeData", forge);
    Zombification.protectTemplate(entity);
    Waves.showWeapon(entity, g);
    ListTag lore = new ListTag();
    lore.add(
        StringTag.valueOf(
            Component.Serializer.toJson(
                Component.translatable("item." + Main.ID + "." + g.id() + "_egg"))));
    stack.getOrCreateTagElement("display").put("Lore", lore);
    return stack;
  }

  static void book(String key, Enchantment e, int level) {
    GIFTS.put(key, () -> EnchantedBookItem.createForEnchantment(new EnchantmentInstance(e, level)));
  }

  static void init() {
    VanillaPrizes.register(Rewards::prize);
    GIFTS.put("power_bow", Guard::bow);
    GIFTS.put("siege_crossbow", Guard::crossbow);
    GIFTS.put("smite_sword", () -> Guard.enchanted(Items.NETHERITE_SWORD, SMITE, 15));
    GIFTS.put("catacomb_axe", () -> Guard.melee(Items.NETHERITE_AXE));
    GIFTS.put("catacomb_chestplate", () -> Guard.armor(Items.NETHERITE_CHESTPLATE));
    book("bane_30", BANE_OF_ARTHROPODS, 30);
    book("sharpness_25", SHARPNESS, 25);
    book("protection_25", ALL_DAMAGE_PROTECTION, 25);
    GIFTS.put(
        "skytree_sword",
        () ->
            Guard.enchanted(
                Items.NETHERITE_SWORD,
                SHARPNESS,
                25,
                BANE_OF_ARTHROPODS,
                30,
                UNBREAKING,
                20,
                MENDING,
                1));
    GIFTS.put(
        "skytree_axe",
        () ->
            Guard.enchanted(
                Items.NETHERITE_AXE,
                SHARPNESS,
                30,
                BANE_OF_ARTHROPODS,
                25,
                UNBREAKING,
                20,
                MENDING,
                1));
    book("power_20", POWER_ARROWS, 20);
    book("smite_15", SMITE, 15);
    book("sharpness_20", SHARPNESS, 20);
    book("protection_20", ALL_DAMAGE_PROTECTION, 20);
    book("thorns_20", THORNS, 20);
    book("piercing_10", PIERCING, 10);
    for (Guard g : Guard.values()) {

      String id = g.id() + "_egg";
      LEGACY.add(id);
      GIFTS.put(id, () -> egg(g));
    }
  }
}
