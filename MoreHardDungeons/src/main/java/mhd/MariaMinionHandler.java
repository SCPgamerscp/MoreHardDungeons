package mhd;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;

final class MariaMinionHandler {
  static final String OWNER = Main.ID + ":maria_owner";

  static boolean ally(Entity e) {
    if (e instanceof NunMariaEntity) return true;
    Guard g = Guard.of(e);
    return g != null && g.kind == Kind.CATHEDRAL_OF_MERCY;
  }

  static boolean enemy(Mob self, LivingEntity t) {
    return t != null
        && t.isAlive()
        && self.level() == t.level()
        && !ally(t)
        && !t.isSpectator()
        && !(t instanceof Player p && p.isCreative())
        && !self.isAlliedTo(t);
  }

  static void attach(PathfinderMob m) {
    m.addTag(Main.ID + ":maria_minion");
    m.goalSelector.removeAllGoals(g -> !(g instanceof FloatGoal));
    m.targetSelector.removeAllGoals(g -> true);
    m.targetSelector.addGoal(
        0,
        new Goal() {
          public boolean canUse() {
            return true;
          }

          public boolean requiresUpdateEveryTick() {
            return true;
          }

          public void tick() {
            if (m.isNoAi()) return;
            var level = (ServerLevel) m.level();
            var t = m.getTarget();
            var tag = m.getPersistentData();
            if (tag.hasUUID(OWNER)
                && level.getEntity(tag.getUUID(OWNER)) instanceof NunMariaEntity owner
                && owner.isAlive()
                && enemy(m, owner.getTarget())) t = owner.getTarget();
            if (!enemy(m, t) || m.distanceToSqr(t) > 96 * 96) {
              var last = m.getLastHurtByMob();
              if (enemy(m, last) && m.distanceToSqr(last) <= 4096) t = last;
              else if (m.tickCount % 5 == 1 || m.getTarget() != null)
                t =
                    level.getNearestPlayer(
                        m.getX(),
                        m.getY(),
                        m.getZ(),
                        48,
                        e -> e instanceof Player p && enemy(m, p));
              else t = null;
            }
            if (t != m.getTarget()) m.setTarget(t);
          }
        });
    // Vanilla rabbits and farm animals have different attack attributes. Use the same
    // explicit base damage for every species without modifying untagged animals.
    m.goalSelector.addGoal(
        1,
        new MeleeAttackGoal(m, 1.35, true) {
          @Override
          protected void checkAndPerformAttack(LivingEntity t, double d) {
            double reach = 1.35 + t.getBbWidth() * .5;
            if (!enemy(m, t) || d > reach * reach || !isTimeToAttack() || !m.hasLineOfSight(t))
              return;
            resetAttackCooldown();
            m.swing(InteractionHand.MAIN_HAND);
            var effect = m.getEffect(MobEffects.DAMAGE_BOOST);
            t.hurt(
                m.damageSources().mobAttack(m),
                4 + (effect == null ? 0 : 3 * (effect.getAmplifier() + 1)));
          }
        });
  }
}
