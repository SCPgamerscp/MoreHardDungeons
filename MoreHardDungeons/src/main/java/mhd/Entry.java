package mhd;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod.EventBusSubscriber(modid = Main.ID)
public class Entry {
  record Zone(Kind kind, BoundingBox box, boolean pendingChests) {}

  record Change(String id) {}

  private static final Map<ServerPlayer, Zone> inside = new WeakHashMap<>();
  static String clientTrack = "";
  static final SimpleChannel CH =
      NetworkRegistry.newSimpleChannel(Main.key("area"), () -> "4", "4"::equals, "4"::equals);

  static void setup() {
    LightArts.setup();
    SyncDomainWandPacket.setup();
    DomainClouds.setup();
    CH.messageBuilder(Change.class, 0, NetworkDirection.PLAY_TO_CLIENT)
        .encoder((msg, buf) -> buf.writeUtf(msg.id()))
        .decoder(buf -> new Change(buf.readUtf(64)))
        .consumerMainThread((msg, ctx) -> clientTrack = msg.id())
        .add();
  }

  static void clear(ServerPlayer p) {
    CH.send(PacketDistributor.PLAYER.with(() -> p), new Change(""));
  }

  @SubscribeEvent
  public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
    if (event.getEntity() instanceof ServerPlayer p) inside.remove(p);
  }

  @SubscribeEvent
  public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
    if (event.getEntity() instanceof ServerPlayer p) {
      inside.remove(p);
      clear(p);
    }
  }

  @SubscribeEvent
  public static void move(TickEvent.PlayerTickEvent event) {
    if (event.phase != TickEvent.Phase.END
        || !(event.player instanceof ServerPlayer p)
        || !p.isAlive()) return;
    Zone old = inside.get(p);
    boolean staying = old != null && old.box.isInside(p.blockPosition());
    if (staying && (!old.pendingChests() || p.tickCount % 40 != 0)) return;
    for (var start :
        p.serverLevel()
            .structureManager()
            .startsForStructure(p.chunkPosition(), s -> s instanceof Fortress)) {
      if (!start.getBoundingBox().isInside(p.blockPosition())) continue;
      Kind k = ((Fortress) start.getStructure()).kind;
      boolean pending = false;
      if (k == Kind.CATHEDRAL_OF_MERCY) {
        for (var piece : start.getPieces())
          if (piece instanceof Cathedral cathedral)
            pending |= !cathedral.upgradeChests(p.serverLevel(), start.getChunkPos());
      }
      inside.put(p, new Zone(k, start.getBoundingBox(), pending));
      if (staying) return;
      p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 65, 20));
      p.connection.send(
          new ClientboundSetSubtitleTextPacket(k.subtitle().copy().withStyle(ChatFormatting.RED)));
      p.connection.send(
          new ClientboundSetTitleTextPacket(k.title().copy().withStyle(ChatFormatting.GOLD)));
      CH.send(PacketDistributor.PLAYER.with(() -> p), new Change(k.id()));
      return;
    }
    if (inside.remove(p) != null) clear(p);
  }

  @SubscribeEvent
  public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
    if (event.getEntity() instanceof ServerPlayer p) {
      inside.remove(p);
      clear(p);
    }
  }
}
