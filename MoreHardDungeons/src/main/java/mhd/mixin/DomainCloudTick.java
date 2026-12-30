package mhd.mixin;

import mhd.DomainClouds;
import net.minecraft.world.entity.AreaEffectCloud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AreaEffectCloud.class, remap = false)
abstract class DomainCloudTick {
  @Inject(
      method = {"tick", "m_8119_"},
      at = @At("HEAD"),
      cancellable = true)
  private void mhd$domainTick(CallbackInfo ci) {
    if (DomainClouds.tick((AreaEffectCloud) (Object) this)) ci.cancel();
  }
}
