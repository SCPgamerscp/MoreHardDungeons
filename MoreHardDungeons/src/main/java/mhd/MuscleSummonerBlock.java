package mhd;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class MuscleSummonerBlock extends Block implements EntityBlock {
  MuscleSummonerBlock() {
    super(Properties.of().strength(12, 1200).sound(SoundType.ANCIENT_DEBRIS).lightLevel(s -> 9));
  }

  @Override
  public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
    return new Source(pos, state);
  }

  @Override
  public void neighborChanged(
      BlockState state, Level level, BlockPos pos, Block b, BlockPos from, boolean moving) {
    if (level instanceof ServerLevel l && l.getBlockEntity(pos) instanceof Source s)
      s.power(l, l.hasNeighborSignal(pos));
  }

  static class Source extends BlockEntity {
    long cooldownEndTick;
    boolean powered;

    Source(BlockPos p, BlockState s) {
      super(Main.ALTAR_BE.get(), p, s);
    }

    @Override
    public void load(CompoundTag t) {
      super.load(t);
      cooldownEndTick = t.getLong("CooldownEndTick");
      powered = t.getBoolean("Powered");
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
      super.saveAdditional(t);
      t.putLong("CooldownEndTick", cooldownEndTick);
      t.putBoolean("Powered", powered);
    }

    void power(ServerLevel l, boolean input) {
      if (input == powered) return;
      powered = input;
      setChanged();
      if (!input) return;
      if (l.getGameTime() < cooldownEndTick) {
        notifyNearby(l, "training");
        return;
      }
      var king = Main.KING.get().create(l);
      if (king == null) return;
      for (int i = 1; i <= 8; i++) {
        var p = worldPosition.above(i);
        if (p.getY() + 6 > l.getMaxBuildHeight()) break;
        king.moveTo(p, 0, 0);
        if (!l.noCollision(king, king.getBoundingBox())
            || !l.getEntities(
                    king,
                    king.getBoundingBox(),
                    e ->
                        e.isAlive()
                            && !e.isSpectator()
                            && e instanceof net.minecraft.world.entity.LivingEntity)
                .isEmpty()) continue;
        king.setHome(p);
        if (l.addFreshEntity(king)) {
          cooldownEndTick = l.getGameTime() + 12000L;
          setChanged();
          king.arrival();
        }
        return;
      }
      notifyNearby(l, "blocked");
    }

    private void notifyNearby(ServerLevel l, String key) {
      for (var p : l.players())
        if (p.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 1024)
          p.displayClientMessage(Component.translatable("message.more_hard_dungeons." + key), true);
    }
  }
}
