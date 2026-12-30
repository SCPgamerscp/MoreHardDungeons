package mhd;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;

@Mod.EventBusSubscriber(modid = Main.ID)
public final class DomainClouds {
  public static final String CASTER = Main.ID + ":domain_caster";
  static final int HEAL_COLOR = 0xff3b7d;
  static final int HARM_COLOR = 0x9917ff;
  static final int MAX_PARTICLES = 180;

  record Sync(int cloudId, int ownerId) {}

  private record Channel(
      AreaEffectCloud cloud,
      Player caster,
      ItemStack wand,
      int slot,
      InteractionHand hand,
      boolean harm) {}

  // Server thread only. Use identity so respawning never transfers a live channel.
  private static final Map<Player, Channel> ACTIVE = new IdentityHashMap<>();
  private static final Map<AreaEffectCloud, Channel> BY_CLOUD = new IdentityHashMap<>();
  // Client thread only. Maps tracked vanilla AreaEffectCloud IDs to their channeling player ID.
  private static final Map<Integer, Integer> CLIENT_OWNERS = new HashMap<>();

  static void setup() {
    Entry.CH
        .messageBuilder(Sync.class, 4, NetworkDirection.PLAY_TO_CLIENT)
        .encoder((m, b) -> b.writeInt(m.cloudId()).writeInt(m.ownerId()))
        .decoder(b -> new Sync(b.readInt(), b.readInt()))
        .consumerMainThread(
            (m, c) -> {
              if (m.ownerId() < 0) CLIENT_OWNERS.remove(m.cloudId());
              else CLIENT_OWNERS.put(m.cloudId(), m.ownerId());
            })
        .add();
  }

  static boolean start(Player p, InteractionHand hand) {
    if (ACTIVE.containsKey(p) || !p.isAlive() || p.isSpectator()) return false;
    var wand = p.getItemInHand(hand);
    boolean harm = DomainExpansionWandItem.mode(wand) == 1;
    var cloud = new AreaEffectCloud(p.level(), p.getX(), p.getY(), p.getZ());
    cloud.setOwner(p);
    cloud.setRadius(DomainExpansionWandItem.radius(wand));
    cloud.setRadiusPerTick(0f);
    cloud.setRadiusOnUse(0f);
    cloud.setDurationOnUse(0);
    cloud.setWaitTime(0);
    cloud.setDuration(20);
    cloud.addEffect(new MobEffectInstance(harm ? MobEffects.HARM : MobEffects.HEAL, 1, 4));
    cloud.setFixedColor(harm ? HARM_COLOR : HEAL_COLOR);
    cloud.getPersistentData().putUUID(CASTER, p.getUUID());
    var channel = new Channel(cloud, p, wand, p.getInventory().selected, hand, harm);
    ACTIVE.put(p, channel);
    BY_CLOUD.put(cloud, channel);
    if (!p.level().addFreshEntity(cloud)) {
      ACTIVE.remove(p, channel);
      BY_CLOUD.remove(cloud, channel);
      return false;
    }
    return true;
  }

  static void stop(Player p) {
    var channel = ACTIVE.remove(p);
    if (channel == null) return;
    BY_CLOUD.remove(channel.cloud(), channel);
    channel.cloud().discard();
    p.getCooldowns().addCooldown(Main.DOMAIN_WAND.get(), 10);
  }

  private static boolean valid(Channel c) {
    var caster = c.caster();
    return ACTIVE.get(caster) == c
        && !c.cloud().isRemoved()
        && caster.isAlive()
        && !caster.isRemoved()
        && !caster.isSpectator()
        && caster.level() == c.cloud().level()
        && caster.isUsingItem()
        && caster.getUsedItemHand() == c.hand()
        && caster.getInventory().selected == c.slot()
        && caster.getItemInHand(c.hand()) == c.wand()
        && caster.getUseItem() == c.wand()
        && c.wand().is(Main.DOMAIN_WAND.get());
  }

