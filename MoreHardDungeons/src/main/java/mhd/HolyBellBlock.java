package mhd;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;

final class HolyBellBlock extends Block {
  private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE =
      net.minecraft.world.phys.shapes.Shapes.or(
          box(0, 0, 1, 16, 2, 15),
          box(0, 2, 4, 2, 14, 12),
          box(14, 2, 4, 16, 14, 12),
          box(0, 14, 4, 16, 16, 12),
          box(3, 3, 3, 13, 14, 13));

  @Override
  public net.minecraft.world.phys.shapes.VoxelShape getShape(
      BlockState s,
      BlockGetter l,
      BlockPos p,
      net.minecraft.world.phys.shapes.CollisionContext ctx) {
    return SHAPE;
  }

  HolyBellBlock() {
    super(Properties.of().strength(5, 10).sound(SoundType.METAL).noOcclusion());
    registerDefaultState(stateDefinition.any().setValue(POWERED, false));
  }

  @Override
  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
    b.add(POWERED);
  }

  static NunMariaEntity summon(ServerLevel l, BlockPos p) {
    var boss = Main.MARIA.get().create(l);
    if (boss == null) return null;
    boss.moveTo(p, 180, 0);
    return l.addFreshEntity(boss) ? boss : null;
  }

  static void ring(Level l, BlockPos p) {
    if (l instanceof ServerLevel s) {
      l.playSound(null, p, Main.RING.get(), SoundSource.BLOCKS, 3, 1);
      for (var dir :
          new Direction[] {
            Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
          }) {
        var at = p.relative(dir);
        if (!l.getBlockCollisions(
                null,
                Main.MARIA
                    .get()
                    .getDimensions()
                    .makeBoundingBox(at.getX() + .5, at.getY(), at.getZ() + .5))
            .iterator()
            .hasNext()) {
          summon(s, at);
          return;
        }
      }
    }
  }

  @Override
  public InteractionResult use(
      BlockState s, Level l, BlockPos p, Player user, InteractionHand hand, BlockHitResult hit) {
    ring(l, p);
    return InteractionResult.sidedSuccess(l.isClientSide);
  }

  @Override
  public void attack(BlockState s, Level l, BlockPos p, Player user) {
    ring(l, p);
  }

  @Override
  public void neighborChanged(
      BlockState s, Level l, BlockPos p, Block b, BlockPos from, boolean moving) {
    if (l.isClientSide) return;
    boolean on = l.hasNeighborSignal(p);
    if (on != s.getValue(POWERED)) {
      l.setBlock(p, s.setValue(POWERED, on), 2);
      if (on) ring(l, p);
    }
  }
}
