package mhd.mixin;

import mhd.Rewards;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value = ItemStack.class, remap = false)
abstract class VanillaStacks {
  @Inject(
      method = {"of", "m_41712_"},
      at = @At("HEAD"),
      cancellable = true)
  private static void mhd$legacy(CompoundTag tag, CallbackInfoReturnable<ItemStack> cb) {
    if (tag != null && tag.getString("id").startsWith("more_hard_dungeons:")) {
      ItemStack stack = Rewards.convert(tag);
      if (stack != null) cb.setReturnValue(stack);
    }
  }

  @Inject(
      method = {"getMaxStackSize", "m_41741_"},
      at = @At("HEAD"),
      cancellable = true)
  private void mhd$stack(CallbackInfoReturnable<Integer> ci) {
    Item i = ((ItemStack) (Object) this).getItem();
    if (i == Items.POTION
        || i == Items.TOTEM_OF_UNDYING
        || i == Items.SPLASH_POTION
        || i == Items.LINGERING_POTION
        || i == Items.SUSPICIOUS_STEW
        || i == Items.MUSHROOM_STEW
        || i == Items.RABBIT_STEW
        || i == Items.BEETROOT_SOUP) ci.setReturnValue(64);
  }

  // Special stews remain usable even at full hunger.
  @Inject(
      method = {"use", "m_41682_"},
      at = @At("HEAD"),
      cancellable = true)
  private void mhd$use(
      Level l,
      Player player,
      InteractionHand hand,
      CallbackInfoReturnable<InteractionResultHolder<ItemStack>> ci) {
    ItemStack stack = (ItemStack) (Object) this;
    if (stack.is(Items.SUSPICIOUS_STEW) && stack.hasTag() && stack.getTag().contains("MHDReward"))
      ci.setReturnValue(ItemUtils.startUsingInstantly(l, player, hand));
  }

  @Inject(
      method = {"finishUsingItem", "m_41671_"},
      at = @At("HEAD"),
      cancellable = true)
  private void mhd$one(Level l, LivingEntity user, CallbackInfoReturnable<ItemStack> ci) {
    ItemStack stack = (ItemStack) (Object) this;
    if (!(stack.is(Items.POTION)
        || stack.is(Items.SUSPICIOUS_STEW)
        || stack.is(Items.MUSHROOM_STEW)
        || stack.is(Items.RABBIT_STEW)
        || stack.is(Items.BEETROOT_SOUP))) return;
    boolean swift =
        stack.is(Items.SUSPICIOUS_STEW)
            && stack.hasTag()
            && stack.getTag().getString("MHDReward").equals("swift_soup");
    boolean creative = user instanceof Player p && p.getAbilities().instabuild;
    // Feed the normal item exactly one serving. Returning a bowl must not erase the rest.
    boolean multiple = !creative && stack.getCount() > 1;
    if (!multiple && !swift) return;
    ItemStack serving = multiple ? stack.split(1) : stack;
    ItemStack remainder = serving.getItem().finishUsingItem(serving, l, user);
    // 1.20.1 stew Effects stores duration only, so restore the original Speed IV here.
    if (swift && !l.isClientSide)
      user.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 6000, 3));
    if (multiple && !l.isClientSide && !remainder.isEmpty()) {
      if (user instanceof Player p) {
        if (!p.addItem(remainder)) p.drop(remainder, false);
      } else user.spawnAtLocation(remainder);
    }
    ci.setReturnValue(multiple ? stack : remainder);
  }
}
