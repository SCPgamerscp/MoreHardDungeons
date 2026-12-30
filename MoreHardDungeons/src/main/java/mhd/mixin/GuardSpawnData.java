package mhd.mixin;

import mhd.Waves;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = EntityType.class, remap = false)
abstract class GuardSpawnData {
  // Forge Entity.load retains the ForgeData reference. Never write a mob's runtime flags
  // back into the template shared by every spawn in a wave.
  @ModifyVariable(
      method = {"loadEntityRecursive", "m_20645_"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0)
  private static CompoundTag mhd$isolate(CompoundTag data) {
    return data.contains("ForgeData", 10) && Waves.tagged(data) ? data.copy() : data;
  }
}
