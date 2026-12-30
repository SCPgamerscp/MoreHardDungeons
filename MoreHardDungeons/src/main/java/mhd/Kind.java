package mhd;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum Kind {
  CATACOMBS(5, 19),
  PIG(5, 18),
  GOLEM(5, 20),
  WARDEN(6, 26),
  ICE(5, 16),
  CASTLE(6, 22),
  SKYTREE(6, 28),
  MUSCLE_ARENA(10, 0),
  SILVER_HOLY_CASTLE(10, 0),
  CATHEDRAL_OF_MERCY(10, 0);
  public final int rank, radius;

  Kind(int rank, int radius) {
    this.rank = rank;
    this.radius = radius;
  }

  public String id() {
    return name().toLowerCase(Locale.ROOT);
  }

  public Component title() {
    return Component.translatable("area.more_hard_dungeons." + id());
  }

  public Component subtitle() {
    return Component.translatable(
        "rank.more_hard_dungeons", rank, Component.translatable("rank.more_hard_dungeons." + rank));
  }
}
