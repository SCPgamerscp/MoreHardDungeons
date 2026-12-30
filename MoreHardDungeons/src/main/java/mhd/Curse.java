package mhd;

import static net.minecraft.world.effect.MobEffects.*;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

public class Curse extends Block implements EntityBlock {
  final Kind kind;

  Curse(Kind kind) {
    super(Properties.of().strength(5, 5).sound(SoundType.DEEPSLATE).lightLevel(s -> 5));
    this.kind = kind;
  }

  public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
    return new Source(p, s);
  }

  @Override
  public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity e, ItemStack item) {
    if (!l.isClientSide && l.getBlockEntity(p) instanceof Source be) {
      be.owner = e instanceof Player ? e.getUUID() : null;
      be.setChanged();
    }
  }

  @Override
  public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
      Level l, BlockState s, BlockEntityType<T> type) {
    return l.isClientSide || type != Main.SOURCE.get()
        ? null
        : (level, p, state, be) -> {
          if ((level.getGameTime() + p.asLong()) % 10 == 0) ((Source) be).pulse(level, kind);
        };
  }

  public static class Source extends BlockEntity {
    UUID owner;

    public Source(BlockPos p, BlockState s) {
      super(Main.SOURCE.get(), p, s);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
      super.saveAdditional(t);
      if (owner != null) t.putUUID("ownerUUID", owner);
    }

    @Override
    public void load(CompoundTag t) {
      super.load(t);
      owner = t.hasUUID("ownerUUID") ? t.getUUID("ownerUUID") : null;
    }

    void pulse(Level l, Kind kind) {
      Vec3 c = Vec3.atCenterOf(worldPosition);
      int r = kind.radius;
      for (LivingEntity e :
          l.getEntitiesOfClass(
              LivingEntity.class,
              new AABB(worldPosition).inflate(r),
              a ->
                  a.isAlive()
                      && !a.isSpectator()
                      && (owner == null ? a instanceof Player : !owner.equals(a.getUUID()))
                      && a.distanceToSqr(c) <= r * r)) {
        switch (kind) {
          case CATACOMBS -> {
            apply(e, HUNGER, 5);
            apply(e, WEAKNESS, 1);
          }
          case PIG -> {
            e.setSecondsOnFire(3);
            apply(e, WITHER, 2);
          }
          case ICE -> {
            apply(e, MOVEMENT_SLOWDOWN, 5);
            e.setTicksFrozen(e.getTicksRequiredToFreeze() + 24);
          }
          case GOLEM, WARDEN -> apply(e, MOVEMENT_SLOWDOWN, 2);
          case CASTLE -> apply(e, MOVEMENT_SLOWDOWN, 3);
          case SKYTREE -> apply(e, MOVEMENT_SLOWDOWN, 6);
        }
      }
    }

    static void apply(LivingEntity e, MobEffect eff, int level) {
      MobEffectInstance old = e.getEffect(eff);
      // Let periodic damage tick down, even with overlapping sources.
      if (old == null || old.getAmplifier() < level - 1 || old.getDuration() <= 10)
        e.addEffect(new MobEffectInstance(eff, 50, level - 1));
    }
  }
}
