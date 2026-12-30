package mhd.mixin;

import mhd.Guard;
import net.minecraft.world.entity.animal.Bee;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value = Bee.class, remap = false)
abstract class BeeStinger {
  // Prevent both the post-sting timer and the loss of the stinger, including on the hit tick.
  @Inject(
      method = {"setHasStung", "m_27925_"},
      at = @At("HEAD"),
      cancellable = true)
  private void mhd$sting(boolean stung, CallbackInfo ci) {
    if (stung && Guard.towerBee((Bee) (Object) this)) ci.cancel();
  }

  @Inject(
      method = {"wantsToEnterHive", "m_27866_"},
      at = @At("HEAD"),
      cancellable = true)
  private void mhd$hive(CallbackInfoReturnable<Boolean> ci) {
    if (Guard.towerBee((Bee) (Object) this)) ci.setReturnValue(false);
  }
}
