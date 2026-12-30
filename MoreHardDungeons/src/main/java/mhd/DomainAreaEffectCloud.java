package mhd;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid = Main.ID)
public final class DomainAreaEffectCloud extends AreaEffectCloud {
  private static final EntityDataAccessor<Integer> OWNER =
      SynchedEntityData.defineId(DomainAreaEffectCloud.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Boolean> HARM =
      SynchedEntityData.defineId(DomainAreaEffectCloud.class, EntityDataSerializers.BOOLEAN);
  // Server thread only. Use identity so respawning never transfers a live channel.
  private static final Map<Player, DomainAreaEffectCloud> ACTIVE = new IdentityHashMap<>();
  private static final DustParticleOptions PINK =
      new DustParticleOptions(new Vector3f(1f, .23f, .49f), .85f);
  private static final DustParticleOptions PURPLE =
      new DustParticleOptions(new Vector3f(.6f, .09f, 1f), .85f);
  private static final DustParticleOptions GOLD =
      new DustParticleOptions(new Vector3f(1f, .81f, .38f), .65f);
  private Player caster;
  private ItemStack wand;
  private int slot;
  private InteractionHand hand;

  public DomainAreaEffectCloud(EntityType<? extends DomainAreaEffectCloud> type, Level level) {
    super(type, level);
  }

  @Override
  protected void defineSynchedData() {
    super.defineSynchedData();
    entityData.define(OWNER, -1);
    entityData.define(HARM, false);
  }

  static boolean start(Player p, InteractionHand hand) {
    if (ACTIVE.containsKey(p) || !p.isAlive() || p.isSpectator()) return false;
    var cloud = Main.DOMAIN.get().create(p.level());
    if (cloud == null) return false;
    cloud.caster = p;
    cloud.hand = hand;
    cloud.slot = p.getInventory().selected;
    cloud.wand = p.getItemInHand(hand);
    cloud.setOwner(p);
    cloud.entityData.set(OWNER, p.getId());
    cloud.entityData.set(HARM, DomainExpansionWandItem.mode(cloud.wand) == 1);
    cloud.setPos(p.position());
    cloud.setRadius(DomainExpansionWandItem.radius(cloud.wand));
    cloud.setRadiusPerTick(0);
    cloud.setRadiusOnUse(0);
    cloud.setWaitTime(0);
    if (!p.level().addFreshEntity(cloud)) return false;
    ACTIVE.put(p, cloud);
    return true;
  }

  static void stop(Player p) {
    var cloud = ACTIVE.remove(p);
    if (cloud == null) return;
    cloud.discard();
    p.getCooldowns().addCooldown(Main.DOMAIN_WAND.get(), 10);
  }

  private boolean valid() {
    return caster != null
        && ACTIVE.get(caster) == this
        && !isRemoved()
        && caster.isAlive()
        && !caster.isRemoved()
        && !caster.isSpectator()
        && caster.level() == level()
        && caster.isUsingItem()
        && caster.getUsedItemHand() == hand
        && caster.getInventory().selected == slot
        && caster.getItemInHand(hand) == wand
        && caster.getUseItem() == wand
        && wand.is(Main.DOMAIN_WAND.get());
  }

  @SubscribeEvent
  public static void playerTick(TickEvent.PlayerTickEvent e) {
    if (e.side.isClient() || e.phase != TickEvent.Phase.END) return;
    var cloud = ACTIVE.get(e.player);
    if (cloud != null && !cloud.valid()) {
      stop(e.player);
      if (e.player.getUseItem() == cloud.wand) e.player.stopUsingItem();
    }
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void died(LivingDeathEvent e) {
    if (e.getEntity() instanceof Player p && !p.level().isClientSide) stop(p);
  }

  @SubscribeEvent
  public static void leave(PlayerEvent.PlayerLoggedOutEvent e) {
    stop(e.getEntity());
  }

  @SubscribeEvent
  public static void travel(PlayerEvent.PlayerChangedDimensionEvent e) {
    stop(e.getEntity());
  }

  @Override
  public void tick() {
    // Skip vanilla cloud's 5-tick schedule, shrinking, and area-proportional particles.
    baseTick();
    if (level().isClientSide) {
      if (level().getEntity(entityData.get(OWNER)) instanceof Player owner && owner.isAlive()) {
        setPos(owner.position());
        drawRing();
      }
      return;
    }
    if (!valid()) {
      if (ACTIVE.get(caster) == this) stop(caster);
      else discard();
      return;
    }
    setPos(caster.position());
    boolean harm = entityData.get(HARM);
    double r2 = getRadius() * getRadius();
    for (var target : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox())) {
      if (!valid()) break; // a counter can kill the caster mid-pulse
      double dx = target.getX() - getX(), dz = target.getZ() - getZ();
      if (dx * dx + dz * dz <= r2) apply(target, harm);
    }
  }

  void apply(LivingEntity target, boolean harm) {
    if (!target.isAlive()
        || target.isSpectator()
        || !target.isAffectedByPotions()
        || (harm && target.getUUID().equals(caster.getUUID()))) return;
    // Bypass only hit cooldown for this pulse. Vanilla instant effects still dispatch
    // hurt(), including each boss's defenses, PvP rules, and healing inversion.
    int previous = target.invulnerableTime;
    try {
      target.invulnerableTime = 0;
      (harm ? MobEffects.HARM : MobEffects.HEAL)
          .applyInstantenousEffect(this, caster, target, 4, 1.0);
    } finally {
      target.invulnerableTime = previous;
    }
  }

  private void drawRing() {
    var color = entityData.get(HARM) ? PURPLE : PINK;
    float radius = getRadius();
    int outer = Math.min(64, 10 + (int) radius * 3), inner = Math.min(32, (int) radius * 2);
    for (int i = 0; i < outer + inner; i++) {
      double angle =
          i < outer
              ? (i + tickCount * .13) * 2 * Math.PI / outer
              : random.nextDouble() * 2 * Math.PI;
      double r = i < outer ? radius : Math.sqrt(random.nextDouble()) * radius;
      level()
          .addParticle(
              i < outer && i % 8 == 0 ? GOLD : color,
              getX() + Math.cos(angle) * r,
              getY() + .09 + random.nextDouble() * .11,
              getZ() + Math.sin(angle) * r,
              0,
              .01,
              0);
    }
  }
}
