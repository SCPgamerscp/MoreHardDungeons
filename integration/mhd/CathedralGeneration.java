package mhd;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraftforge.gametest.*;

@GameTestHolder(Main.ID)
@PrefixGameTestTemplate(false)
public class CathedralGeneration {
  @GameTest(template = "test_cell", timeoutTicks = 800)
  public static void cathedralWorld(GameTestHelper h) {
    for (var dim : List.of(Level.OVERWORLD)) {
      var l = h.getLevel().getServer().getLevel(dim);
      var placement =
          (RandomSpreadStructurePlacement)
              l.registryAccess()
                  .registryOrThrow(Registries.STRUCTURE_SET)
                  .get(Main.key("cathedral_of_mercy"))
                  .placement();
      boolean found = false;
      for (int r = 3; r <= 30; r++) {
        var cp = placement.getPotentialStructureChunk(l.getSeed(), r * 64, 192);
        var part =
            l.getChunk(cp.x, cp.z, net.minecraft.world.level.chunk.ChunkStatus.STRUCTURE_STARTS);
        var start =
            part.getAllStarts().values().stream()
                .filter(
                    s ->
                        s.isValid()
                            && s.getStructure() instanceof Fortress f
                            && f.kind == Kind.CATHEDRAL_OF_MERCY)
                .findFirst()
                .orElse(null);
        if (start == null) continue;
        var b = start.getBoundingBox();
        var o = new BlockPos(b.minX() + 48, b.minY() + 10, b.minZ() + 48);
        h.assertTrue(
            l.getBlockState(o.offset(Cathedral.ALTAR)).is(Main.BELL.get()), "altar " + dim);
        Set<BlockPos> distinct = new HashSet<>();
        for (int i = 0; i < 100; i++) {
          var p = o.offset(Cathedral.cage(i));
          h.assertTrue(
              distinct.add(p) && l.getBlockEntity(p) instanceof SpawnerBlockEntity,
              "cage " + i + " " + p + " " + dim);
          var t = l.getBlockEntity(p).saveWithoutMetadata();
          var entity = t.getCompound("SpawnData").getCompound("entity");
          h.assertTrue(
              entity.getCompound("ForgeData").getString(Guard.TAG).equals(Cathedral.species(i).id())
                  && t.getShort("SpawnCount") == 9,
              "type " + i);
        }
        var spots = new HashSet<BlockPos>();
        for (int i = 0; i < Cathedral.CHESTS.size(); i++) {
          var pos = o.offset(Cathedral.CHESTS.get(i));
          h.assertTrue(
              spots.add(pos)
                  && !distinct.contains(pos)
                  && l.getBlockEntity(pos) instanceof ChestBlockEntity,
              "chest " + i + " " + pos);
          h.assertTrue(
              l.isEmptyBlock(pos.above()) && l.getBlockState(pos.below()).isSolid(),
              "clearance " + pos);
          var chest = (ChestBlockEntity) l.getBlockEntity(pos);
          var items = new ArrayList<ItemStack>();
          for (int j = 0; j < chest.getContainerSize(); j++) {
            var stack = chest.getItem(j);
            if (!stack.isEmpty()) items.add(stack);
          }
          boolean vault = i >= Cathedral.FIRST_VAULT;
          for (var name : List.of("regeneration_5_10m", "resistance_4_10m")) {
            if (vault)
              h.assertTrue(
                  items.stream()
                      .anyMatch(
                          s -> ItemStack.isSameItemSameTags(s, Rewards.GIFTS.get(name).get())),
                  "missing " + name);
          }
          h.assertTrue(
              items.stream().filter(s -> s.is(Items.POTION)).mapToInt(ItemStack::getCount).sum()
                  == (vault ? 2 : 1),
              "potions " + i);
          if (vault)
            for (var item :
                List.of(Items.ENCHANTED_BOOK, Items.NETHERITE_INGOT, Items.ENCHANTED_GOLDEN_APPLE))
              h.assertTrue(items.stream().anyMatch(s -> s.is(item)), "vault " + item);
        }
        h.assertTrue(spots.size() == 12, "chest count");
        System.out.println("CATHEDRAL_CHESTS 10 regular + 2 vaults, loot verified");
        System.out.println(
            "CATHEDRAL_GENERATED " + dim.location() + " " + o + " cages=" + distinct.size());
        found = true;
        break;
      }
      h.assertTrue(found, "cathedral not found " + dim);
    }
    h.succeed();
  }

  @GameTest(template = "test_cell")
  public static void cathedralUpgrade(GameTestHelper h) {
    var l = h.getLevel();
    var o = h.absolutePos(new BlockPos(3, 2, 3)).atY(182);
    var ctx = StructurePieceSerializationContext.fromLevel(l);
    var fresh = new Cathedral(o.getX(), o.getY(), o.getZ());
    var cp = new ChunkPos(o);
    var tag = fresh.createTag(ctx);
    tag.remove(Cathedral.CHEST_KEY);
    var old = new Cathedral(tag);
    var cells = Cathedral.CHESTS.stream().map(o::offset).toList();
    try {
      for (var d : Cathedral.CHESTS) {
        var p = o.offset(d);
        for (var dir : Direction.Plane.HORIZONTAL) l.getChunkAt(p.relative(dir));
        l.setBlockAndUpdate(
            p.below(), Cathedral.design(d.getX(), d.getY() - 1, d.getZ()).defaultBlockState());
      }
      h.assertTrue(
          fresh.upgradeChests(l, cp) && l.isEmptyBlock(cells.get(0)),
          "new layout already complete");
      l.setBlockAndUpdate(cells.get(0), Blocks.GLASS.defaultBlockState());
      l.setBlockAndUpdate(cells.get(1).above(), Blocks.STONE.defaultBlockState());
      l.setBlockAndUpdate(cells.get(2), Blocks.CHEST.defaultBlockState());
      var owned = (ChestBlockEntity) l.getBlockEntity(cells.get(2));
      owned.setItem(0, new ItemStack(Items.APPLE));
      l.setBlockAndUpdate(cells.get(3).below(), Blocks.DIRT.defaultBlockState());
      h.assertTrue(old.upgradeChests(l, cp), "old layout complete");
      h.assertTrue(
          l.getBlockState(cells.get(0)).is(Blocks.GLASS)
              && l.isEmptyBlock(cells.get(1))
              && l.isEmptyBlock(cells.get(3)),
          "build preserved");
      h.assertTrue(
          l.getBlockEntity(cells.get(2)) == owned && owned.getItem(0).is(Items.APPLE),
          "player chest retained");
      for (int i = 4; i < cells.size(); i++) {
        var c = l.getBlockEntity(cells.get(i));
        h.assertTrue(
            c instanceof ChestBlockEntity
                && c.saveWithoutMetadata()
                    .getString("LootTable")
                    .equals(Cathedral.loot(i).toString()),
            "upgrade " + i);
      }
      l.removeBlock(cells.get(0), false);
      l.removeBlock(cells.get(11), false);
      var restored = new Cathedral(old.createTag(ctx));
      h.assertTrue(
          restored.upgradeChests(l, cp)
              && l.isEmptyBlock(cells.get(0))
              && l.isEmptyBlock(cells.get(11)),
          "no re-population after reload");
    } finally {
      for (var p : cells) {
        if (l.getBlockEntity(p) instanceof ChestBlockEntity c) c.clearContent();
        l.removeBlock(p, false);
        l.removeBlock(p.above(), false);
        l.removeBlock(p.below(), false);
      }
    }
    h.succeed();
  }
}
