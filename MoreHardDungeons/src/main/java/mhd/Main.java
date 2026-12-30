package mhd;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(Main.ID)
public class Main {
  public static final String ID = "more_hard_dungeons";

  public static ResourceLocation key(String path) {
    return new ResourceLocation(ID, path);
  }

  static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
  static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
  static final DeferredRegister<BlockEntityType<?>> BE =
      DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
  static final DeferredRegister<CreativeModeTab> TABS =
      DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
  static final DeferredRegister<SoundEvent> SOUNDS =
      DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
  static final DeferredRegister<StructureType<?>> TYPES =
      DeferredRegister.create(Registries.STRUCTURE_TYPE, ID);
  static final DeferredRegister<StructurePieceType> PIECES =
      DeferredRegister.create(Registries.STRUCTURE_PIECE, ID);
  static final Map<Kind, RegistryObject<Block>> CURSES = new EnumMap<>(Kind.class);
  static final Map<Kind, RegistryObject<SoundEvent>> TRACKS = new EnumMap<>(Kind.class);
  static final RegistryObject<BlockEntityType<Curse.Source>> SOURCE =
      BE.register(
          "curse_source",
          () ->
              BlockEntityType.Builder.of(
                      Curse.Source::new,
                      CURSES.values().stream().map(RegistryObject::get).toArray(Block[]::new))
                  .build(null));
  static final RegistryObject<StructureType<Fortress>> TYPE =
      TYPES.register("fortress", () -> () -> Fortress.CODEC);
  static final RegistryObject<StructurePieceType> PIECE =
      PIECES.register("halls", () -> (ctx, tag) -> new Halls(tag));

