package mhd;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class NunMariaEntity extends Monster implements GeoEntity {
  // Store timers, not independent booleans. A reload in the middle of drinking
  // can neither duplicate a potion nor leave the entity permanently invulnerable.
  enum Clock {
    POTIONS("PotionCount", 100),
    DRINK("DrinkTicks", 35),
    CAST("CastTicks", 32),
    THROW("ThrowTicks", 8),
    PHASE("PhaseTicks", 30),
    BLINK("BlinkTicks", 8),
    TELEPORT_CD("TeleportCooldown", 100),
    SUMMON_CD("SummonCooldown", 400),
    THROW_CD("ThrowCooldown", 50),
    ABSENT("OutOfCombatTicks", 100);
    final String key;
    final int max;

    Clock(String key, int max) {
      this.key = key;
      this.max = max;
    }
  }

  static final Clock[] CLOCKS = Clock.values();
  static final EnumMap<Clock, EntityDataAccessor<Integer>> FIELDS = new EnumMap<>(Clock.class);

  static {
    for (Clock c : CLOCKS)
      FIELDS.put(c, SynchedEntityData.defineId(NunMariaEntity.class, EntityDataSerializers.INT));
  }

  final ServerBossEvent bar =
      new ServerBossEvent(
          Component.empty(), BossEvent.BossBarColor.PINK, BossEvent.BossBarOverlay.NOTCHED_20);
  final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
  boolean reset = true, announced;
  UUID rival;
  private boolean syncFlock = true;

  public NunMariaEntity(EntityType<? extends NunMariaEntity> type, Level l) {
    super(type, l);
    setPersistenceRequired();
    xpReward = 350;
    setMaxUpStep(1.1f);
    updateBar();
  }

  static AttributeSupplier.Builder attributes() {
    return Monster.createMonsterAttributes()
        .add(Attributes.MAX_HEALTH, 1000)
        .add(Attributes.ARMOR, 20)
        .add(Attributes.ARMOR_TOUGHNESS, 20)
        .add(Attributes.MOVEMENT_SPEED, .25)
        .add(Attributes.FOLLOW_RANGE, 64);
  }

  @Override
  protected void defineSynchedData() {
    super.defineSynchedData();
    for (Clock c : CLOCKS) entityData.define(FIELDS.get(c), c == Clock.POTIONS ? 100 : 0);
  }

  int get(Clock c) {
    return entityData.get(FIELDS.get(c));
  }

  void set(Clock c, int n) {
    entityData.set(FIELDS.get(c), Mth.clamp(n, 0, c.max));
  }

  void start(Clock c) {
    set(c, c.max);
  }

  public int potions() {
    return get(Clock.POTIONS);
  }

  public boolean isNoMercyMode() {
    return potions() <= 10;
  }

  public boolean isDrinkingPotion() {
    return get(Clock.DRINK) > 0;
  }

  public boolean isThrowingPotion() {
    return get(Clock.THROW) > 0;
  }

  @Override
  public boolean removeWhenFarAway(double d) {
    return false;
  }

  @Override
  public void addAdditionalSaveData(CompoundTag t) {
    super.addAdditionalSaveData(t);
    for (Clock c : CLOCKS) t.putInt(c.key, get(c));
    t.putBoolean("NoMercyAnnounced", announced);
    t.putBoolean("HasReset", reset);
    var id = getTarget() != null ? getTarget().getUUID() : rival;
    if (id != null) t.putUUID("Rival", id);
  }

  @Override
  public void readAdditionalSaveData(CompoundTag t) {
    super.readAdditionalSaveData(t);
    syncFlock = true;
    for (Clock c : CLOCKS) if (t.contains(c.key)) set(c, t.getInt(c.key));
    announced = t.getBoolean("NoMercyAnnounced");
    reset = !t.contains("HasReset") || t.getBoolean("HasReset");
    rival = t.hasUUID("Rival") ? t.getUUID("Rival") : null;
    updateBar();
  }

  // A named vanilla spawn egg passes its own display component to the entity.
  // Keep player-assigned names and clear only our exact, untranslated egg label.
  @Override
  public void setCustomName(Component name) {
    if (name != null && Component.translatable("item.more_hard_dungeons.nun_maria_egg").equals(name))
      name = null;
    super.setCustomName(name);
  }

  void updateBar() {
    bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
    bar.setColor(isNoMercyMode() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PINK);
    bar.setName(
        Component.translatable(
            "boss.more_hard_dungeons." + (isNoMercyMode() ? "no_mercy" : "maria"),
            getDisplayName(),
            potions()));
  }

  @Override
  public void stopSeenByPlayer(ServerPlayer p) {
    super.stopSeenByPlayer(p);
    bar.removePlayer(p);
  }

  @Override
  public void onRemovedFromWorld() {
    bar.removeAllPlayers();
    super.onRemovedFromWorld();
  }

  @Override
  public void die(DamageSource s) {
    super.die(s);
    if (!isAlive()) {
      bar.removeAllPlayers();
      set(Clock.THROW, 0);
      set(Clock.DRINK, 0);
    }
  }

  @Override
  protected void tickDeath() {
    if (++deathTime >= 50 && !level().isClientSide && !isRemoved()) {
      level().broadcastEntityEvent(this, (byte) 60);
      remove(RemovalReason.KILLED);
    }
  }

  @Override
  protected void dropCustomDeathLoot(DamageSource s, int loot, boolean player) {
    super.dropCustomDeathLoot(s, loot, player);
    spawnAtLocation(Main.CROSS.get());
    for (int n = 200; n > 0; n -= 64)
      spawnAtLocation(new ItemStack(Main.FULL_HEAL.get(), Math.min(64, n)));
  }

  boolean valid(LivingEntity t) {
    return MariaMinionHandler.enemy(this, t) && distanceToSqr(t) <= 4096;
  }

  @Override
  public boolean hurt(DamageSource s, float damage) {
    if (s.is(DamageTypes.GENERIC_KILL)) return super.hurt(s, damage);
    if (isDrinkingPotion() || MariaMinionHandler.ally(s.getEntity())) return false;
    boolean hit = super.hurt(s, Math.min(damage, getMaxHealth() * .05f));
    if (hit && !level().isClientSide && isAlive()) {
      if (s.getEntity() instanceof LivingEntity attacker && valid(attacker)) setTarget(attacker);
      if (!isNoAi()) tryDrink();
      updateBar();
    }
    return hit;
  }

  void tryDrink() {
    if (getHealth() <= getMaxHealth() * .3f && potions() > 0 && !isDrinkingPotion()) {
      start(Clock.DRINK);
      set(Clock.THROW, 0);
      set(Clock.CAST, 0);
      set(Clock.BLINK, 0);
      getNavigation().stop();
      playSound(Main.DRINK.get(), 1, 1);
    }
  }

  void phase(ServerLevel l) {
    if (!isNoMercyMode() || announced) return;
    announced = true;
    start(Clock.PHASE);
    set(Clock.THROW_CD, Math.min(10, get(Clock.THROW_CD)));
    for (var p : l.players())
      if (distanceToSqr(p) <= 4096) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 50, 15));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.empty()));
        p.connection.send(
            new ClientboundSetTitleTextPacket(
                Component.translatable("boss.more_hard_dungeons.mercy_title")
                    .withStyle(net.minecraft.ChatFormatting.RED)));
      }
    l.sendParticles(
        ParticleTypes.CRIMSON_SPORE, getX(), getY() + 1, getZ(), 140, 1.4, 1.6, 1.4, .08);
    playSound(SoundEvents.BEACON_ACTIVATE, 2, .6f);
  }

  void absence(boolean near) {
    if (near) {
      if (reset && !isNoMercyMode() && get(Clock.THROW_CD) == 0)
        set(Clock.THROW_CD, 40 + random.nextInt(11));
      reset = false;
      set(Clock.ABSENT, 0);
    } else if (!reset) {
      set(Clock.ABSENT, get(Clock.ABSENT) + 1);
      if (get(Clock.ABSENT) >= 100) {
        reset = true;
        setHealth(getMaxHealth());
        set(Clock.POTIONS, potions() + 3);
        if (level() instanceof ServerLevel l) MariaFlock.get(l).reconcile(l, this);
        set(Clock.DRINK, 0);
        set(Clock.THROW, 0);
        set(Clock.CAST, 0);
        set(Clock.PHASE, 0);
        setTarget(null);
        rival = null;
        getNavigation().stop();
        updateBar();
      }
    }
  }

  @Override
  public void tick() {
    super.tick();
    if (!(level() instanceof ServerLevel l) || !isAlive()) return;
    if (syncFlock) {
      MariaFlock.get(l).reconcile(l, this);
      syncFlock = false;
    }
    if (tickCount % 5 == 1) {
      updateBar();
      for (var p : l.players())
        if (p.isAlive() && distanceToSqr(p) <= 4096) bar.addPlayer(p);
        else bar.removePlayer(p);
    }
    if (isNoAi()) return;
    LivingEntity t = getTarget();
    if (t == null && rival != null && l.getEntity(rival) instanceof LivingEntity v) {
      t = v;
      rival = null;
    }
    Player nearby =
        l.getNearestPlayer(getX(), getY(), getZ(), 48, e -> e instanceof Player p && valid(p));
    if (!valid(t)) t = nearby;
    if (t != getTarget()) setTarget(t);
    absence(nearby != null || t != null && distanceToSqr(t) <= 2304);
    brain(l, getTarget());
  }

  void brain(ServerLevel l, LivingEntity t) {
    for (Clock c : CLOCKS)
      if (c != Clock.POTIONS && c != Clock.ABSENT && c != Clock.DRINK && get(c) > 0)
        set(c, get(c) - 1);
    phase(l);
    tryDrink();
    if (isDrinkingPotion()) {
      set(Clock.DRINK, get(Clock.DRINK) - 1);
      if (!isDrinkingPotion()) {
        MariaFullHealPotionItem.restore(this);
        set(Clock.POTIONS, potions() - 1);
        l.sendParticles(ParticleTypes.HEART, getX(), getY() + 1, getZ(), 12, .5, .5, .5, .05);
        phase(l);
        updateBar();
      }
      return;
    }
    if (!valid(t)) {
      getNavigation().stop();
      return;
    }
    getLookControl().setLookAt(t, 90, 90);
    setYRot((float) Math.toDegrees(Math.atan2(getX() - t.getX(), t.getZ() - getZ())));
    setYBodyRot(getYRot());
    if (distanceToSqr(t) >= 256 && get(Clock.TELEPORT_CD) == 0) step(l, t);
    if (distanceToSqr(t) > 144 || !hasLineOfSight(t)) {
      if (tickCount % 10 == 1) getNavigation().moveTo(t, 1);
    } else getNavigation().stop();
    if (get(Clock.SUMMON_CD) == 0) {
      if (summon(l, t)) start(Clock.CAST);
      start(Clock.SUMMON_CD);
    }
    if (get(Clock.THROW_CD) == 0) {
      start(Clock.THROW);
      set(Clock.THROW_CD, isNoMercyMode() ? 10 : 40 + random.nextInt(11));
    }
    if (get(Clock.THROW) == 4) {
      var mix = Main.MIX.get().create(l);
      if (mix != null) {
        mix.launch(this, t);
        l.addFreshEntity(mix);
        playSound(Main.THROW.get(), 1, 1);
      }
    }
  }

  // A pursuit step cannot overshoot the ten-block limit, even on slopes.
  void step(ServerLevel l, LivingEntity t) {
    Vec3 d = t.position().subtract(position()).multiply(1, 0, 1).normalize();
    if (d.lengthSqr() < .5) return;
    for (int dy : new int[] {0, 1, -1, 2, -2}) {
      Vec3 v = d.scale(Math.sqrt(100 - dy * dy)).add(0, dy, 0);
      var box = getBoundingBox().move(v);
      if (!l.hasChunkAt(BlockPos.containing(box.getCenter()))
          || !l.getWorldBorder().isWithinBounds(box)
          || !l.noCollision(this, box)
          || l.containsAnyLiquid(box)
          || !l.getBlockCollisions(this, box.move(0, -.2, 0)).iterator().hasNext()) continue;
      l.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1, getZ(), 24, .4, .6, .4, .06);
      getNavigation().stop();
      teleportTo(getX() + v.x, getY() + v.y, getZ() + v.z);
      start(Clock.TELEPORT_CD);
      start(Clock.BLINK);
      l.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1, getZ(), 24, .4, .6, .4, .06);
      playSound(SoundEvents.ENDERMAN_TELEPORT, 1, 1.4f);
      return;
    }
  }

  boolean summon(ServerLevel l, LivingEntity t) {
    var species = MariaFlock.get(l).missing(l, this);
    int n = species.size();
    if (n == 0) return false;
    playSound(Main.CALL.get(), 1.4f, 1.2f);
    // Prefer separate cells. In tight rooms reuse safe cells to preserve the requested wave size.
    List<BlockPos> sites = new ArrayList<>();
    for (int radius = 2; radius <= 10 && sites.size() < n; radius++) {
      for (int i = 0; i < 8 * radius && sites.size() < n; i++) {
        int a = i % (2 * radius) - radius;
        int x =
            switch (i / (radius * 2)) {
              case 0 -> a;
              case 1 -> radius;
              case 2 -> -a;
              default -> -radius;
            };
        int z =
            switch (i / (radius * 2)) {
              case 0 -> -radius;
              case 1 -> a;
              case 2 -> radius;
              default -> -a;
            };
        var col = blockPosition().offset(x, 0, z);
        if (!l.hasChunkAt(col)) continue;
        for (int y : new int[] {0, 1, -1, 2, -2}) {
          var at = col.above(y);
          if (!l.getBlockState(at.below()).isSolid()) continue;
          var box =
              EntityType.COW
                  .getDimensions()
                  .makeBoundingBox(at.getX() + .5, at.getY(), at.getZ() + .5);
          if (l.getWorldBorder().isWithinBounds(box)
              && l.noCollision(box)
              && !l.containsAnyLiquid(box)) {
            sites.add(at);
            break;
          }
        }
      }
    }
    for (int i = 0; i < n; i++) {
      var at = sites.isEmpty() ? blockPosition() : sites.get(i % sites.size());
      var m = species.get(i).make(l, at, false);
      if (m == null) continue;
      m.getPersistentData().putUUID(MariaMinionHandler.OWNER, getUUID());
      m.setTarget(t);
      if (l.addFreshEntity(m))
        l.sendParticles(
            ParticleTypes.ENCHANT,
            at.getX() + .5,
            at.getY() + .5,
            at.getZ() + .5,
            6,
            .25,
            .3,
            .25,
            .1);
    }
    return true;
  }

  String expression() {
    if (isDeadOrDying()) return "death";
    if (get(Clock.PHASE) > 0) return "awaken";
    if (isNoMercyMode()) return "fallen";
    if (isDrinkingPotion() || get(Clock.CAST) > 0) return "pray";
    if (hurtTime > 6) return "damage";
    if (isThrowingPotion()) return "angry";
    return "default_blink";
  }

  String motion(boolean moving) {
    if (isDeadOrDying()) return "death";
    if (isDrinkingPotion()) return "drink_potion";
    if (get(Clock.PHASE) > 0) return "phase_no_mercy";
    if (get(Clock.BLINK) > 0) return "teleport";
    if (get(Clock.CAST) > 0) return "summon_cast";
    return moving ? "walk" : "idle";
  }

  public AnimatableInstanceCache getAnimatableInstanceCache() {
    return cache;
  }

  public void registerControllers(AnimatableManager.ControllerRegistrar r) {
    r.add(
        new AnimationController<NunMariaEntity>(
            this,
            "face",
            0,
            s -> s.setAndContinue(RawAnimation.begin().thenLoop("face_" + expression()))));
    r.add(
        new AnimationController<NunMariaEntity>(
            this,
            "aura",
            0,
            s ->
                s.setAndContinue(
                    RawAnimation.begin().thenLoop(isNoMercyMode() ? "aura_on" : "aura_off"))));
    r.add(
        new AnimationController<NunMariaEntity>(
            this,
            "body",
            1,
            s -> {
              String name = motion(s.isMoving());
              var a = RawAnimation.begin();
              switch (name) {
                case "walk", "idle" -> a.thenLoop(name);
                case "death" -> a.thenPlayAndHold(name);
                default -> a.thenPlay(name);
              }
              return s.setAndContinue(a);
            }));
    // Throwing is an upper-body overlay. Do not restart the phase transition
    // or summoning animation every half second during No Mercy.
    r.add(
        new AnimationController<NunMariaEntity>(
            this,
            "bottle",
            0,
            s -> {
              if (isThrowingPotion())
                return s.setAndContinue(RawAnimation.begin().thenPlay("throw_potion"));
              s.getController().forceAnimationReset();
              return software.bernie.geckolib.core.object.PlayState.STOP;
            }));
  }
}
