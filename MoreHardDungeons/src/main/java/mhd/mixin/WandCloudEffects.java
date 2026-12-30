package mhd.mixin;

import mhd.WandPotions;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MobEffect.class, remap = false)
abstract class WandCloudEffects {
  // Filter before instant damage is converted to healing for undead targets.
  @Inject(
      method = {"applyInstantenousEffect", "m_19461_"},
      at = @At("HEAD"),
      cancellable = true)
  private void mhd$protectCaster(
      Entity direct, Entity owner, LivingEntity target, int amp, double scale, CallbackInfo ci) {
    if ((Object) this == MobEffects.HARM
        && direct instanceof AreaEffectCloud cloud
        && cloud.getPersistentData().hasUUID(WandPotions.CASTER)
        && cloud.getPersistentData().getUUID(WandPotions.CASTER).equals(target.getUUID()))
      ci.cancel();
  }

  // Only clouds from the wand deliver a full strength instant effect.
  @ModifyVariable(
      method = {"applyInstantenousEffect", "m_19461_"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0)
  private double mhd$fullStrength(
      double scale, Entity direct, Entity owner, LivingEntity target, int amp, double original) {
    return direct instanceof AreaEffectCloud cloud
            && cloud.getPersistentData().hasUUID(WandPotions.CASTER)
        ? 1.0
        : scale;
  }
}