  static final RegistryObject<StructurePieceType> TOWER =
      PIECES.register("skytree", () -> (ctx, tag) -> new SkyTree(tag));
  static final DeferredRegister<MobEffect> EFFECTS =
      DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ID);
  static final RegistryObject<MobEffect> HEALING =
      EFFECTS.register(
          "healing_boost", () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x34efac) {});

  static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
  static final RegistryObject<EntityType<MuscleKingEntity>> KING =
      ENTITIES.register(
          "muscle_king",
          () ->
              EntityType.Builder.of(MuscleKingEntity::new, MobCategory.MONSTER)
                  .sized(2.4f, 5.5f)
                  .clientTrackingRange(12)
                  .updateInterval(1)
                  .build(ID + ":muscle_king"));
  static final RegistryObject<Block> ALTAR =
      BLOCKS.register("muscle_summoner", MuscleSummonerBlock::new);
  static final RegistryObject<BlockEntityType<MuscleSummonerBlock.Source>> ALTAR_BE =
      BE.register(
          "muscle_summoner",
          () ->
              BlockEntityType.Builder.of(MuscleSummonerBlock.Source::new, ALTAR.get()).build(null));
  static final RegistryObject<Item> PROTEIN =
      ITEMS.register("special_protein_potion", SpecialProteinPotionItem::new);
  static final RegistryObject<StructurePieceType> ARENA =
      PIECES.register("muscle_arena", () -> (ctx, tag) -> new Arena(tag));
  static final RegistryObject<SoundEvent> ROYAL_MUSIC =
      SOUNDS.register(
          "bgm_muscle_king", () -> SoundEvent.createVariableRangeEvent(key("bgm_muscle_king")));

  private static RegistryObject<SoundEvent> sfx(String name) {
    return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(key(name)));
  }

  static final RegistryObject<SoundEvent> MUSCLE_REFLECT = sfx("muscle_reflect");
  static final RegistryObject<SoundEvent> MUSCLE_ROAR = sfx("muscle_roar");
  static final RegistryObject<SoundEvent> MUSCLE_SONIC = sfx("muscle_sonic");
  static final RegistryObject<SoundEvent> MUSCLE_DRINK = sfx("muscle_drink");
  static final RegistryObject<SoundEvent> MUSCLE_HIT = sfx("muscle_hit");
  static final RegistryObject<SoundEvent> MUSCLE_TELEPORT = sfx("muscle_teleport");

  static final RegistryObject<EntityType<HolyKnightAliceEntity>> ALICE =
      ENTITIES.register(
          "holy_knight_alice",
          () ->
              EntityType.Builder.of(HolyKnightAliceEntity::new, MobCategory.MONSTER)
                  .sized(.85f, 2.35f)
                  .clientTrackingRange(12)
                  .updateInterval(1)
                  .build(ID + ":holy_knight_alice"));
  static final RegistryObject<StructurePieceType> SILVER =
      PIECES.register("silver_holy_castle", () -> (ctx, tag) -> new SilverCastle(tag));
  static final RegistryObject<Block> GRAIL_ALTAR =
      BLOCKS.register("holy_grail_altar", HolyGrailAltarBlock::new);
  static final RegistryObject<SoundEvent> ALICE_MUSIC = sfx("bgm_holy_knight_alice"),
      CLASH = sfx("holy_clash"),
      PARRY = sfx("holy_parry"),
      CHARGE = sfx("holy_charge"),
      BEAM = sfx("holy_beam");

  static final RegistryObject<EntityType<NunMariaEntity>> MARIA =
      ENTITIES.register(
          "nun_maria",
          () ->
              EntityType.Builder.of(NunMariaEntity::new, MobCategory.MONSTER)
                  .sized(.6f, 1.85f)
                  .clientTrackingRange(12)
                  .updateInterval(1)
                  .build(ID + ":nun_maria"));
  static final RegistryObject<EntityType<MariaMixedPotionEntity>> MIX =
      ENTITIES.register(
          "maria_mixed_potion",
          () ->
              EntityType.Builder.<MariaMixedPotionEntity>of(
                      MariaMixedPotionEntity::new, MobCategory.MISC)
                  .sized(.25f, .25f)
                  .clientTrackingRange(6)
                  .updateInterval(2)
                  .build(ID + ":maria_mixed_potion"));
  static final RegistryObject<StructurePieceType> CATHEDRAL =
      PIECES.register("cathedral_of_mercy", () -> (ctx, tag) -> new Cathedral(tag));
  static final RegistryObject<Block> BELL = BLOCKS.register("holy_bell", HolyBellBlock::new);
  static final RegistryObject<Item> CROSS =
      ITEMS.register(
          "holy_cross",
          () ->
              new Item(new Item.Properties().rarity(Rarity.EPIC)) {
                @Override
                public void appendHoverText(
                    ItemStack s,
                    net.minecraft.world.level.Level l,
                    List<Component> text,
                    TooltipFlag flag) {
                  text.add(
                      Component.translatable("item.more_hard_dungeons.holy_cross.desc")
                          .withStyle(net.minecraft.ChatFormatting.GOLD));
                }
              });
  static final RegistryObject<Item> FULL_HEAL =
      ITEMS.register("maria_full_heal_potion", MariaFullHealPotionItem::new);
  static final RegistryObject<SoundEvent> PHASE1 = sfx("bgm_nun_maria_phase1"),
      PHASE2 = sfx("bgm_nun_maria_phase2"),
      RING = sfx("holy_bell"),
      CALL = sfx("maria_summon"),
      THROW = sfx("maria_throw"),
      DRINK = sfx("maria_drink");

  static final RegistryObject<Item> DOMAIN_WAND =
      ITEMS.register("domain_expansion_wand", DomainExpansionWandItem::new);
  static final RegistryObject<EntityType<DomainAreaEffectCloud>> DOMAIN =
      ENTITIES.register(
          "domain_area_effect_cloud",
          () ->
              EntityType.Builder.<DomainAreaEffectCloud>of(
                      DomainAreaEffectCloud::new, MobCategory.MISC)
                  .sized(6f, .5f)
                  .fireImmune()
                  .noSave()
                  .noSummon()
                  .clientTrackingRange(12)
                  .updateInterval(1)
                  .build(ID + ":domain_area_effect_cloud"));
  static final RegistryObject<Item> WAND = ITEMS.register("potion_wand", PotionWandItem::new);

  public Main() {
    Rewards.GIFTS.put("domain_expansion_wand", () -> new ItemStack(DOMAIN_WAND.get()));
    Rewards.GIFTS.put("potion_wand", () -> new ItemStack(WAND.get()));
    ITEMS.register("holy_bell", () -> new BlockItem(BELL.get(), new Item.Properties()));
    Rewards.GIFTS.put("holy_bell", () -> new ItemStack(BELL.get()));
    Rewards.GIFTS.put("holy_cross", () -> new ItemStack(CROSS.get()));
    Rewards.GIFTS.put("maria_full_heal_potion", () -> new ItemStack(FULL_HEAL.get()));
    Rewards.GIFTS.put(
        "nun_maria_egg",
        () -> {
          var stack = new ItemStack(Items.WITCH_SPAWN_EGG);
          stack.getOrCreateTagElement("EntityTag").putString("id", ID + ":nun_maria");
          return stack.setHoverName(
              Component.translatable("item.more_hard_dungeons.nun_maria_egg"));
        });

    HolyGear.init();
    var bus = FMLJavaModLoadingContext.get().getModEventBus();
    software.bernie.geckolib.GeckoLib.initialize();
    WandLoot.SERIALIZERS.register(bus);
    ENTITIES.register(bus);
    bus.addListener(
        (net.minecraftforge.event.entity.EntityAttributeCreationEvent e) -> {
          e.put(KING.get(), MuscleKingEntity.attributes().build());
          e.put(MARIA.get(), NunMariaEntity.attributes().build());
          e.put(ALICE.get(), HolyKnightAliceEntity.attributes().build());
        });
    ITEMS.register("muscle_summoner", () -> new BlockItem(ALTAR.get(), new Item.Properties()));
    Rewards.GIFTS.put("muscle_summoner", () -> new ItemStack(ALTAR.get()));
    Rewards.GIFTS.put("special_protein_potion", () -> new ItemStack(PROTEIN.get()));
    for (Kind k : Kind.values()) {
      if (k == Kind.CATHEDRAL_OF_MERCY) {
        TRACKS.put(k, sfx("bgm_cathedral_of_mercy"));
        continue;
      }
      if (k == Kind.SILVER_HOLY_CASTLE) {
        TRACKS.put(k, sfx("bgm_silver_holy_castle"));
        continue;
      }
      if (k == Kind.MUSCLE_ARENA) {
        TRACKS.put(
            k,
            SOUNDS.register(
                "bgm_muscle_arena",
                () -> SoundEvent.createVariableRangeEvent(key("bgm_muscle_arena"))));
        continue;
      }
      String id = k.id() + "_curse";
      RegistryObject<Block> b = BLOCKS.register(id, () -> new Curse(k));
      CURSES.put(k, b);
      ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties()));
      Rewards.GIFTS.put(id, () -> new ItemStack(b.get()));
      String music = "music." + k.id();
      TRACKS.put(k, SOUNDS.register(music, () -> SoundEvent.createVariableRangeEvent(key(music))));
    }
    Rewards.init();
    TABS.register(
        "dungeons",
        () ->
            CreativeModeTab.builder()
                .title(Component.literal("More Hard Dungeons"))
                .icon(() -> new ItemStack(CURSES.get(Kind.WARDEN).get()))
                .displayItems(
                    (params, out) -> Rewards.GIFTS.values().forEach(s -> out.accept(s.get())))
                .build());
    EFFECTS.register(bus);
    BLOCKS.register(bus);
    ITEMS.register(bus);
    BE.register(bus);
    TABS.register(bus);
    SOUNDS.register(bus);
    TYPES.register(bus);
    PIECES.register(bus);
    Entry.setup();
  }
}
