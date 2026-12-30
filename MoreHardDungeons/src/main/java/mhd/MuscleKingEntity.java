package mhd;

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
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

@Mod.EventBusSubscriber(modid = Main.ID)
public final class MuscleKingEntity extends Monster implements GeoEntity {
  private static final int INHALE_TICKS = 40;
  private static final int CHARGE_TICKS = 40;
  private static final int FIRE_TICK = INHALE_TICKS + CHARGE_TICKS + 1;

  enum Move {
    NONE("idle", 0, 0, 0, 0, 0),
    STRAIGHT("attack_straight", 20, 0, 4.5, 20, 6),
    UPPERCUT("attack_uppercut", 25, 0, 4.5, 80, 4),
    SLAM("attack_slam", 35, 0, 6.5, 100, 4),
    LARIAT("attack_lariat", 30, 4, 12, 100, 4),
    PRESS("attack_body_press", 40, 5, 14, 120, 4),
    RUSH("attack_rush", 100, 0, 5, 180, 4),
    POSE("pose_intimidate", 30, 0, 0, 0, 0),
    SHOULDER("attack_shoulder", 25, 3, 9, 90, 4),
    KICK("attack_dropkick", 28, 5, 11, 90, 4),
    CLAP("attack_clap", 25, 0, 7, 80, 4),
    SONIC("attack_inhale", INHALE_TICKS + CHARGE_TICKS + 30, 0, 18, 240, 5),
    DROP("teleport_drop", 40, 0, 0, 0, 0),
    DRINK("drink_protein", 40, 0, 0, 0, 0),
    WINDUP("rush_windup", 100, 0, 0, 0, 0);
    final String clip;
    final int length, cd, weight;
    final double min, max;

    Move(String clip, int length, double min, double max, int cd, int weight) {
      this.clip = clip;
      this.length = length;
      this.min = min;
      this.max = max;
      this.cd = cd;
      this.weight = weight;
    }
  }

  static final Move[] MOVES = Move.values();

  private static EntityDataAccessor<Integer> number() {
    return SynchedEntityData.defineId(MuscleKingEntity.class, EntityDataSerializers.INT);
  }

