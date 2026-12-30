package mhd;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import software.bernie.geckolib.animatable.GeoItem;

record SyncDomainWandPacket(InteractionHand hand, long id, int radius, int mode) {
  record Open(InteractionHand hand, long id, int radius, int mode) {}

  static void setup() {
    Entry.CH
        .messageBuilder(Open.class, 2, NetworkDirection.PLAY_TO_CLIENT)
        .encoder((m, b) -> b.writeEnum(m.hand).writeLong(m.id).writeInt(m.radius).writeInt(m.mode))
        .decoder(
            b ->
                new Open(b.readEnum(InteractionHand.class), b.readLong(), b.readInt(), b.readInt()))
        .consumerMainThread(
            (m, c) ->
                DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> DomainWandConfigScreen.show(m)))
        .add();
    Entry.CH
        .messageBuilder(SyncDomainWandPacket.class, 3, NetworkDirection.PLAY_TO_SERVER)
        .encoder((m, b) -> b.writeEnum(m.hand).writeLong(m.id).writeInt(m.radius).writeInt(m.mode))
        .decoder(
            b ->
                new SyncDomainWandPacket(
                    b.readEnum(InteractionHand.class), b.readLong(), b.readInt(), b.readInt()))
        .consumerMainThread((m, c) -> m.apply(c.get().getSender()))
        .add();
  }

  static void open(ServerPlayer p, InteractionHand hand) {
    var stack = p.getItemInHand(hand);
    if (!stack.is(Main.DOMAIN_WAND.get()) || p.isUsingItem() || p.isSpectator()) return;
    long id = GeoItem.getOrAssignId(stack, p.serverLevel());
    p.containerMenu.broadcastChanges();
    Entry.CH.send(
        PacketDistributor.PLAYER.with(() -> p),
        new Open(
            hand, id, DomainExpansionWandItem.radius(stack), DomainExpansionWandItem.mode(stack)));
  }

  void apply(ServerPlayer p) {
    if (p == null || !p.isAlive() || p.isSpectator() || p.isUsingItem()) return;
    var stack = p.getItemInHand(hand);
    if (!stack.is(Main.DOMAIN_WAND.get())
        || !stack.hasTag()
        || !stack.getTag().contains(GeoItem.ID_NBT_KEY, 4)
        || GeoItem.getId(stack) != id) return;
    DomainExpansionWandItem.configure(stack, radius, mode);
    p.getInventory().setChanged();
    p.containerMenu.broadcastChanges();
  }
}
