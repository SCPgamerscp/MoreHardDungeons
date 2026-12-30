package mhd.mixin;

import mhd.Zombification;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Direct calls to Mob.convertTo bypass Forge's pre-conversion event. */
@Mixin(value = Mob.class, remap = false)
abstract class GuardConversion {
  @Inject(
      method = {
        "convertTo(Lnet/minecraft/world/entity/EntityType;Z)Lnet/minecraft/world/entity/Mob;",
        "m_21406_(Lnet/minecraft/world/entity/EntityType;Z)Lnet/minecraft/world/entity/Mob;"
      },
      at = @At("HEAD"),
      cancellable = true)
  private void mhd$blockZombification(
      EntityType<?> target, boolean keepEquipment, CallbackInfoReturnable<Mob> ci) {
    if (Zombification.block((Mob) (Object) this, target)) ci.setReturnValue(null);
  }
}