  public static boolean tick(AreaEffectCloud cloud) {
    if (cloud.getType() != EntityType.AREA_EFFECT_CLOUD) return false;
    if (cloud.level().isClientSide) {
      Integer ownerId = CLIENT_OWNERS.get(cloud.getId());
      if (ownerId == null) return false;
      cloud.baseTick();
      if (cloud.level().getEntity(ownerId) instanceof Player owner && owner.isAlive()) {
        cloud.setPos(owner.position());
        spawnParticles(cloud);
      }
      return true;
    }
    var channel = BY_CLOUD.get(cloud);
    if (channel == null) {
      if (!cloud.getPersistentData().hasUUID(CASTER)) return false;
      // Clean up orphaned domain clouds restored from chunk saves.
      cloud.discard();
      return true;
    }
    cloud.baseTick();
    if (!valid(channel)) {
      if (ACTIVE.get(channel.caster()) == channel) stop(channel.caster());
      else {
        BY_CLOUD.remove(cloud, channel);
        cloud.discard();
      }
      return true;
    }
    cloud.setPos(channel.caster().position());
    double r2 = (double) cloud.getRadius() * cloud.getRadius();
    for (var target :
        cloud.level().getEntitiesOfClass(LivingEntity.class, cloud.getBoundingBox())) {
      if (!valid(channel)) break; // a counter can kill the caster mid-pulse
      double dx = target.getX() - cloud.getX(), dz = target.getZ() - cloud.getZ();
      if (dx * dx + dz * dz <= r2) apply(cloud, channel.caster(), target, channel.harm());
    }
    return true;
  }

  static void apply(AreaEffectCloud cloud, Player caster, LivingEntity target, boolean harm) {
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
          .applyInstantenousEffect(cloud, caster, target, 4, 1.0);
    } finally {
      target.invulnerableTime = previous;
    }
  }

  private static void spawnParticles(AreaEffectCloud cloud) {
    float radius = cloud.getRadius();
    if (radius <= 0f) return;
    var particle = cloud.getParticle();
    boolean tinted = particle.getType() == ParticleTypes.ENTITY_EFFECT;
    int color = cloud.getColor();
    double cr = (color >> 16 & 255) / 255.0;
    double cg = (color >> 8 & 255) / 255.0;
    double cb = (color & 255) / 255.0;
    var rng = cloud.level().random;
    int vanillaCount = Mth.ceil((float) Math.PI * radius * radius);
    int total = Math.min(vanillaCount, MAX_PARTICLES);
    // When capped at larger radii, reserve part of the budget for the outer edge so
    // the boundary remains readable up to radius 32.
    int rim = vanillaCount > MAX_PARTICLES ? Math.min(64, Math.max(16, (int) (radius * 2f))) : 0;
    for (int i = 0; i < total; i++) {
      double angle;
      double r;
      if (i < rim) {
        angle = (i + rng.nextDouble()) * (Math.PI * 2.0) / rim;
        r = radius;
      } else {
        angle = rng.nextDouble() * (Math.PI * 2.0);
        r = Math.sqrt(rng.nextDouble()) * radius;
      }
      double x = cloud.getX() + Math.cos(angle) * r;
      double y = cloud.getY();
      double z = cloud.getZ() + Math.sin(angle) * r;
      double dx = tinted ? cr : (0.5 - rng.nextDouble()) * 0.15;
      double dy = tinted ? cg : 0.01;
      double dz = tinted ? cb : (0.5 - rng.nextDouble()) * 0.15;
      cloud.level().addAlwaysVisibleParticle(particle, x, y, z, dx, dy, dz);
    }
  }

  @SubscribeEvent
  public static void startTracking(PlayerEvent.StartTracking e) {
    if (e.getTarget() instanceof AreaEffectCloud cloud
        && e.getEntity() instanceof ServerPlayer sp
        && sp.connection != null) {
      var channel = BY_CLOUD.get(cloud);
      if (channel != null)
        Entry.CH.send(
            PacketDistributor.PLAYER.with(() -> sp),
            new Sync(cloud.getId(), channel.caster().getId()));
    }
  }

  @SubscribeEvent
  public static void playerTick(TickEvent.PlayerTickEvent e) {
    if (e.side.isClient() || e.phase != TickEvent.Phase.END) return;
    var channel = ACTIVE.get(e.player);
    if (channel != null && !valid(channel)) {
      stop(e.player);
      if (e.player.getUseItem() == channel.wand()) e.player.stopUsingItem();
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

  @SubscribeEvent
  public static void entityLeave(EntityLeaveLevelEvent e) {
    if (e.getLevel().isClientSide && e.getEntity() instanceof AreaEffectCloud)
      CLIENT_OWNERS.remove(e.getEntity().getId());
  }

  @SubscribeEvent
  public static void levelUnload(LevelEvent.Unload e) {
    if (e.getLevel().isClientSide()) CLIENT_OWNERS.clear();
  }

  @SubscribeEvent
  public static void stopping(ServerStoppingEvent e) {
    ACTIVE.clear();
    BY_CLOUD.clear();
  }
}
