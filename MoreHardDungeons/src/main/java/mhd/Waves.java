package mhd;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;

public final class Waves {
  static final short CAP = 18;

  static short count(Guard g) {
    return (short) (g.kind == Kind.WARDEN ? 3 : 9);
  }

  // SpawnData is used by the miniature in the cage, before EntityJoinLevelEvent.
  static void showWeapon(CompoundTag entity, Guard g) {
    if (!g.usesWeapon() || entity.contains("HandItems")) return;
    var hands = new ListTag();
    hands.add(g.weapon().save(new CompoundTag()));
    hands.add(new CompoundTag());
    entity.put("HandItems", hands);
  }

  public static boolean tagged(CompoundTag entity) {
    Guard guard = Guard.IDS.get(entity.getCompound("ForgeData").getString(Guard.TAG));
    return guard != null
        && BuiltInRegistries.ENTITY_TYPE
            .getKey(guard.type)
            .toString()
            .equals(entity.getString("id"));
  }

  private static void resetTemplate(CompoundTag entity) {
    if (!tagged(entity)) return;
    entity.getCompound("ForgeData").remove(Guard.READY);
    Zombification.protectTemplate(entity);
  }

  public static void upgrade(CompoundTag root) {
    CompoundTag entity = root.getCompound("SpawnData").getCompound("entity");
    // Clear stale per-mob initialization flags from old spawners.
    // Apply to existing 1.1.0 cages as well as to every weighted alternative.
    resetTemplate(entity);
    var choices = root.getList("SpawnPotentials", Tag.TAG_COMPOUND);
    for (int i = 0; i < choices.size(); i++) {
      resetTemplate(choices.getCompound(i).getCompound("data").getCompound("entity"));
    }
    String key = entity.getCompound("ForgeData").getString(Guard.TAG);
    if (key.isEmpty()) return;
    Guard g = Guard.IDS.get(key);
    if (g == null
        || !BuiltInRegistries.ENTITY_TYPE.getKey(g.type).toString().equals(entity.getString("id")))
      return;
    if (root.getShort("SpawnCount") != (g.kind == Kind.WARDEN ? 1 : 3)
        || root.getShort("MaxNearbyEntities") != 6) return;
    root.putShort("SpawnCount", count(g));
    root.putShort("MaxNearbyEntities", CAP);
    showWeapon(entity, g);
    for (int i = 0; i < choices.size(); i++) {
      var next = choices.getCompound(i).getCompound("data").getCompound("entity");
      if (key.equals(next.getCompound("ForgeData").getString(Guard.TAG))) showWeapon(next, g);
    }
  }
}
