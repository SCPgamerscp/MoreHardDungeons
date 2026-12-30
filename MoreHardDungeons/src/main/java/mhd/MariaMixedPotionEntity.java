package mhd;

import static net.minecraft.world.effect.MobEffects.*;

import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public final class MariaMixedPotionEntity extends ThrownPotion {
  static final int COLOR = 0xb83c94;

  public MariaMixedPotionEntity(EntityType<? extends ThrownPotion> type, Level level) {
    super(type, level);
  }

  void launch(NunMariaEntity caster, LivingEntity target) {
    setOwner(caster);
    ItemStack bottle = new ItemStack(Items.SPLASH_POTION);
    bottle.getOrCreateTag().putInt("CustomPotionColor", COLOR);
    setItem(bottle);
    setPos(caster.getEyePosition().add(0, -.1, 0));
    Vec3 d = target.getBoundingBox().getCenter().subtract(position());
    double ticks = Math.max(1, d.length() / 1.35);
    Vec3 aim =
        d.add(target.getDeltaMovement().multiply(1, 0, 1).scale(Math.min(6, ticks)))
            .add(0, .025 * ticks * (ticks - 1), 0);
    shoot(aim.x, aim.y, aim.z, (float) (aim.length() / ticks), 0);
  }

  @Override
  protected boolean canHitEntity(Entity e) {
    return !MariaMinionHandler.ally(e) && super.canHitEntity(e);
  }

  @Override
  protected void onHit(HitResult hit) {
    if (level().isClientSide || isRemoved()) return;
    var pos = hit.getLocation();
    for (var v : level().getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(4))) {
      if (!v.isAlive()
          || MariaMinionHandler.ally(v)
          || v.isSpectator()
          || v instanceof net.minecraft.world.entity.player.Player p && p.isCreative()) continue;
      if (v.getBoundingBox().distanceToSqr(pos) > 16) continue;
      boolean undead = v.getMobType() == MobType.UNDEAD;
      var owner = getOwner();
      (undead ? HEAL : HARM).applyInstantenousEffect(this, owner, v, 2, 1.0);
      v.addEffect(new MobEffectInstance(undead ? WITHER : POISON, 200, 2), owner);
      v.addEffect(new MobEffectInstance(WEAKNESS, 200, 1), owner);
      v.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN, 200, 2), owner);
    }
    level().levelEvent(2002, net.minecraft.core.BlockPos.containing(pos), COLOR);
    discard();
  }
}
