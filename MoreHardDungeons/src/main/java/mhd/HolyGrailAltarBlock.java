package mhd;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class HolyGrailAltarBlock extends Block {
  public HolyGrailAltarBlock() {
    super(Properties.of().strength(6, 1200).lightLevel(s -> 12).sound(SoundType.AMETHYST));
  }

  static HolyKnightAliceEntity summon(ServerLevel level, BlockPos p) {
    var boss = Main.ALICE.get().create(level);
    if (boss == null) return null;
    boss.moveTo(p, 180, 0);
    if (!level.addFreshEntity(boss)) return null;
    boss.playSound(Main.CHARGE.get(), 1, 1.4f);
    return boss;
  }

  @Override
  public InteractionResult use(
      BlockState state,
      Level level,
      BlockPos pos,
      Player player,
      InteractionHand hand,
      BlockHitResult hit) {
    var stack = player.getItemInHand(hand);
    if (!stack.is(HolyGear.GRAIL.get())) return InteractionResult.PASS;
    if (level instanceof ServerLevel server) {
      var p = pos.above();
      if (p.getY() + 2 >= level.getMaxBuildHeight()
          || !level.noCollision(Main.ALICE.get().getAABB(p.getX() + .5, p.getY(), p.getZ() + .5))
          || summon(server, p) == null) return InteractionResult.FAIL;
      stack.shrink(1);
    }
    return InteractionResult.sidedSuccess(level.isClientSide);
  }
}
