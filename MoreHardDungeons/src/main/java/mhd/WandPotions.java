package mhd;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Main.ID)
public final class WandPotions {
  public static final String CASTER = Main.ID + ":wand_caster";
  private static final int[] COLORS = {0xff679d, 0xef284e, 0x9a36ec, 0x481475};

  static ThrownPotion launch(LivingEntity user, int mode) {
    var bottle = new ItemStack((mode & 1) == 0 ? Items.SPLASH_POTION : Items.LINGERING_POTION);
    PotionUtils.setCustomEffects(
        bottle, List.of(new MobEffectInstance(mode < 2 ? MobEffects.HEAL : MobEffects.HARM, 1, 2)));
    bottle.getOrCreateTag().putInt("CustomPotionColor", COLORS[mode]);
    var shot = new ThrownPotion(user.level(), user);
    shot.setItem(bottle);
    // Reflections may replace the projectile owner. Keep the caster through chunk saves.
    shot.getPersistentData().putUUID(CASTER, user.getUUID());
    shot.shootFromRotation(user, user.getXRot(), user.getYRot(), 0, 3f, 1f);
    return shot;
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void impact(ProjectileImpactEvent e) {
    if (e.getImpactResult() != ProjectileImpactEvent.ImpactResult.DEFAULT
        || !(e.getProjectile() instanceof ThrownPotion shot)
        || shot.getType() != EntityType.POTION
        || shot.isRemoved()
        || !shot.getPersistentData().hasUUID(CASTER)) return;
    var hit = e.getRayTraceResult();
    if (hit.getType() == HitResult.Type.MISS) return;
    // ThrowableProjectile has not yet advanced to the contact point at high speed.
    Vec3 pos = hit.getLocation();
    var bottle = shot.getItem();
    var level = shot.level();
    if (level.isClientSide) return;
    var caster = shot.getPersistentData().getUUID(CASTER);
    var effects = PotionUtils.getMobEffects(bottle);
    if (effects.isEmpty()) return;
    e.setImpactResult(ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);
    int color = PotionUtils.getColor(bottle);
    level.levelEvent(2007, BlockPos.containing(pos), color);
    if (bottle.is(Items.LINGERING_POTION)) {
      var cloud = new AreaEffectCloud(level, pos.x, pos.y, pos.z);
      if (shot.getOwner() instanceof LivingEntity owner) cloud.setOwner(owner);
      cloud.getPersistentData().putUUID(CASTER, caster);
      cloud.setWaitTime(0);
      cloud.setDuration(6000);
      cloud.setRadius(3f);
      cloud.setRadiusPerTick(0f);
      cloud.setRadiusOnUse(0f);
      cloud.setDurationOnUse(0);
      effects.forEach(cloud::addEffect);
      cloud.setFixedColor(color);
      level.addFreshEntity(cloud);
    } else {
      for (var target :
          level.getEntitiesOfClass(
              LivingEntity.class,
              new AABB(pos, pos).inflate(4),
              v ->
                  v.isAlive()
                      && !v.isSpectator()
                      && v.isAffectedByPotions()
                      && v.getBoundingBox().distanceToSqr(pos) <= 16)) {
        for (var effect : effects) {
          if (effect.getEffect() == MobEffects.HARM && target.getUUID().equals(caster)) continue;
          effect
              .getEffect()
              .applyInstantenousEffect(shot, shot.getOwner(), target, effect.getAmplifier(), 1.0);
        }
      }
    }
    shot.discard();
  }
}
