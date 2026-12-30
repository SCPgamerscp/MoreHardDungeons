package mhd;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

/** One roster per summoner across dimensions. Unloaded animals retain their slots. */
@Mod.EventBusSubscriber(modid = Main.ID)
public final class MariaFlock extends SavedData {
  private static final String KEY = Main.ID + "_maria_flocks";

  private static final class Roster {
    int perKind = 10;
    final Map<UUID, Guard> members = new LinkedHashMap<>();

    int count(Guard g) {
      return Collections.frequency(members.values(), g);
    }
  }

  private final Map<UUID, Roster> owners = new HashMap<>();

  static MariaFlock get(ServerLevel l) {
    return l.getServer()
        .overworld()
        .getDataStorage()
        .computeIfAbsent(MariaFlock::load, MariaFlock::new, KEY);
  }

  static MariaFlock load(CompoundTag nbt) {
    MariaFlock data = new MariaFlock();
    for (Tag tag : nbt.getList("Flocks", Tag.TAG_COMPOUND)) {
      CompoundTag t = (CompoundTag) tag;
      Roster flock = new Roster();
      flock.perKind = t.getBoolean("NoMercy") ? 10 : 3;
      for (Tag member : t.getList("Members", Tag.TAG_COMPOUND)) {
        var entry = (CompoundTag) member;
        var g = Guard.IDS.get(entry.getString("Guard"));
        if (g != null && g.kind == Kind.CATHEDRAL_OF_MERCY)
          flock.members.put(entry.getUUID("Id"), g);
      }
      if (!flock.members.isEmpty()) data.owners.put(t.getUUID("Owner"), flock);
    }
    return data;
  }

  @Override
  public CompoundTag save(CompoundTag nbt) {
    ListTag flocks = new ListTag();
    owners.forEach(
        (owner, flock) -> {
          if (flock.members.isEmpty()) return;
          CompoundTag t = new CompoundTag();
          t.putUUID("Owner", owner);
          t.putBoolean("NoMercy", flock.perKind == 10);
          ListTag members = new ListTag();
          flock.members.forEach(
              (id, g) -> {
                CompoundTag entry = new CompoundTag();
                entry.putUUID("Id", id);
                entry.putString("Guard", g.id());
                members.add(entry);
              });
          t.put("Members", members);
          flocks.add(t);
        });
    nbt.put("Flocks", flocks);
    return nbt;
  }

  private static UUID owner(Entity e) {
    if (!(e instanceof Mob m) || !m.getPersistentData().hasUUID(MariaMinionHandler.OWNER))
      return null;
    var g = Guard.of(m);
    return g != null && g.kind == Kind.CATHEDRAL_OF_MERCY
        ? m.getPersistentData().getUUID(MariaMinionHandler.OWNER)
        : null;
  }

  // Old saves have the owner tag but no roster. Adopt those summons as they load.
  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void join(EntityJoinLevelEvent e) {
    if (!(e.getLevel() instanceof ServerLevel l)) return;
    var mob = e.getEntity();
    var id = owner(mob);
    if (id == null || !mob.isAlive()) return;
    var data = get(l);
    var flock = data.owners.computeIfAbsent(id, k -> new Roster());
    if (flock.members.containsKey(mob.getUUID())) return;
    var g = Guard.of(mob);
    if (flock.count(g) >= flock.perKind) {
      e.setCanceled(true);
      return;
    }
    flock.members.put(mob.getUUID(), g);
    data.setDirty();
  }

  @SubscribeEvent
  public static void leave(EntityLeaveLevelEvent e) {
    if (!(e.getLevel() instanceof ServerLevel l)) return;
    var mob = e.getEntity();
    var reason = mob.getRemovalReason();
    if (reason == null || !reason.shouldDestroy()) return;
    var id = owner(mob);
    if (id == null) return;
    var data = get(l);
    var flock = data.owners.get(id);
    if (flock != null && flock.members.remove(mob.getUUID()) != null) {
      if (flock.members.isEmpty()) data.owners.remove(id);
      data.setDirty();
    }
  }

  private static Entity loaded(ServerLevel level, UUID id) {
    for (var l : level.getServer().getAllLevels()) {
      var e = l.getEntity(id);
      if (e != null) return e;
    }
    return null;
  }

  // Keep the oldest living members when the boss drops back to normal.
  // Remove excess without loot. Do not load distant chunks to do this.
  void reconcile(ServerLevel l, NunMariaEntity boss) {
    var flock = owners.get(boss.getUUID());
    if (flock == null) return;
    int limit = boss.isNoMercyMode() ? 10 : 3;
    if (flock.perKind != limit) {
      flock.perKind = limit;
      setDirty();
    }
    var kept = new EnumMap<Guard, Integer>(Guard.class);
    var recall = new ArrayList<Entity>();
    var it = flock.members.entrySet().iterator();
    while (it.hasNext()) {
      var member = it.next();
      var e = loaded(l, member.getKey());
      if (e != null && (!e.isAlive() || !boss.getUUID().equals(owner(e)))) {
        it.remove();
        setDirty();
        continue;
      }
      if (kept.merge(member.getValue(), 1, Integer::sum) > limit) {
        it.remove();
        setDirty();
        if (e != null) recall.add(e);
      }
    }
    recall.forEach(Entity::discard);
  }

  List<Guard> missing(ServerLevel l, NunMariaEntity boss) {
    reconcile(l, boss);
    var flock = owners.computeIfAbsent(boss.getUUID(), k -> new Roster());
    flock.perKind = boss.isNoMercyMode() ? 10 : 3;
    var result = new ArrayList<Guard>();
    for (int slot = 0; slot < flock.perKind; slot++)
      for (var g : Guard.BY_KIND.get(Kind.CATHEDRAL_OF_MERCY))
        if (slot >= flock.count(g)) result.add(g);
    return result;
  }
}
