package mhd.mixin;

import mhd.MuscleKingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LivingEntity.class, remap = false)
abstract class LivingEntityTotemBypassMixin {
  @Inject(
      method = {"checkTotemDeathProtection", "m_21262_"},
      at = @At("HEAD"),
      cancellable = true)
  private void mhd$king(DamageSource source, CallbackInfoReturnable<Boolean> cb) {
    if (mhd.HolyKnightAliceEntity.bypass((LivingEntity) (Object) this, source)
        || MuscleKingEntity.bypass((LivingEntity) (Object) this, source)) cb.setReturnValue(false);
  }
}
