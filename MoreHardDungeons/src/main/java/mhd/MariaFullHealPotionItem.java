package mhd;

import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = Main.ID)
public final class MariaFullHealPotionItem extends Item {
  MariaFullHealPotionItem() {
    super(new Properties().stacksTo(64).rarity(Rarity.EPIC));
  }

  @Override
  public void appendHoverText(
      ItemStack stack,
      Level level,
      java.util.List<net.minecraft.network.chat.Component> lines,
      TooltipFlag flag) {
    lines.add(
        net.minecraft.network.chat.Component.translatable(
                "item.more_hard_dungeons.maria_full_heal_potion.desc")
            .withStyle(net.minecraft.ChatFormatting.BLUE));
  }

  static void restore(LivingEntity e) {
    e.setHealth(e.getMaxHealth());
    e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 3600, 3));
  }

  @net.minecraftforge.eventbus.api.SubscribeEvent
  public static void playerTick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
    var p = event.player;
    if (event.phase != net.minecraftforge.event.TickEvent.Phase.END
        || p.level().isClientSide
        || !p.isAlive()
        || p.tickCount % 20 != 0) return;
    applyCross(p);
  }

  static void applyCross(Player p) {
    int count = 0;
    for (var s : p.getInventory().items) if (s.is(Main.CROSS.get())) count += s.getCount();
    var off = p.getOffhandItem();
    if (off.is(Main.CROSS.get())) count += off.getCount();
    if (count > 0) {
      p.heal(3f * count);
      p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 3, true, false, true));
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
    if (!level.isClientSide) restore(user);
    if (user instanceof Player p && p.getAbilities().instabuild) return stack;
    stack.shrink(1);
    ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
    if (stack.isEmpty()) return bottle;
    if (!level.isClientSide && (!(user instanceof Player p) || !p.addItem(bottle)))
      user.spawnAtLocation(bottle);
    return stack;
  }
}
