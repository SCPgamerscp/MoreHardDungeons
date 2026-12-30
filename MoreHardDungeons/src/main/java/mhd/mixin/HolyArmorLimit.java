package mhd.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AttributeInstance.class, remap = false)
abstract class HolyArmorLimit {
  @Inject(
      method = {"calculateValue", "m_22137_"},
      at = @At("RETURN"),
      cancellable = true)
  private void mhd$holy(CallbackInfoReturnable<Double> cb) {
    var a = ((AttributeInstance) (Object) this).getAttribute();
    if (cb.getReturnValueD() >= 20
        && (a == net.minecraft.world.entity.ai.attributes.Attributes.ARMOR
            || a == net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS))
      cb.setReturnValue(
          mhd.HolyGear.armorValue((AttributeInstance) (Object) this, cb.getReturnValueD()));
  }
}
