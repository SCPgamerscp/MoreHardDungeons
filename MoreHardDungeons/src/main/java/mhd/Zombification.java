package mhd;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraftforge.event.entity.living.LivingConversionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Only the two living dungeon variants are protected. A spawned zoglin remains a zoglin. */
@Mod.EventBusSubscriber(modid = Main.ID)
public final class Zombification {
  static final String IMMUNE = "IsImmuneToZombification";

  private Zombification() {}

  static void protect(Mob mob, Guard guard) {
    // The vanilla setter updates synchronized data only when the value changes.
    if (guard == Guard.PIGLIN_BERSERK && mob instanceof Piglin pig)
      pig.setImmuneToZombification(true);
    if (guard == Guard.HOGLIN_BERSERK && mob instanceof Hoglin hog)
      hog.setImmuneToZombification(true);
  }

  static void protectTemplate(CompoundTag entity) {
    String key = entity.getCompound("ForgeData").getString(Guard.TAG);
    if (key.isEmpty()) return;
    Guard g = Guard.IDS.get(key);
    if (g != Guard.PIGLIN_BERSERK && g != Guard.HOGLIN_BERSERK) return;
    if (!BuiltInRegistries.ENTITY_TYPE.getKey(g.type).toString().equals(entity.getString("id")))
      return;
    entity.putBoolean(IMMUNE, true);
    entity.putInt("TimeInOverworld", 0);
  }

  public static boolean block(LivingEntity source, EntityType<?> target) {
    if (source.level().isClientSide) return false;
    if (target != EntityType.ZOMBIFIED_PIGLIN && target != EntityType.ZOGLIN) return false;
    Guard g = Guard.of(source);
    if (!((g == Guard.PIGLIN_BERSERK && target == EntityType.ZOMBIFIED_PIGLIN)
        || (g == Guard.HOGLIN_BERSERK && target == EntityType.ZOGLIN))) return false;
    protect((Mob) source, g);
    return true;
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void beforeConversion(LivingConversionEvent.Pre event) {
    if (block(event.getEntity(), event.getOutcome())) {
      event.setConversionTimer(0);
      event.setCanceled(true);
    }
  }
}
