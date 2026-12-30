package mhd;

import static mhd.LightArts.*;
import static mhd.LightArts.Shape.*;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class HolyKnightAliceEntity extends Monster implements GeoEntity {
  enum Action {
    NONE("idle", 0, 0, 0, 0),
    SLASH("attack_slash", 20, 0, 4.5, 20),
    IAI("attack_iai", 25, 4, 12, 70),
    PARRY("parry_stance", 35, 0, 6, 100),
    WAVE("attack_wave", 20, 5, 20, 50),
    CROSS("attack_cross", 28, 5, 20, 80),
    THRUST("attack_thrust", 26, 5, 14, 80),
    RAIN("attack_rain", 40, 6, 24, 120),
    RAY("attack_beam", 35, 6, 22, 110),
    RING("attack_ring", 30, 0, 12, 100),
    FALL("attack_pillar", 35, 4, 24, 110),
    TEMPEST("tempest_charge", 140, 0, 8, 200),
    VICTORY("excalibur_charge", 400, 0, 32, 400),
    COUNTER("parry_counter", 12, 0, 0, 0),
    DRINK("drink_potion", 35, 0, 0, 0),
    BLINK("blink", 6, 0, 0, 0);
    final String clip;
    final int duration, cd;
    final double near, far;

    Action(String clip, int duration, double near, double far, int cd) {
      this.clip = clip;
      this.duration = duration;
      this.near = near;
      this.far = far;
      this.cd = cd;
    }
  }

  static EntityDataAccessor<Integer> data() {
    return SynchedEntityData.defineId(HolyKnightAliceEntity.class, EntityDataSerializers.INT);
  }

  static final EntityDataAccessor<Integer> POTIONS = data(),
      STATE = data(),
      FRAME = data(),
      BLINK_CD = data(),
      ABSENT = data();
  static final Action[] ACTIONS = Action.values();
  final int[] cooldown = new int[ACTIONS.length];
  final ServerBossEvent bar =
      new ServerBossEvent(
          Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_20);
  final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
  static final int REST_TICKS = 60, CHARGE_TICKS = 200, DRINK_TICKS = 35;
  static final double BEAM_LENGTH = 32, BEAM_RADIUS = 2.6;
  int recovery;
  Vec3 aim = new Vec3(0, 0, 1), mark = Vec3.ZERO, origin = Vec3.ZERO;
  boolean reset = true, resumeBeam;
  UUID rival;

  public HolyKnightAliceEntity(EntityType<? extends HolyKnightAliceEntity> type, Level level) {
    super(type, level);
    setPersistenceRequired();
    xpReward = 350;
    setMaxUpStep(1.1f);
    updateBar();
  }

  static AttributeSupplier.Builder attributes() {
    return Monster.createMonsterAttributes()
        .add(Attributes.MAX_HEALTH, 1000)
        .add(Attributes.ARMOR, 25)
        .add(Attributes.ARMOR_TOUGHNESS, 20)
        .add(Attributes.MOVEMENT_SPEED, .42)
        .add(Attributes.FOLLOW_RANGE, 64)
        .add(Attributes.KNOCKBACK_RESISTANCE, 1);
  }

  protected void defineSynchedData() {
    super.defineSynchedData();
    entityData.define(POTIONS, 64);
    entityData.define(STATE, 0);
    entityData.define(FRAME, 0);
    entityData.define(BLINK_CD, 0);
    entityData.define(ABSENT, 0);
  }

  int potions() {
    return entityData.get(POTIONS);
  }

  int frame() {
    return entityData.get(FRAME);
  }

  Action action() {
    return ACTIONS[entityData.get(STATE)];
  }

  public boolean isDrinkingPotion() {
    return action() == Action.DRINK;
  }

  public boolean isParryStance() {
    return action() == Action.PARRY;
  }

  boolean charging() {
    return action() == Action.VICTORY && frame() < CHARGE_TICKS;
  }

  boolean needsHeal() {
    return isAlive() && potions() > 0 && getHealth() <= getMaxHealth() * .3f;
  }

  public boolean removeWhenFarAway(double d) {
    return false;
  }

  void updateBar() {
    bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
    var name =
        Component.translatable("boss.more_hard_dungeons.potions", getDisplayName(), potions());
    int seconds = warningSeconds();
    if (seconds > 0) {
      String key = resumeBeam ? "alice_drinking" : "alice_charge";
      name.append(
          Component.translatable("boss.more_hard_dungeons." + key, seconds)
              .withStyle(
                  seconds <= 3
                      ? net.minecraft.ChatFormatting.RED
                      : net.minecraft.ChatFormatting.GOLD));
    } else if (action() == Action.VICTORY && frame() > CHARGE_TICKS) {
      name.append(
          Component.translatable("boss.more_hard_dungeons.alice_firing")
              .withStyle(net.minecraft.ChatFormatting.RED));
    }
    bar.setName(name);
  }

  // Derive the warning from the same saved clock that controls the first damaging tick.
  int warningSeconds() {
    if (isDrinkingPotion() && resumeBeam) return (DRINK_TICKS - frame() + 19) / 20;
    if (charging()) return (CHARGE_TICKS - frame() + 19) / 20;
    return 0;
  }

  void showPath() {
    // The damage test expands each entity AABB by BEAM_RADIUS. Project the swept
    // square onto the floor, including the extra width when firing diagonally.
    var end = origin.add(aim.scale(BEAM_LENGTH));
    flash(this, LINE, origin, end, .042, 6);
    Vec3 start = origin.add(0, .09 - getBbHeight() * .55, 0);
    Vec3 stop = new Vec3(end.x, start.y, end.z);
    double dx = Math.copySign(BEAM_RADIUS, aim.x);
    double dz = Math.copySign(BEAM_RADIUS, aim.z);
    Vec3[] corners = {
      start.add(-dx, 0, -dz),
      start.add(dx, 0, -dz),
      stop.add(dx, 0, -dz),
      stop.add(dx, 0, dz),
      stop.add(-dx, 0, dz),
      start.add(-dx, 0, dz)
    };
    for (int i = 0; i < corners.length; i++) {
      var p = corners[i];
      var q = corners[(i + 1) % corners.length];
      if (p.distanceToSqr(q) > .0001)
        flash(this, LINE, p, q, warningSeconds() <= 3 ? .095 : .055, 6);
    }
  }

  public void stopSeenByPlayer(ServerPlayer p) {
    super.stopSeenByPlayer(p);
    bar.removePlayer(p);
  }

  public void onRemovedFromWorld() {
    bar.removeAllPlayers();
    super.onRemovedFromWorld();
  }

  public void die(DamageSource src) {
    super.die(src);
    if (!isAlive()) {
      bar.removeAllPlayers();
      entityData.set(STATE, 0);
    }
  }

  protected void tickDeath() {
    if (++deathTime >= 60 && !level().isClientSide && !isRemoved()) {
      level().broadcastEntityEvent(this, (byte) 60);
      remove(RemovalReason.KILLED);
    }
  }

  protected void dropCustomDeathLoot(DamageSource src, int looting, boolean player) {
    super.dropCustomDeathLoot(src, looting, player);
    spawnAtLocation(HolyGear.SWORD.get().getDefaultInstance());
    for (var item : HolyGear.SUIT.values()) spawnAtLocation(item.get().getDefaultInstance());
    for (int i = 0; i < 5; i++) spawnAtLocation(new ItemStack(HolyGear.CAKE.get(), 64));
  }

  static void put(CompoundTag t, String k, Vec3 v) {
    t.putDouble(k + "X", v.x);
    t.putDouble(k + "Y", v.y);
    t.putDouble(k + "Z", v.z);
  }

  static Vec3 get(CompoundTag t, String k) {
    return new Vec3(t.getDouble(k + "X"), t.getDouble(k + "Y"), t.getDouble(k + "Z"));
  }

  public void addAdditionalSaveData(CompoundTag t) {
    super.addAdditionalSaveData(t);
    t.putInt("PotionCount", potions());
    t.putInt("AttackState", action().ordinal());
    t.putInt("AttackTick", frame());
    t.putInt("BlinkCooldown", entityData.get(BLINK_CD));
    t.putInt("OutOfCombatTicks", entityData.get(ABSENT));
    t.putBoolean("Reset", reset);
    t.putInt("Recovery", recovery);
    t.putBoolean("AliceFixedCast", true);
    t.putIntArray("Cooldowns", cooldown);
    t.putBoolean("ResumeBeam", resumeBeam);
    put(t, "Aim", aim);
    put(t, "Mark", mark);
    put(t, "Origin", origin);
    if (getTarget() != null) t.putUUID("Rival", getTarget().getUUID());
    else if (rival != null) t.putUUID("Rival", rival);
  }

  public void readAdditionalSaveData(CompoundTag t) {
    super.readAdditionalSaveData(t);
    if (!t.contains("PotionCount")) return;
    entityData.set(POTIONS, Mth.clamp(t.getInt("PotionCount"), 0, 64));
    entityData.set(STATE, Mth.clamp(t.getInt("AttackState"), 0, ACTIONS.length - 1));
    entityData.set(FRAME, Mth.clamp(t.getInt("AttackTick"), 0, action().duration));
    entityData.set(BLINK_CD, t.getInt("BlinkCooldown"));
    entityData.set(ABSENT, t.getInt("OutOfCombatTicks"));
    reset = t.getBoolean("Reset");
    recovery = t.getInt("Recovery");
    var cd = t.getIntArray("Cooldowns");
    System.arraycopy(cd, 0, cooldown, 0, Math.min(cd.length, cooldown.length));
    resumeBeam = t.getBoolean("ResumeBeam");
    aim = get(t, "Aim");
    mark = get(t, "Mark");
    origin = get(t, "Origin");
    // 1.4.0 only saved the last aim, never the beam origin. Never reuse an old dash origin.
    if (!t.getBoolean("AliceFixedCast")) {
      if (action() == Action.VICTORY || resumeBeam) origin = center(this);
      if (action() == Action.NONE && recovery > 0) recovery += REST_TICKS - 7;
    }
    rival = t.hasUUID("Rival") ? t.getUUID("Rival") : null;
    updateBar();
  }

  static boolean direct(DamageSource src) {
    return src.getEntity() instanceof LivingEntity
        && src.getDirectEntity() == src.getEntity()
        && !src.is(DamageTypeTags.IS_PROJECTILE)
        && !src.is(DamageTypeTags.IS_EXPLOSION)
        && !src.is(DamageTypeTags.WITCH_RESISTANT_TO)
        && !src.is(DamageTypes.THORNS)
        && !src.is(DamageTypes.SONIC_BOOM)
        && !src.is(DamageTypes.MAGIC)
        && !src.is(DamageTypes.INDIRECT_MAGIC);
  }

  float limited(DamageSource src, float amount) {
    return Math.min(getMaxHealth() * .1f, amount * (direct(src) ? 1 : .01f));
  }

  public boolean hurt(DamageSource src, float amount) {
    if (src.is(DamageTypes.GENERIC_KILL)) return super.hurt(src, amount);
    if (!isAlive()
        || isDrinkingPotion()
        || Guard.holy(src.getEntity())
        || amount <= 0
        || level().isClientSide) return false;
    LivingEntity attacker = src.getEntity() instanceof LivingEntity e && valid(this, e) ? e : null;
    if (attacker != null) {
      reset = false;
      entityData.set(ABSENT, 0);
      setTarget(attacker);
      if (isParryStance() || action() != Action.VICTORY && random.nextFloat() < .25f) {
        playSound(Main.PARRY.get(), 1.8f, 1.5f);
        spark(this, getEyePosition(), 18);
        // Keep the defensive roll, but never chain a counter or gap closer into the respite.
        if (recovery > 0 || action() == Action.COUNTER) return false;
        begin(Action.COUNTER);
        face(attacker);
        if (distanceToSqr(attacker) > 16) blink(attacker);
        flash(this, LINE, center(this), center(attacker), .22, 5);
        applyHolyTrueDamage(attacker, false);
        return false;
      }
    }
    boolean ok = super.hurt(src, limited(src, amount));
    if (ok) {
      updateBar();
      if (needsHeal() && !charging()) drink();
    }
    return ok;
  }

  static final ThreadLocal<LivingEntity> STRIKE = new ThreadLocal<>();

  public static boolean bypass(LivingEntity victim, DamageSource src) {
    return STRIKE.get() == victim && src.getEntity() instanceof HolyKnightAliceEntity;
  }

  void applyHolyTrueDamage(LivingEntity target, boolean rapid) {
    if (level().isClientSide || !valid(this, target) || !rapid && target.invulnerableTime > 10)
      return;
    if (target instanceof MuscleKingEntity k && k.isDrinkingProtein()) return;
    var source = damageSources().mobAttack(this);
    if (target instanceof NunMariaEntity maria) {
      if (rapid) maria.invulnerableTime = 0;
      maria.hurt(source, maria.getMaxHealth() * .2f);
      return;
    }
    var old = STRIKE.get();
    STRIKE.set(target);
    try {
      target.invulnerableTime = rapid ? 0 : 20;
      float damage = target.getMaxHealth() * .20f;
      float hp = target.getHealth() - damage;
      target.setLastHurtByMob(this);
      target.getCombatTracker().recordDamage(source, damage);
      target.setHealth(hp < .0001f ? 0 : hp);
      target.hurtTime = 10;
      level().broadcastDamageEvent(target, source);
      if (target.getHealth() <= 0) target.die(source);
      else if (target instanceof MuscleKingEntity k) {
        k.setTarget(this);
        k.updateBar();
      }
    } finally {
      if (old == null) STRIKE.remove();
      else STRIKE.set(old);
    }
  }

  static Vec3 center(LivingEntity e) {
    return e.position().add(0, e.getBbHeight() * .55, 0);
  }

  static Vec3 flat(Vec3 d) {
    var n = new Vec3(d.x, 0, d.z).normalize();
    return n.lengthSqr() < .1 ? new Vec3(0, 0, 1) : n;
  }

  void face(LivingEntity e) {
    aim = center(e).subtract(center(this)).normalize();
    if (aim.lengthSqr() < .1) aim = flat(getLookAngle());
    rotate();
  }

  void rotate() {
    float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
    setYRot(yaw);
    setYHeadRot(yaw);
    yBodyRot = yaw;
  }

  boolean relocate(Vec3 at) {
    for (int dy : new int[] {0, 1, -1, 2, -2}) {
      var p = at.add(0, dy, 0);
      var box = getBoundingBox().move(p.subtract(position()));
      if (!level().hasChunkAt(BlockPos.containing(p))
          || !level().getWorldBorder().isWithinBounds(box)
          || !level().noCollision(this, box)
          || level().noCollision(this, box.move(0, -.9, 0))) continue;
      var old = center(this);
      teleportTo(p.x, p.y, p.z);
      flash(this, LINE, old, center(this), .18, 6);
      spark(this, old, 8);
      spark(this, center(this), 8);
      return true;
    }
    return false;
  }

  boolean blink(LivingEntity t) {
    Vec3 rear = flat(t.getLookAngle()).scale(-2.4);
    for (int i = 0; i < 8; i++)
      if (relocate(t.position().add(rear.yRot(i * Mth.PI / 4)))) {
        face(t);
        playSound(SoundEvents.ENDERMAN_TELEPORT, 1, 1.6f);
        return true;
      }
    return false;
  }

  void begin(Action m) {
    entityData.set(STATE, m.ordinal());
    entityData.set(FRAME, 0);
    if (m == Action.VICTORY) {
      // choose() has faced the target once. Both the origin and aim stay fixed through healing.
      origin = center(this);
      if (aim.lengthSqr() < .001) aim = flat(getLookAngle());
      showPath();
    }
    updateBar();
    cooldown[m.ordinal()] = m.cd;
    getNavigation().stop();
    setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
    if (m == Action.DRINK) playSound(SoundEvents.GENERIC_DRINK, 1, 1);
    if (m == Action.TEMPEST || m == Action.VICTORY) playSound(Main.CHARGE.get(), 2, 1);
  }

  void drink() {
    resumeBeam = action() == Action.VICTORY && frame() == CHARGE_TICKS;
    if (!resumeBeam && action() != Action.NONE) recovery = REST_TICKS;
    begin(Action.DRINK);
  }

  void finish() {
    if (action() == Action.DRINK) recovery = Math.max(recovery, 7);
    else if (action() != Action.NONE) recovery = REST_TICKS;
    begin(Action.NONE);
  }

  void choose(LivingEntity t) {
    if (t == null) return;
    double d = distanceTo(t);
    face(t);
    if (d >= 15 && entityData.get(BLINK_CD) <= 0 && cooldown[1] == 0) {
      if (blink(t)) {
        entityData.set(BLINK_CD, 80);
        begin(Action.BLINK);
        return;
      }
    }
    var options = new ArrayList<Action>();
    for (var m : ACTIONS)
      if (m.cd > 0 && d >= m.near && d <= m.far && cooldown[m.ordinal()] == 0) options.add(m);
    if (!options.isEmpty()) begin(options.get(random.nextInt(options.size())));
    else if (d > 2) getNavigation().moveTo(t, 1.2);
  }

  void absence(boolean near) {
    if (near) {
      reset = false;
      entityData.set(ABSENT, 0);
    } else if (!reset) {
      int n = entityData.get(ABSENT) + 1;
      entityData.set(ABSENT, n);
      if (n >= 100) {
        reset = true;
        resumeBeam = false;
        setHealth(getMaxHealth());
        entityData.set(POTIONS, Math.min(64, potions() + 2));
        updateBar();
        finish();
        setTarget(null);
        rival = null;
      }
    }
  }

  public void tick() {
    super.tick();
    if (!(level() instanceof ServerLevel l) || !isAlive()) return;
    bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
    if (tickCount % 5 == 1)
      for (var p : l.players()) {
        if (p.isAlive() && distanceToSqr(p) <= 4096) bar.addPlayer(p);
        else bar.removePlayer(p);
      }
    if (isNoAi()) return;
    LivingEntity t = getTarget();
    if (t == null && rival != null && l.getEntity(rival) instanceof LivingEntity v) {
      t = v;
      rival = null;
    }
    var near =
        l.getNearestPlayer(
            getX(), getY(), getZ(), 64, e -> e instanceof Player p && valid(this, p));
    if (!valid(this, t) || distanceToSqr(t) > 4096) t = near;
    if (t != getTarget()) setTarget(t);
    absence(t != null && distanceToSqr(t) <= 2304 || near != null && distanceToSqr(near) <= 2304);
    brain(getTarget());
  }

  void fan(Vec3 from, double range, double halfCos, boolean rapid) {
    var axis = flat(aim);
    flash(this, Shape.SLASH, from.add(0, 1, 0), from.add(axis).add(0, 1, 0), range * .8, 2);
    playSound(Main.CLASH.get(), 1, 1 + random.nextFloat() * .4f);
    for (var e :
        level()
            .getEntitiesOfClass(
                LivingEntity.class, new AABB(from, from).inflate(range), v -> valid(this, v))) {
      var delta = e.position().subtract(from);
      if (delta.lengthSqr() <= range * range
          && Math.abs(delta.y) < 3
          && (delta.horizontalDistanceSqr() < .001 || flat(delta).dot(axis) >= halfCos))
        applyHolyTrueDamage(e, rapid);
    }
  }

  void brain(LivingEntity t) {
    for (int i = 0; i < cooldown.length; i++) if (cooldown[i] > 0) cooldown[i]--;
    if (entityData.get(BLINK_CD) > 0) entityData.set(BLINK_CD, entityData.get(BLINK_CD) - 1);
    if (needsHeal() && !isDrinkingPotion() && !charging()) drink();
    var m = action();
    if (m == Action.NONE) {
      if (recovery > 0 && --recovery > 0) return;
      if (t == null) getNavigation().stop();
      else choose(t);
      return;
    }
    int f = frame() + 1;
    entityData.set(FRAME, f);
    if (t != null
        && (switch (m) {
          case TEMPEST -> f <= 70;
          case VICTORY -> false;
          case RAY -> f <= 12;
          case FALL -> f <= 1;
          case IAI, THRUST -> f <= 10;
          case DRINK -> false;
          default -> true;
        })) face(t);
    else rotate();
    switch (m) {
      case DRINK -> {
        if (recovery > 0) recovery--;
        if (resumeBeam) {
          if (f % 5 == 0) showPath();
          if ((DRINK_TICKS - f) % 20 == 0 && f < DRINK_TICKS) updateBar();
        }
        if (f == DRINK_TICKS) {
          setHealth(getMaxHealth());
          entityData.set(POTIONS, Math.max(0, potions() - 1));
          spark(this, getEyePosition(), 20);
          if (resumeBeam) {
            resumeBeam = false;
            entityData.set(STATE, Action.VICTORY.ordinal());
            entityData.set(FRAME, CHARGE_TICKS);
            updateBar();
            return;
          }
        }
      }
      case BLINK -> {
        if (f == 6) {
          begin(Action.SLASH);
          return;
        }
      }
      case SLASH -> {
        if (f == 3) setDeltaMovement(flat(aim).scale(.38));
        if (f == 6 || f == 17) fan(position(), 4.5, .25, false);
      }
      case IAI, THRUST -> {
        if (f == 10) {
          mark = position().add(aim.scale(t == null ? 10 : Math.min(distanceTo(t), m.far)));
          flash(this, LINE, position().add(0, .08, 0), mark.add(0, .08, 0), .045, 4);
        }
        if (m == Action.THRUST && f >= 12 && f <= 16) {
          if (f == 12) {
            origin = position();
            playSound(Main.CLASH.get(), 1.8f, 1.2f);
          }
          var start = center(this);
          var step =
              flat(aim).scale(Math.min(15, mark.subtract(origin).horizontalDistance() + 1) / 5.);
          move(MoverType.SELF, step);
          Vec3 end = center(this).add(flat(aim).scale(1.25));
          flash(this, LINE, start, end, .27, 5);
          segment(this, start, end, .85, false, null);
        } else if (m == Action.IAI && f == 14) {
          var start = center(this);
          var dir = flat(aim);
          Vec3 end = mark.add(dir.scale(2));
          for (int i = 0; i <= 5; i++) if (relocate(end.add(dir.scale(-i)))) break;
          var hit = mark.add(0, 1, 0).add(dir.scale(2));
          flash(this, LINE, start, hit, .3, 6);
          segment(this, start, hit, 1, false, null);
          playSound(Main.CLASH.get(), 2, 1);
        }
      }
      case PARRY -> {
        if (f % 5 == 0) spark(this, center(this).add(flat(aim)), 2);
      }
      case WAVE -> {
        if (f == 10) wave(this, aim, false);
      }
      case CROSS -> {
        if (f == 8 || f == 19) wave(this, aim, f == 8);
      }
      case RAIN -> {
        if (f == 1) mark = t == null ? position() : t.position();
        if (f <= 28 && f % 3 == 1) {
          for (int i = 0; i < 4; i++) {
            double angle = (f * 7 + i) * 2.4, r = i == 0 ? 0 : 2 + random.nextDouble() * 5;
            Vec3 p = mark.add(Math.cos(angle) * r, 11, Math.sin(angle) * r);
            sword(this, p, new Vec3(0, -1.2, 0), 11);
          }
        }
      }
      case RAY -> {
        if (f == 13) playSound(Main.BEAM.get(), 1, 1.4f);
        if (f >= 13 && f <= 32) {
          Vec3 dir = aim.yRot((float) ((22.5 - f) * .10));
          beam(this, center(this).add(dir.scale(1.6)), dir, 21, .67, false);
        }
      }
      case RING -> {
        if (f == 10 || f == 18)
          for (int i = 0; i < 24; i++) {
            var dir = new Vec3(0, 0, 1).yRot((float) ((i + (f == 10 ? 0 : .5)) * Math.PI / 12));
            sword(this, center(this), dir.scale(1.15), 13);
          }
      }
      case FALL -> {
        if (f == 1) {
          mark = t == null ? position() : t.position();
          flash(this, GLYPH, mark.add(0, .07, 0), mark.add(0, .07, 1), 3, 20);
        }
        if (f == 21) {
          playSound(Main.BEAM.get(), 1, 1.3f);
          flash(this, BEAM, mark, mark.add(0, 25, 0), 3, 12);
          for (var e :
              level()
                  .getEntitiesOfClass(
                      LivingEntity.class,
                      new AABB(mark, mark.add(0, 25, 0)).inflate(3),
                      e -> valid(this, e)))
            if (e.position().subtract(mark).horizontalDistanceSqr() <= 9)
              applyHolyTrueDamage(e, false);
        }
      }
      case TEMPEST -> {
        if (f <= 100 && f % 4 == 0) charge(this);
        if (f == 70) {
          origin = position();
          aim = flat(aim);
          flash(this, FAN, origin.add(0, .08, 0), origin.add(aim).add(0, .08, 0), 8, 71);
        }
        if (f > 100 && (f - 101) % 4 == 0) fan(origin, 8, .5, true);
      }
      case VICTORY -> {
        if (f <= CHARGE_TICKS) {
          if (f % 20 == 0 && f < CHARGE_TICKS) updateBar();
          if (f % 5 == 0) showPath();
          if (f % 2 == 0) charge(this);
          if (f == CHARGE_TICKS && needsHeal()) {
            drink();
            return;
          }
        } else {
          if (f == CHARGE_TICKS + 1) {
            updateBar();
            playSound(Main.BEAM.get(), 3, .9f);
          }
          beam(this, origin, aim, BEAM_LENGTH, BEAM_RADIUS, true);
        }
      }
      default -> {}
    }
    if (f >= m.duration) finish();
  }

  public AnimatableInstanceCache getAnimatableInstanceCache() {
    return cache;
  }

  String expression() {
    if (isDeadOrDying()) return "defeat";
    if (hurtTime > 6) return "pain";
    return switch (action()) {
      case DRINK -> "smile";
      case COUNTER -> "smug";
      case VICTORY -> frame() <= 200 ? "pray" : "rage";
      case TEMPEST -> frame() <= 100 ? "angry" : "battle";
      case PARRY -> "cold";
      case NONE, BLINK -> "normal";
      default -> "battle";
    };
  }

  String motion(boolean moving) {
    if (isDeadOrDying()) return "death";
    return switch (action()) {
      case NONE -> moving ? "walk" : "idle";
      case TEMPEST -> frame() > 100 ? "tempest_rush" : action().clip;
      case VICTORY -> frame() > 200 ? "excalibur_fire" : action().clip;
      default -> action().clip;
    };
  }

  public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    controllers.add(
        new AnimationController<HolyKnightAliceEntity>(
            this,
            "face",
            0,
            s -> s.setAndContinue(RawAnimation.begin().thenLoop("face." + expression()))));
    controllers.add(
        new AnimationController<HolyKnightAliceEntity>(
            this,
            "action",
            1,
            s -> {
              String name = motion(s.isMoving());
              var clip = RawAnimation.begin();
              switch (name) {
                case "idle",
                        "walk",
                        "tempest_rush",
                        "tempest_charge",
                        "excalibur_charge",
                        "excalibur_fire",
                        "parry_stance" ->
                    clip.thenLoop(name);
                case "death" -> clip.thenPlayAndHold(name);
                default -> clip.thenPlay(name);
              }
              return s.setAndContinue(clip);
            }));
  }
}
