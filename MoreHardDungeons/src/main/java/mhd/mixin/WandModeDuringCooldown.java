package mhd.mixin;

import mhd.PotionWandItem;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ServerPlayerGameMode.class, remap = false)
abstract class WandModeDuringCooldown {
  // Vanilla returns before Item.use during cooldown. Permit cycling only, leaving the timer intact.
  @Inject(
      method = {"useItem", "m_6261_"},
      at = @At("HEAD"),
      cancellable = true)
  private void mhd$cycle(
      ServerPlayer p,
      Level level,
      ItemStack stack,
      InteractionHand hand,
      CallbackInfoReturnable<InteractionResult> ci) {
    if ((stack.getItem() instanceof PotionWandItem
            || stack.getItem() instanceof mhd.DomainExpansionWandItem)
        && !p.isSpectator()
        && p.isShiftKeyDown()
        && p.getItemInHand(hand) == stack
        && p.getCooldowns().isOnCooldown(stack.getItem()))
      ci.setReturnValue(stack.getItem().use(level, p, hand).getResult());
  }
}
