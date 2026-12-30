package mhd.mixin;

import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value = AnvilMenu.class, remap = false)
abstract class AnvilRules {
  // Only the third 40 is the rejection branch. Retain vanilla rename pricing.
  @ModifyConstant(
      method = {"createResult", "m_6640_"},
      constant = @Constant(intValue = 40, ordinal = 2))
  private int mhd$allowCost(int old) {
    return Integer.MAX_VALUE;
  }

  // SRG production names and official development names, one successful hook per pair.
  @Group(name = "limit", min = 2, max = 2)
  @Redirect(
      method = "createResult",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"),
      require = 0)
  private int mhd$levelDev(Enchantment e) {
    return 255;
  }

  @Group(name = "limit")
  @Redirect(
      method = "m_6640_",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/item/enchantment/Enchantment;m_6586_()I"),
      require = 0)
  private int mhd$level(Enchantment e) {
    return 255;
  }

  @Group(name = "conflicts", min = 1, max = 1)
  @Redirect(
      method = "createResult",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/enchantment/Enchantment;isCompatibleWith(Lnet/minecraft/world/item/enchantment/Enchantment;)Z"),
      require = 0)
  private boolean mhd$compatDev(Enchantment a, Enchantment b) {
    return true;
  }

  @Group(name = "conflicts")
  @Redirect(
      method = "m_6640_",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/enchantment/Enchantment;m_44695_(Lnet/minecraft/world/item/enchantment/Enchantment;)Z"),
      require = 0)
  private boolean mhd$compat(Enchantment a, Enchantment b) {
    return true;
  }

  // Container data uses signed shorts. Keep repeated work representable.
  @Inject(
      method = {"calculateIncreasedRepairCost", "m_39025_"},
      at = @At("HEAD"),
      cancellable = true)
  private static void mhd$prior(int previous, CallbackInfoReturnable<Integer> ci) {
    if (previous >= 5000) ci.setReturnValue(10000);
  }

  @Inject(
      method = {"createResult", "m_6640_"},
      at = @At("RETURN"))
  private void mhd$sync(CallbackInfo ci) {
    AnvilMenu menu = (AnvilMenu) (Object) this;
    if (menu.getCost() > 32767) menu.setMaximumCost(32767);
  }
}