  static final EntityDataAccessor<Integer> PROTEIN = number(),
      STATE = number(),
      FRAME = number(),
      TELEPORT = number(),
      ABSENT = number();
  static final EntityDataAccessor<Boolean> DRINKING =
      SynchedEntityData.defineId(MuscleKingEntity.class, EntityDataSerializers.BOOLEAN);
  static final EntityDataAccessor<Optional<BlockPos>> HOME =
      SynchedEntityData.defineId(MuscleKingEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
  final int[] cooldown = new int[MOVES.length];
  int recovery;
  boolean reset, landed;
  Vec3 aim = new Vec3(0, 0, 1);
  final Set<UUID> struck = new HashSet<>();
  final ServerBossEvent bar =
      new ServerBossEvent(
          Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
  final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

  public MuscleKingEntity(EntityType<? extends MuscleKingEntity> type, Level l) {
    super(type, l);
    setPersistenceRequired();
    xpReward = 250;
    setMaxUpStep(1.1f);
    updateBar();
  }

  static AttributeSupplier.Builder attributes() {
    return Monster.createMonsterAttributes()
        .add(Attributes.MAX_HEALTH, 1000)
        .add(Attributes.ARMOR, 30)
        .add(Attributes.ARMOR_TOUGHNESS, 20)
        .add(Attributes.MOVEMENT_SPEED, .38)
        .add(Attributes.KNOCKBACK_RESISTANCE, 1)
        .add(Attributes.FOLLOW_RANGE, 64);
  }

  @Override
  protected void defineSynchedData() {
    super.defineSynchedData();
    entityData.define(PROTEIN, 32);
    entityData.define(STATE, 0);
    entityData.define(FRAME, 0);
    entityData.define(TELEPORT, 0);
    entityData.define(ABSENT, 0);
    entityData.define(DRINKING, false);
    entityData.define(HOME, Optional.empty());
  }

  public void setHome(BlockPos p) {
    entityData.set(HOME, Optional.of(p.immutable()));
  }

  public int proteins() {
    return entityData.get(PROTEIN);
  }

  public boolean isDrinkingProtein() {
    return entityData.get(DRINKING);
  }

  Move move() {
    return MOVES[entityData.get(STATE)];
  }

  int frame() {
    return entityData.get(FRAME);
  }

  @Override
  public boolean removeWhenFarAway(double d) {
    return false;
  }

  @Override
  public boolean causeFallDamage(float d, float f, DamageSource src) {
    return false;
  }

  @Override
  public boolean isAffectedByPotions() {
    return false;
  }

  @Override
  public boolean canBeAffected(MobEffectInstance e) {
    return !e.getEffect().getCategory().equals(MobEffectCategory.HARMFUL) && super.canBeAffected(e);
  }

  @Override
  public boolean isPushable() {
    return false;
  }

  static boolean friend(Entity e) {
    return Guard.of(e) == Guard.ARENA_IRON_GOLEM;
  }

  @Override
  public boolean isAlliedTo(Entity e) {
    return friend(e) || super.isAlliedTo(e);
  }

  @Override
  public void addAdditionalSaveData(CompoundTag t) {
    super.addAdditionalSaveData(t);
    t.putInt("proteinCount", proteins());
    t.putBoolean("isDrinkingProtein", isDrinkingProtein());
    t.putInt("attackState", move().ordinal());
    t.putInt("attackTick", frame());
    if (move() == Move.SONIC) t.putBoolean("SonicHasChargePhase", true);
    t.putInt("teleportCooldown", entityData.get(TELEPORT));
    t.putInt("outOfCombatTicks", entityData.get(ABSENT));
    t.putLong("homePos", entityData.get(HOME).orElse(blockPosition()).asLong());
    t.putBoolean("hasResetSinceLastCombat", reset);
    t.putInt("Recovery", recovery);
    t.putIntArray("Cooldowns", cooldown);
    t.putDouble("AimX", aim.x);
    t.putDouble("AimZ", aim.z);
    t.putBoolean("Landed", landed);
    var hits = new ListTag();
    for (UUID id : struck) hits.add(NbtUtils.createUUID(id));
    t.put("Struck", hits);
  }

  @Override
  public void readAdditionalSaveData(CompoundTag t) {
    super.readAdditionalSaveData(t);
    if (t.contains("proteinCount"))
      entityData.set(PROTEIN, Mth.clamp(t.getInt("proteinCount"), 0, 32));
    int n = Mth.clamp(t.getInt("attackState"), 0, MOVES.length - 1);
    if (t.getBoolean("isDrinkingProtein")) n = Move.DRINK.ordinal();
    entityData.set(STATE, n);
    entityData.set(DRINKING, move() == Move.DRINK);
    int savedFrame = t.getInt("attackTick");
    // A 1.3.2 save beyond inhalation has already fired. Do not fire a second time on reload.
    if (move() == Move.SONIC && savedFrame > INHALE_TICKS && !t.getBoolean("SonicHasChargePhase"))
      savedFrame += CHARGE_TICKS;
    entityData.set(FRAME, Mth.clamp(savedFrame, 0, move().length));
    entityData.set(TELEPORT, Mth.clamp(t.getInt("teleportCooldown"), 0, 100));
    entityData.set(ABSENT, Mth.clamp(t.getInt("outOfCombatTicks"), 0, 100));
    if (t.contains("homePos")) setHome(BlockPos.of(t.getLong("homePos")));
    reset = t.getBoolean("hasResetSinceLastCombat");
    recovery = t.getInt("Recovery");
    int[] old = t.getIntArray("Cooldowns");
    System.arraycopy(old, 0, cooldown, 0, Math.min(old.length, cooldown.length));
    aim = new Vec3(t.getDouble("AimX"), 0, t.getDouble("AimZ")).normalize();
    landed = t.getBoolean("Landed");
    struck.clear();
    for (Tag hit : t.getList("Struck", Tag.TAG_INT_ARRAY)) struck.add(NbtUtils.loadUUID(hit));
    updateBar();
  }

  void updateBar() {
    bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
    bar.setName(
        Component.translatable("boss.more_hard_dungeons.protein", getDisplayName(), proteins()));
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
  public void die(DamageSource src) {
    super.die(src);
    if (!isAlive()) {
      bar.removeAllPlayers();
      entityData.set(DRINKING, false);
    }
  }

  @Override
  protected void tickDeath() {
    if (++deathTime >= 64 && !level().isClientSide && !isRemoved()) {
      level().broadcastEntityEvent(this, (byte) 60);
      remove(RemovalReason.KILLED);
    }
  }

  void fx(ParticleOptions type, Vec3 p, int count, double r, double speed) {
    if (level() instanceof ServerLevel l)
      l.sendParticles(type, p.x, p.y, p.z, count, r, r, r, speed);
  }

  void arrival() {
    fx(ParticleTypes.PORTAL, position().add(0, 2, 0), 120, 1.2, .6);
    playSound(Main.MUSCLE_TELEPORT.get(), 2, .65f);
  }

  // Defensive checks run before Minecraft applies the normal armor formula.
  @Override
  public boolean hurt(DamageSource src, float amount) {
    if (src.is(DamageTypes.GENERIC_KILL)) return super.hurt(src, amount);
    if (isDrinkingProtein() || src.getEntity() == this || friend(src.getEntity())) return false;
    Entity direct = src.getDirectEntity();
    if (direct instanceof Projectile p) {
      reflect(p);
      return false;
    }
    if (src.is(DamageTypeTags.IS_PROJECTILE) || direct instanceof AreaEffectCloud) return false;
    if (src.getEntity() != null && distanceToSqr(src.getEntity()) > 64) return false;
    boolean ok = super.hurt(src, Math.min(amount, getMaxHealth() * .05f));
    if (ok && !level().isClientSide && isAlive()) {
      if (src.getEntity() instanceof LivingEntity attacker && valid(attacker)) setTarget(attacker);
      if (getHealth() <= getMaxHealth() * .5f && proteins() > 0) begin(Move.DRINK);
      updateBar();
    }
    return ok;
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void potion(MobEffectEvent.Applicable e) {
    if (e.getEntity() instanceof MuscleKingEntity
        && e.getEffectInstance().getEffect().getCategory() == MobEffectCategory.HARMFUL)
      e.setResult(Event.Result.DENY);
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void impact(ProjectileImpactEvent e) {
    if (e.getRayTraceResult() instanceof EntityHitResult hit
        && hit.getEntity() instanceof MuscleKingEntity k) {
      e.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
      if (!k.isDrinkingProtein()) k.reflect(e.getProjectile());
      else if (!k.level().isClientSide) e.getProjectile().discard();
    }
  }

  void reflect(Projectile p) {
    if (level().isClientSide || p.getOwner() == this) return;
    Vec3 v = p.getDeltaMovement();
    var owner = p.getOwner();
    Vec3 dir =
        owner != null && owner.isAlive()
            ? owner.getEyePosition().subtract(p.position()).normalize()
            : v.reverse().normalize();
    if (dir.lengthSqr() < .01) dir = getLookAngle();
    p.setOwner(this);
    p.setDeltaMovement(dir.scale(Math.max(1, v.length()) * 3));
    p.hurtMarked = true;
    if (p instanceof AbstractHurtingProjectile h) {
      h.xPower = dir.x * .1;
      h.yPower = dir.y * .1;
      h.zPower = dir.z * .1;
    }
    fx(ParticleTypes.ELECTRIC_SPARK, p.position(), 28, .25, .3);
    playSound(Main.MUSCLE_REFLECT.get(), 1, 1.6f);
  }

  @SubscribeEvent
  public static void terrain(net.minecraftforge.event.entity.EntityMobGriefingEvent e) {
    if (e.getEntity() instanceof MuscleKingEntity
        || e.getEntity() instanceof Projectile p && p.getOwner() instanceof MuscleKingEntity)
      e.setResult(Event.Result.DENY);
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void protectArena(ExplosionEvent.Detonate e) {
    var x = e.getExplosion();
    if (x.getIndirectSourceEntity() instanceof MuscleKingEntity
        || x.getDirectSourceEntity() instanceof MuscleKingEntity) {
      e.getAffectedBlocks().clear();
      if (x.getDirectSourceEntity() instanceof MuscleKingEntity) e.getAffectedEntities().clear();
      else e.getAffectedEntities().removeIf(MuscleKingEntity::friend);
    }
  }

  private static final ThreadLocal<LivingEntity> STRIKE = new ThreadLocal<>();

  public static boolean bypass(LivingEntity victim, DamageSource src) {
    return STRIKE.get() == victim && src.getEntity() instanceof MuscleKingEntity;
  }

  boolean valid(LivingEntity victim) {
    return victim != null
        && victim != this
        && victim.isAlive()
        && !victim.isSpectator()
        && !friend(victim)
        && !(victim instanceof Player p && p.isCreative());
  }

  void applyMuscleTrueDamage(LivingEntity victim, float fixed, double horizontal, double up) {
    if (level().isClientSide || !valid(victim)) return;
    if (victim instanceof NunMariaEntity maria && !maria.isDrinkingPotion()) {
      maria.removeAllEffects();
      maria.invulnerableTime = 0;
    }
    if (victim instanceof HolyKnightAliceEntity || victim instanceof NunMariaEntity) {
      if (victim.hurt(
          damageSources().mobAttack(this), fixed > 0 ? fixed : victim.getMaxHealth() * .25f)) {
        var dir = flat(victim.position().subtract(position()));
        victim.setDeltaMovement(dir.x * horizontal, up, dir.z * horizontal);
        victim.hurtMarked = true;
      }
      return;
    }
    if (victim instanceof MuscleKingEntity other
        && (other.isDrinkingProtein() || distanceToSqr(other) > 64)) return;
    var src = damageSources().mobAttack(this);
    LivingEntity old = STRIKE.get();
    STRIKE.set(victim);
    try {
      victim.removeAllEffects();
      victim.invulnerableTime = 0;
      float dmg = fixed > 0 ? fixed : victim.getMaxHealth() * .25f;
      if (victim instanceof MuscleKingEntity) dmg = Math.min(dmg, victim.getMaxHealth() * .05f);
      float hp = Math.max(0, victim.getHealth() - dmg);
      victim.setLastHurtByMob(this);
      victim.getCombatTracker().recordDamage(src, dmg);
      victim.setHealth(hp);
      if (hp > 0 && victim instanceof MuscleKingEntity other) {
        other.setTarget(this);
        if (hp <= other.getMaxHealth() * .5f && other.proteins() > 0) other.begin(Move.DRINK);
        other.updateBar();
      }
      victim.hurtTime = 10;
      level().broadcastDamageEvent(victim, src);
      Vec3 dir = flat(victim.position().subtract(position()));
      if (!(victim instanceof MuscleKingEntity)) {
        victim.setDeltaMovement(dir.x * horizontal, up, dir.z * horizontal);
        victim.hurtMarked = true;
      }
      if (hp <= 0) victim.die(src);
    } finally {
      if (old == null) STRIKE.remove();
      else STRIKE.set(old);
    }
  }

  Vec3 flat(Vec3 d) {
    var v = new Vec3(d.x, 0, d.z);
    return v.lengthSqr() < .001 ? aim : v.normalize();
  }

  List<LivingEntity> within(double radius) {
    return level()
        .getEntitiesOfClass(
            LivingEntity.class,
            getBoundingBox().inflate(radius),
            e -> valid(e) && distanceToSqr(e) <= radius * radius);
  }

  void blast() {
    level().explode(this, getX(), getY() + .4, getZ(), 7, false, Level.ExplosionInteraction.NONE);
    for (var e : within(7)) applyMuscleTrueDamage(e, 0, 2, 1.45);
    fx(ParticleTypes.EXPLOSION_EMITTER, position(), 1, 0, 0);
  }

  void punch(double range, float damage, double x, double y, double cosine) {
    playSound(Main.MUSCLE_HIT.get(), 1.6f, .7f);
    fx(ParticleTypes.SWEEP_ATTACK, position().add(0, 2, 0).add(aim.scale(2)), 4, .5, .1);
    for (var e : within(range))
      if (flat(e.position().subtract(position())).dot(aim) >= cosine)
        applyMuscleTrueDamage(e, damage, x, y);
  }

  void rush(double speed, double side, double up) {
    Vec3 delta = aim.scale(speed);
    Vec3 start = position();
    move(MoverType.SELF, delta);
    var path = getBoundingBox().expandTowards(start.subtract(position())).inflate(.65, .3, .65);
    for (var e : level().getEntitiesOfClass(LivingEntity.class, path, this::valid)) {
      if (!struck.add(e.getUUID())) continue;
      if (move() == Move.SHOULDER && e instanceof Player p && p.isBlocking()) p.disableShield(true);
      applyMuscleTrueDamage(e, 0, side, up);
    }
    fx(ParticleTypes.CLOUD, position().add(0, 1, 0), 8, .75, .15);
  }

  Vec3 mouth() {
    return position().add(0, 4.65, 0).add(aim.scale(.85));
  }

  void inhale() {
    for (var e : within(20)) {
      if (e instanceof MuscleKingEntity) continue;
      Vec3 d = mouth().subtract(e.getBoundingBox().getCenter());
      e.setDeltaMovement(
          e.getDeltaMovement()
              .scale(.62)
              .add(d.normalize().scale(Math.min(.42, d.length() * .22))));
      e.hurtMarked = true;
    }
    for (int i = 0; i < 10; i++) {
      Vec3 v =
          new Vec3(random.nextGaussian(), random.nextGaussian() * .55, random.nextGaussian())
              .normalize();
      Vec3 pos = mouth().add(v.scale(2 + random.nextDouble() * 6));
      ((ServerLevel) level())
          .sendParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 0, -v.x, -v.y, -v.z, .55);
    }
  }

  void sonic(LivingEntity target) {
    Vec3 start = mouth(),
        dir = target != null ? target.getEyePosition().subtract(start).normalize() : aim;
    if (dir.lengthSqr() < .1) dir = aim;
    Vec3 end = start.add(dir.scale(18));
    playSound(Main.MUSCLE_SONIC.get(), 3, 1);
    for (int i = 0; i <= 18; i++) fx(ParticleTypes.SONIC_BOOM, start.add(dir.scale(i)), 1, 0, 0);
    for (var e :
        level()
            .getEntitiesOfClass(
                LivingEntity.class, new AABB(start, end).inflate(1.3), this::valid)) {
      var bounds = e.getBoundingBox().inflate(1.3);
      if (bounds.contains(start) || bounds.clip(start, end).isPresent())
        applyMuscleTrueDamage(e, 15, 2.2, .9);
    }
  }

  void face(LivingEntity t) {
    if (t == null) return;
    aim = flat(t.position().subtract(position()));
    float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
    setYRot(yaw);
    setYHeadRot(yaw);
    yBodyRot = yaw;
  }

  // A selected rush must always telegraph first, including in a duel.
  void begin(Move m) {
    // Drinking can interrupt an attack, but it must not erase the player's recovery window.
    if (m == Move.DRINK && attacking()) startRecovery();
    if (m == Move.RUSH) {
      enter(Move.WINDUP);
      warnRush(5);
    } else enter(m);
  }

  private void warnRush(int seconds) {
    if (!(level() instanceof ServerLevel l)) return;
    var msg =
        seconds > 0
            ? Component.translatable("message.more_hard_dungeons.rush_count", seconds)
                .withStyle(net.minecraft.ChatFormatting.GOLD)
            : Component.translatable("message.more_hard_dungeons.rush")
                .withStyle(net.minecraft.ChatFormatting.RED);
    for (ServerPlayer p : l.players())
      if (p.distanceToSqr(this) <= 32 * 32) p.displayClientMessage(msg, true);
    if (seconds == 0) return;
    playSound(SoundEvents.IRON_GOLEM_STEP, 2f, 1.65f - seconds * .2f);
    for (int i = -12; i <= 12; i++) {
      var point = position().add(0, .16, 0).add(aim.yRot(i * .139f).scale(5));
      fx(ParticleTypes.FLAME, point, 1, .02, 0);
    }
  }

  private void enter(Move m) {
    entityData.set(STATE, m.ordinal());
    entityData.set(FRAME, 0);
    entityData.set(DRINKING, m == Move.DRINK);
    if (m != Move.NONE) {
      getNavigation().stop();
      setXxa(0);
      setZza(0);
      setSpeed(0);
      setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
    }
    if (m == Move.POSE) cooldown[Move.SONIC.ordinal()] = Move.SONIC.cd;
    else if (m != Move.SONIC) cooldown[m.ordinal()] = m.cd;
    struck.clear();
    landed = false;
  }

  private boolean attacking() {
    return move() != Move.NONE && move() != Move.DRINK;
  }

  private void startRecovery() {
    recovery = Mth.nextInt(random, 60, 100);
  }

  void finish() {
    if (attacking()) startRecovery();
    else recovery = Math.max(recovery, 10 + random.nextInt(11));
    begin(Move.NONE);
  }

  boolean dropAbove(LivingEntity t) {
    for (int y = 6; y >= 1; y--)
      for (int side = 0; side < 5; side++) {
        double x = t.getX() + (side == 1 ? 2 : side == 2 ? -2 : 0),
            z = t.getZ() + (side == 3 ? 2 : side == 4 ? -2 : 0);
        double h = t.getY() + y;
        if (h + getBbHeight() > level().getMaxBuildHeight()
            || !level().noCollision(this, getDimensions(getPose()).makeBoundingBox(x, h, z)))
          continue;
        teleportTo(x, h, z);
        setOnGround(false);
        arrival();
        entityData.set(TELEPORT, 100);
        begin(Move.DROP);
        cooldown[Move.PRESS.ordinal()] = 120;
        return true;
      }
    return false;
  }

  void choose(double d) {
    int sum = 0;
    for (Move m : MOVES)
      if (d >= m.min && d <= m.max && cooldown[m.ordinal()] == 0) sum += m.weight;
    if (sum == 0) return;
    int roll = random.nextInt(sum);
    for (Move m : MOVES)
      if (d >= m.min && d <= m.max && cooldown[m.ordinal()] == 0 && (roll -= m.weight) < 0) {
        begin(m == Move.SONIC ? Move.POSE : m);
        return;
      }
  }

  void advance(LivingEntity t) {
    Move m = move();
    int f = frame() + 1;
    entityData.set(FRAME, f);
    if (m != Move.LARIAT
        && m != Move.SHOULDER
        && m != Move.KICK
        && m != Move.DROP
        && m != Move.PRESS
        && m != Move.DRINK
        && (m != Move.SONIC || f < FIRE_TICK)) face(t);
    switch (m) {
      case DRINK -> {
        setDeltaMovement(Vec3.ZERO);
        if (f % 8 == 0) playSound(Main.MUSCLE_DRINK.get(), 1.5f, .7f);
        if (f == 40) {
          heal(getMaxHealth() * .7f);
          entityData.set(PROTEIN, Math.max(0, proteins() - 1));
          updateBar();
          fx(ParticleTypes.HAPPY_VILLAGER, mouth(), 45, 1, .1);
          playSound(SoundEvents.PLAYER_BURP, 1, .65f);
        }
      }
      case STRAIGHT -> {
        if (f == 10) punch(4.5, 0, 1.9, .7, .12);
      }
      case UPPERCUT -> {
        if (f == 13) punch(4.5, 0, .4, 2.35, .1);
      }
      case SLAM -> {
        if (f == 18) blast();
      }
      case LARIAT -> {
        if (f >= 6 && f <= 23) rush(.81, 2.25, 1);
      }
      case PRESS, DROP -> {
        if (m == Move.PRESS && f == 4) {
          double speed = t == null ? 0 : Math.min(.95, distanceTo(t) / 13);
          setDeltaMovement(aim.x * speed, 1.26, aim.z * speed);
        }
        if (m == Move.PRESS && f > 4 && f < 19 && t != null) {
          Vec3 d = t.position().subtract(position());
          Vec3 v = flat(d).scale(Math.min(1.05, d.horizontalDistance() / Math.max(1, 19 - f)));
          setDeltaMovement(v.x, getDeltaMovement().y, v.z);
        }
        if (m == Move.DROP && f < 5) setDeltaMovement(Vec3.ZERO);
        if (!landed && f >= (m == Move.DROP ? 5 : 19)) {
          if (onGround()) {
            landed = true;
            blast();
          } else setDeltaMovement(0, -3.5, 0);
        }
      }
      case WINDUP -> {
        if (f == Move.WINDUP.length) {
          enter(Move.RUSH);
          warnRush(0);
          punch(5, 0, .05, .05, -.1);
          return;
        }
        if (f % 20 == 0) warnRush((Move.WINDUP.length - f) / 20);
        if (f % 3 == 0)
          for (int side : new int[] {-1, 1}) {
            Vec3 fist =
                position()
                    .add(0, 3.1, 0)
                    .add(aim.scale(.95))
                    .add(aim.yRot(side * 1.5708f).scale(1.45));
            fx(ParticleTypes.FLAME, fist, 2 + f / 20, .22, .04);
          }
      }
      case RUSH -> {
        // Ten hits at 0,10,...,90. Finish the animation at 100.
        if (f % 10 == 0 && f < 100) punch(5, 0, f == 90 ? 2.6 : .05, f == 90 ? 1.65 : .05, -.1);
      }
      case POSE -> {
        if (f == 1) playSound(Main.MUSCLE_ROAR.get(), 3, .7f);
        fx(ParticleTypes.ANGRY_VILLAGER, mouth(), 3, .65, .05);
        if (f == 30) {
          begin(Move.SONIC);
          return;
        }
      }
      case SHOULDER -> {
        if (f >= 6 && f <= 15) rush(1.05, 2.35, 1);
      }
      case KICK -> {
        if (f == 5) setDeltaMovement(0, .51, 0);
        if (f >= 6 && f <= 18) rush(.94, 2.85, 1.3);
      }
      case CLAP -> {
        if (f == 13) {
          punch(7, 7, 2.6, 1, .5);
          for (int i = -12; i <= 12; i++)
            for (int j = 1; j <= 7; j += 2)
              fx(
                  ParticleTypes.CLOUD,
                  position().add(0, 2, 0).add(aim.yRot(i * .087266f).scale(j)),
                  2,
                  .2,
                  .05);
          playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.6f, 1.4f);
        }
      }
      case SONIC -> {
        if (f <= INHALE_TICKS) inhale();
        else if (f == INHALE_TICKS + 1) playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2, 1);
        else if (f == FIRE_TICK) sonic(t);
      }
      default -> {}
    }
    if (f >= m.length) finish();
  }

  void brain(LivingEntity t) {
    if (entityData.get(TELEPORT) > 0) entityData.set(TELEPORT, entityData.get(TELEPORT) - 1);
    for (int i = 0; i < cooldown.length; i++) if (cooldown[i] > 0) cooldown[i]--;
    if (recovery > 0) recovery--;
    double d = t == null ? Double.POSITIVE_INFINITY : distanceTo(t);
    if (d <= 48) {
      reset = false;
      entityData.set(ABSENT, 0);
    } else if (!reset) {
      entityData.set(ABSENT, entityData.get(ABSENT) + 1);
      if (entityData.get(ABSENT) >= 100) {
        reset = true;
        setHealth(getMaxHealth());
        entityData.set(PROTEIN, Math.min(32, proteins() + 3));
        finish();
        updateBar();
      }
    }
    if (getHealth() <= getMaxHealth() * .5f && proteins() > 0 && !isDrinkingProtein())
      begin(Move.DRINK);
    if (move() != Move.NONE) {
      advance(t);
      return;
    }
    if (t == null) {
      getNavigation().stop();
      return;
    }
    face(t);
    // Only start a new move after the previous one and its recovery have both ended.
    if (recovery == 0) {
      if (d >= 20 && entityData.get(TELEPORT) == 0 && dropAbove(t)) return;
      choose(d);
    }
    if (move() == Move.NONE && d > 3 && tickCount % 5 == 0) getNavigation().moveTo(t, .75);
  }

  @Override
  public void tick() {
    super.tick();
    if (!(level() instanceof ServerLevel l) || !isAlive()) return;
    if (entityData.get(HOME).isEmpty()) setHome(blockPosition());
    bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
    if (tickCount % 5 == 1) {
      for (ServerPlayer p : l.players()) {
        if (p.isAlive() && p.distanceToSqr(this) <= 4096) bar.addPlayer(p);
        else bar.removePlayer(p);
      }
    }
    if (isNoAi()) return;
    LivingEntity target = getTarget();
    if (!valid(target) || target.level() != level() || distanceToSqr(target) > 4096) target = null;
    var player =
        l.getNearestPlayer(
            getX(), getY(), getZ(), 64, e -> e instanceof Player && valid((Player) e));
    if (player != null && !(target instanceof MuscleKingEntity)) target = player;
    if (target == null
        && valid(getLastHurtByMob())
        && getLastHurtByMob().level() == level()
        && distanceToSqr(getLastHurtByMob()) <= 4096) target = getLastHurtByMob();
    if (getTarget() != target) setTarget(target);
    brain(target);
  }

  @Override
  protected void dropCustomDeathLoot(DamageSource src, int looting, boolean player) {
    super.dropCustomDeathLoot(src, looting, player);
    int count = 20 + random.nextInt(6);
    for (int i = 0; i < count; i++) spawnAtLocation(prizeBox());
  }

  static ItemStack prizeBox() {
    var box = new ItemStack(Items.SHULKER_BOX);
    ListTag slots = new ListTag();
    for (int s = 0; s < 27; s++) {
      var t = new ItemStack(Main.PROTEIN.get(), 64).save(new CompoundTag());
      t.putByte("Slot", (byte) s);
      slots.add(t);
    }
    var tag = box.getOrCreateTagElement("BlockEntityTag");
    tag.putString("id", "minecraft:shulker_box");
    tag.put("Items", slots);
    return box;
  }

  @Override
  public AnimatableInstanceCache getAnimatableInstanceCache() {
    return cache;
  }

  String attackClip() {
    if (move() == Move.SONIC) {
      if (frame() >= FIRE_TICK) return "attack_sonic_boom";
      if (frame() > INHALE_TICKS) return "attack_sonic_charge";
    }
    return move().clip;
  }

  @Override
  public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    controllers.add(
        new AnimationController<MuscleKingEntity>(
            this,
            "combat",
            1,
            state -> {
              String name = attackClip();
              if (isDeadOrDying()) name = "death";
              else if (move() == Move.NONE && state.isMoving()) name = "walk";
              else if (move() == Move.DROP && frame() > 9) name = "attack_body_press";
              var clip = RawAnimation.begin();
              switch (name) {
                case "idle", "walk", "attack_inhale" -> clip.thenLoop(name);
                case "death" -> clip.thenPlayAndHold(name);
                default -> clip.thenPlay(name);
              }
              return state.setAndContinue(clip);
            }));
  }
}
