package mhd.mixin;

import mhd.Waves;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SpawnerBlockEntity.class, remap = false)
abstract class SpawnerUpgrade {
  @Inject(
      method = {"load", "m_142466_"},
      at = @At("HEAD"))
  private void mhd$upgrade(CompoundTag nbt, CallbackInfo ci) {
    Waves.upgrade(nbt);
  }
}
