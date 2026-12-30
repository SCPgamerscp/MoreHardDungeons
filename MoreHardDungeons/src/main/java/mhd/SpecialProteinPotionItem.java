package mhd;

import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class SpecialProteinPotionItem extends Item {
  SpecialProteinPotionItem() {
    super(new Properties().stacksTo(64).rarity(Rarity.EPIC));
  }

  @Override
  public void appendHoverText(
      ItemStack stack,
      Level level,
      java.util.List<net.minecraft.network.chat.Component> lines,
      TooltipFlag flag) {
    for (var effect : java.util.List.of(MobEffects.DAMAGE_RESISTANCE, MobEffects.DAMAGE_BOOST)) {
      lines.add(
          net.minecraft.network.chat.Component.translatable(effect.getDescriptionId())
              .append(" 50 (5:00)")
              .withStyle(net.minecraft.ChatFormatting.BLUE));
    }
  }

  @Override
  public UseAnim getUseAnimation(ItemStack stack) {
    return UseAnim.DRINK;
  }

  @Override
  public int getUseDuration(ItemStack stack) {
    return 32;
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand h) {
    return ItemUtils.startUsingInstantly(level, p, h);
  }

  @Override
  public SoundEvent getDrinkingSound() {
    return SoundEvents.GENERIC_DRINK;
  }

  @Override
  public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
    if (!level.isClientSide) {
      user.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 6000, 49));
      user.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 6000, 49));
    }
    if (user instanceof Player p && p.getAbilities().instabuild) return stack;
    stack.shrink(1);
    ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
    if (stack.isEmpty()) return bottle;
    if (!level.isClientSide && (!(user instanceof Player p) || !p.addItem(bottle)))
      user.spawnAtLocation(bottle);
    return stack;
  }
}
