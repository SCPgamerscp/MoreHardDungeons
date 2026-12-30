package mhd;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;

@Mod.EventBusSubscriber(modid = Main.ID)
final class LightArts {
  enum Shape {
    LINE,
    SWORD,
    BEAM,
    GLYPH,
    FAN,
    SLASH
  }

  record Flash(Shape type, Vec3 start, Vec3 end, float width, int life) {
    static void put(FriendlyByteBuf b, Vec3 p) {
      b.writeDouble(p.x).writeDouble(p.y).writeDouble(p.z);
    }

    static Vec3 get(FriendlyByteBuf b) {
      return new Vec3(b.readDouble(), b.readDouble(), b.readDouble());
    }

    void write(FriendlyByteBuf b) {
      b.writeEnum(type);
      put(b, start);
      put(b, end);
      b.writeFloat(width);
      b.writeByte(life);
    }

    static Flash read(FriendlyByteBuf b) {
      return new Flash(
          b.readEnum(Shape.class), get(b), get(b), b.readFloat(), b.readUnsignedByte());
    }
  }

  static void setup() {
    Entry.CH
        .messageBuilder(Flash.class, 1, NetworkDirection.PLAY_TO_CLIENT)
        .encoder(Flash::write)
        .decoder(Flash::read)
        .consumerMainThread(
            (msg, ctx) ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HolyVisuals.show(msg)))
        .add();
  }

  static void flash(LivingEntity who, Shape type, Vec3 a, Vec3 b, double width, int life) {
    if (who.level() instanceof ServerLevel l && !l.players().isEmpty())
      Entry.CH.send(
          PacketDistributor.NEAR.with(
              () -> new PacketDistributor.TargetPoint(a.x, a.y, a.z, 104, l.dimension())),
          new Flash(type, a, b, (float) width, life));
  }

  static void spark(LivingEntity who, Vec3 at, int count) {
    if (who.level() instanceof ServerLevel s)
      s.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, count, .24, .24, .24, .08);
  }

  static void charge(LivingEntity e) {
    Vec3 pos = e.position().add(0, 2.9, 0);
    double t = e.tickCount * .3;
    for (int i = 0; i < 2; i++, t += Math.PI)
      flash(
          e,
          Shape.LINE,
          pos.add(Math.cos(t) * 1.9, Math.sin(t * 2), Math.sin(t) * 1.9),
          pos,
          .04,
          3);
    spark(e, pos, 2);
  }

  static boolean valid(LivingEntity source, LivingEntity target) {
    if (target == null
        || source == target
        || !target.isAlive()
        || target.level() != source.level()
        || target.isSpectator()
        || target instanceof Player p && p.isCreative()) return false;
    if (source instanceof HolyKnightAliceEntity) return !Guard.holy(target);
    if (source instanceof Player p && target instanceof Player other && !p.canHarmPlayer(other))
      return false;
    return !source.isAlliedTo(target)
        && !(target instanceof TamableAnimal pet && pet.isOwnedBy(source));
  }

  static void hurt(LivingEntity source, LivingEntity target, boolean rapid) {
    if (!valid(source, target)) return;
    if (source instanceof HolyKnightAliceEntity a) a.applyHolyTrueDamage(target, rapid);
    else if (source instanceof Player p) {
      if (rapid) target.invulnerableTime = 0;
      target.hurt(p.damageSources().indirectMagic(p, p), 60);
    }
  }

  static boolean intersects(AABB b, Vec3 a, Vec3 end, double r) {
    AABB area = b.inflate(r);
    return area.contains(a) || area.contains(end) || area.clip(a, end).isPresent();
  }

  static void segment(LivingEntity e, Vec3 a, Vec3 b, double r, boolean rapid, Set<UUID> hits) {
    for (var v :
        e.level()
            .getEntitiesOfClass(
                LivingEntity.class, new AABB(a, b).inflate(r + .1), v -> valid(e, v)))
      if (intersects(v.getBoundingBox(), a, b, r) && (hits == null || hits.add(v.getUUID())))
        hurt(e, v, rapid);
  }

  static void beam(
      LivingEntity e, Vec3 start, Vec3 direction, double length, double width, boolean rapid) {
    var end = start.add(direction.normalize().scale(length));
    flash(e, Shape.BEAM, start, end, width, 2);
    segment(e, start, end, width, rapid, null);
  }

  static Vec3 side(Vec3 dir) {
    Vec3 s = dir.cross(new Vec3(0, 1, 0));
    return s.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : s.normalize();
  }

  // Short-lived projectiles are simulated once per server tick. No chunk loading or block writes.
  static final Map<Level, List<Bolt>> flights = new IdentityHashMap<>();

  static final class Bolt {
    final LivingEntity owner;
    final Vec3 velocity, axis;
    final boolean sword;
    final double radius;
    int life;
    Vec3 point;
    final Set<UUID> hits = new HashSet<>();

    Bolt(LivingEntity e, Vec3 p, Vec3 v, Vec3 axis, double radius, boolean sword, int life) {
      owner = e;
      point = p;
      velocity = v;
      this.axis = axis;
      this.radius = radius;
      this.sword = sword;
      this.life = life;
      flights.computeIfAbsent(e.level(), key -> new ArrayList<>()).add(this);
    }

    boolean step(Level level) {
      if (owner.level() != level || !owner.isAlive()) return true;
      var next = point.add(velocity);
      if (sword) {
        flash(owner, Shape.SWORD, next, next.subtract(velocity.normalize().scale(2)), .12, 2);
        segment(owner, point, next, .5, false, hits);
      } else {
        Vec3 prev = null;
        for (int i = -4; i <= 4; i++) {
          double t = i * .25;
          Vec3 p =
              next.add(axis.scale(radius * t)).subtract(velocity.normalize().scale(.9 * t * t));
          if (prev != null) {
            flash(owner, Shape.LINE, prev, p, .14, 3);
            segment(owner, prev, p, .4, false, hits);
          }
          segment(owner, p.subtract(velocity), p, .43, false, hits);
          prev = p;
        }
      }
      point = next;
      return --life <= 0;
    }
  }

  @SubscribeEvent
  public static void tick(TickEvent.LevelTickEvent e) {
    if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel)) return;
    var list = flights.remove(e.level);
    if (list == null) return;
    for (var b : list)
      if (!b.step(e.level)) flights.computeIfAbsent(e.level, k -> new ArrayList<>()).add(b);
  }

  @SubscribeEvent
  public static void unload(LevelEvent.Unload e) {
    if (e.getLevel() instanceof ServerLevel l) flights.remove(l);
  }

  static void wave(LivingEntity who, Vec3 dir, boolean vertical) {
    var axis = side(dir);
    if (vertical) axis = axis.cross(dir).normalize();
    new Bolt(
        who,
        who.position().add(0, who.getBbHeight() * .55, 0),
        dir.normalize().scale(1.8),
        axis,
        2.8,
        false,
        13);
    who.playSound(Main.CLASH.get(), 1, 1.3f);
  }

  static void sword(LivingEntity who, Vec3 point, Vec3 v, int life) {
    new Bolt(who, point, v, Vec3.ZERO, 0, true, life);
  }
}
