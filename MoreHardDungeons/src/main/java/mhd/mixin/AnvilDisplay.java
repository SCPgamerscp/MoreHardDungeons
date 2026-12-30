package mhd.mixin;

import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = AnvilScreen.class, remap = false)
abstract class AnvilDisplay {
  @ModifyConstant(
      method = {"renderLabels", "m_280003_"},
      constant = @Constant(intValue = 40))
  private int mhd$displayCost(int old) {
    return Integer.MAX_VALUE;
  }
}
