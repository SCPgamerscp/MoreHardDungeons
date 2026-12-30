package mhd;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class DomainExpansionWandItem extends Item implements GeoItem {
  static final String KEY = "item.more_hard_dungeons.domain_expansion_wand.";
  static final int MAX_RADIUS = 32;
  private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

  public DomainExpansionWandItem() {
    super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
  }

  static int radius(ItemStack stack) {
    var tag = stack.getTag();
    return tag == null || !tag.contains("DomainRadius", 3)
        ? 8
        : Mth.clamp(tag.getInt("DomainRadius"), 1, MAX_RADIUS);
  }

  static int mode(ItemStack stack) {
    return stack.hasTag() && stack.getTag().getInt("DomainMode") == 1 ? 1 : 0;
  }

  static void configure(ItemStack stack, int radius, int mode) {
    var tag = stack.getOrCreateTag();
    tag.putInt("DomainRadius", Mth.clamp(radius, 1, MAX_RADIUS));
    tag.putInt("DomainMode", Mth.clamp(mode, 0, 1));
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
    return e.category == EnchantmentCategory.WEAPON || super.canApplyAtEnchantingTable(stack, e);
  }

  @Override
  public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
    return EnchantmentHelper.getEnchantments(book).keySet().stream()
            .anyMatch(e -> e.category == EnchantmentCategory.WEAPON)
        || super.isBookEnchantable(stack, book);
  }

  @Override
  public int getUseDuration(ItemStack stack) {
    return 72000;
  }

  @Override
  public UseAnim getUseAnimation(ItemStack stack) {
    return UseAnim.BOW;
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
    var wand = user.getItemInHand(hand);
    if (user.isShiftKeyDown()) {
      if (user instanceof ServerPlayer player) SyncDomainWandPacket.open(player, hand);
      return InteractionResultHolder.sidedSuccess(wand, level.isClientSide);
    }
    if (user.getCooldowns().isOnCooldown(this) || user.isUsingItem())
      return InteractionResultHolder.fail(wand);
    if (level instanceof ServerLevel server) GeoItem.getOrAssignId(wand, server);
    user.startUsingItem(hand);
    if (!level.isClientSide && (!user.isUsingItem() || !DomainAreaEffectCloud.start(user, hand))) {
      user.stopUsingItem();
      return InteractionResultHolder.fail(wand);
    }
    return InteractionResultHolder.consume(wand);
  }

  @Override
  public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
    if (!level.isClientSide && user instanceof Player player) DomainAreaEffectCloud.stop(player);
  }

  @Override
  public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
    releaseUsing(stack, level, user, 0);
    return stack;
  }

  @Override
  public void appendHoverText(
      ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
    boolean harm = mode(stack) == 1;
    lines.add(
        Component.translatable(KEY + "mode", Component.translatable(KEY + (harm ? "harm" : "heal")))
            .withStyle(harm ? ChatFormatting.DARK_PURPLE : ChatFormatting.LIGHT_PURPLE));
    lines.add(Component.translatable(KEY + "radius", radius(stack)).withStyle(ChatFormatting.AQUA));
    lines.add(Component.translatable(KEY + "hold").withStyle(ChatFormatting.GRAY));
    lines.add(Component.translatable(KEY + "config").withStyle(ChatFormatting.YELLOW));
  }

  @Override
  public AnimatableInstanceCache getAnimatableInstanceCache() {
    return cache;
  }

  @Override
  public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    controllers.add(
        new AnimationController<DomainExpansionWandItem>(
            this, "domain", 1, state -> DomainExpansionWandRenderer.animate(state)));
  }

  @Override
  public void initializeClient(Consumer<IClientItemExtensions> consumer) {
    consumer.accept(
        new IClientItemExtensions() {
          private DomainExpansionWandRenderer renderer;

          @Override
          public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) renderer = new DomainExpansionWandRenderer();
            return renderer;
          }
        });
  }
}
