package mhd;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.Level;

public final class PotionWandItem extends Item {
  static final String MODE = "WandMode";
  private static final String KEY = "item.more_hard_dungeons.potion_wand.";
  private static final ChatFormatting[] COLORS = {
    ChatFormatting.LIGHT_PURPLE, ChatFormatting.RED, ChatFormatting.DARK_PURPLE, ChatFormatting.BLUE
  };

  public PotionWandItem() {
    super(new Item.Properties().durability(100000).rarity(Rarity.EPIC));
  }

  @Override
  public boolean isEnchantable(ItemStack stack) {
    return true;
  }

  @Override
  public int getEnchantmentValue() {
    return 15;
  }

  @Override
  public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment e) {
    return e == Enchantments.UNBREAKING
        || e == Enchantments.MENDING
        || super.canApplyAtEnchantingTable(stack, e);
  }

  static int mode(ItemStack stack) {
    return stack.hasTag() ? stack.getTag().getInt(MODE) & 3 : 0;
  }

  private static Component status(int mode) {
    return Component.translatable(KEY + "mode", Component.translatable(KEY + mode))
        .withStyle(COLORS[mode]);
  }

  @Override
  public void appendHoverText(ItemStack s, Level level, List<Component> text, TooltipFlag flag) {
    text.add(status(mode(s)));
    text.add(Component.translatable(KEY + "fire").withStyle(ChatFormatting.AQUA));
    text.add(Component.translatable(KEY + "cycle").withStyle(ChatFormatting.YELLOW));
    text.add(Component.translatable(KEY + "safe").withStyle(ChatFormatting.GREEN));
    text.add(Component.translatable(KEY + "linger").withStyle(ChatFormatting.GRAY));
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
    ItemStack stack = p.getItemInHand(hand);
    int mode = mode(stack);
    if (p.isShiftKeyDown()) {
      if (!level.isClientSide) {
        int next = (mode + 1) & 3;
        stack.getOrCreateTag().putInt(MODE, next);
        p.displayClientMessage(status(next), true);
        level.playSound(
            null,
            p.blockPosition(),
            SoundEvents.AMETHYST_BLOCK_CHIME,
            SoundSource.PLAYERS,
            .7f,
            .9f + .18f * next);
      }
    } else {
      if (p.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
      if (!level.isClientSide) {
        var shot = WandPotions.launch(p, mode);
        if (!level.addFreshEntity(shot)) return InteractionResultHolder.fail(stack);
        level.playSound(
            null,
            p.blockPosition(),
            SoundEvents.SPLASH_POTION_THROW,
            SoundSource.PLAYERS,
            .65f,
            1.15f);
        stack.hurtAndBreak(1, p, u -> u.broadcastBreakEvent(hand));
        p.getCooldowns().addCooldown(this, 10);
      }
    }
    return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
  }
}
