package mhd;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.*;
import net.minecraftforge.registries.*;

public final class WandLoot extends LootModifier {
  static final DeferredRegister<Codec<? extends IGlobalLootModifier>> SERIALIZERS =
      DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Main.ID);
  static final RegistryObject<Codec<WandLoot>> CODEC =
      SERIALIZERS.register(
          "potion_wand",
          () ->
              RecordCodecBuilder.create(
                  instance -> codecStart(instance).apply(instance, WandLoot::new)));

  private WandLoot(LootItemCondition[] conditions) {
    super(conditions);
  }

  @Override
  public Codec<? extends IGlobalLootModifier> codec() {
    return CODEC.get();
  }

  @Override
  protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
    var id = ctx.getQueriedLootTableId();
    if (id != null && id.getNamespace().equals("minecraft") && id.getPath().startsWith("chests/")) {
      if (ctx.getRandom().nextFloat() < .30f) loot.add(new ItemStack(Main.WAND.get()));
      if (ctx.getRandom().nextFloat() < .30f) loot.add(new ItemStack(Main.DOMAIN_WAND.get()));
    }
    return loot;
  }
}
