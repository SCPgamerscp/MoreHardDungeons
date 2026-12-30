package mhd;

import static net.minecraft.commands.Commands.*;

import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.*;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Main.ID)
public class DungeonCommands {
  @SubscribeEvent
  public static void register(RegisterCommandsEvent e) {
    var ids = new java.util.ArrayList<>(Guard.IDS.keySet());
    ids.add("muscle_king");
    ids.add("nun_maria");
    ids.add("holy_knight_alice");
    var mob =
        argument("mob_id", StringArgumentType.word())
            .suggests((c, b) -> SharedSuggestionProvider.suggest(ids, b))
            .executes(c -> spawn(c, BlockPos.containing(c.getSource().getPosition()), true))
            .then(
                argument("pos", BlockPosArgument.blockPos())
                    .executes(c -> spawn(c, BlockPosArgument.getLoadedBlockPos(c, "pos"), true))
                    .then(
                        argument("persistent", BoolArgumentType.bool())
                            .executes(
                                c ->
                                    spawn(
                                        c,
                                        BlockPosArgument.getLoadedBlockPos(c, "pos"),
                                        BoolArgumentType.getBool(c, "persistent")))));
    var item =
        argument("item_id", StringArgumentType.word())
            .suggests((c, b) -> SharedSuggestionProvider.suggest(Rewards.GIFTS.keySet(), b))
            .executes(c -> give(c, 1))
            .then(
                argument("count", IntegerArgumentType.integer(1, 64))
                    .executes(c -> give(c, IntegerArgumentType.getInteger(c, "count"))));
    e.getDispatcher()
        .register(
            literal("dungeon")
                .requires(s -> s.hasPermission(2))
                .then(literal("summon").then(mob))
                .then(literal("give").then(item)));
  }

  static int give(CommandContext<CommandSourceStack> c, int n) throws CommandSyntaxException {
    String id = StringArgumentType.getString(c, "item_id");
    var f = Rewards.GIFTS.get(id);
    if (f == null) {
      c.getSource().sendFailure(Component.literal("Unknown item: " + id));
      return 0;
    }
    var player = c.getSource().getPlayerOrException();
    for (int i = 0; i < n; i++) {
      var stack = f.get();
      if (!player.addItem(stack)) player.drop(stack, false);
    }
    c.getSource().sendSuccess(() -> Component.literal(id + " × " + n), true);
    return n;
  }

  static int spawn(CommandContext<CommandSourceStack> c, BlockPos p, boolean persist) {
    String id = StringArgumentType.getString(c, "mob_id");
    if (id.equals("nun_maria")) {
      var boss = HolyBellBlock.summon(c.getSource().getLevel(), p);
      if (boss == null) return 0;
      c.getSource().sendSuccess(boss::getDisplayName, true);
      return 1;
    }
    if (id.equals("holy_knight_alice")) {
      var boss = HolyGrailAltarBlock.summon(c.getSource().getLevel(), p);
      if (boss == null) return 0;
      c.getSource().sendSuccess(() -> boss.getDisplayName(), true);
      return 1;
    }
    if (id.equals("muscle_king")) {
      var level = c.getSource().getLevel();
      var boss = Main.KING.get().create(level);
      if (boss == null) return 0;
      boss.moveTo(p, 0, 0);
      boss.setHome(p);
      if (!level.addFreshEntity(boss)) return 0;
      c.getSource().sendSuccess(() -> boss.getDisplayName(), true);
      return 1;
    }
    Guard g = Guard.IDS.get(id);
    if (g == null) {
      c.getSource().sendFailure(Component.literal("Unknown guard: " + id));
      return 0;
    }
    var level = c.getSource().getLevel();
    var m = g.make(level, p, persist);
    if (m == null || !level.addFreshEntity(m)) return 0;
    c.getSource().sendSuccess(() -> Component.literal(id + " @ " + p.toShortString()), true);
    return 1;
  }
}
