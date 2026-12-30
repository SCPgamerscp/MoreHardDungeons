package mhd;

import static mhd.DomainExpansionWandItem.KEY;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.GeoItem;

final class DomainWandConfigScreen extends Screen {
  final ItemStack preview = new ItemStack(Main.DOMAIN_WAND.get());
  boolean restart = true;
  private final SyncDomainWandPacket.Open open;
  private int radius, mode;

  static void show(SyncDomainWandPacket.Open open) {
    Minecraft.getInstance().setScreen(new DomainWandConfigScreen(open));
  }

  private DomainWandConfigScreen(SyncDomainWandPacket.Open open) {
    super(Component.translatable(KEY + "title"));
    this.open = open;
    radius = open.radius();
    mode = open.mode();
    preview.getOrCreateTag().putLong(GeoItem.ID_NBT_KEY, -2);
    DomainExpansionWandItem.configure(preview, radius, mode);
  }

  private Component label() {
    return Component.translatable(KEY + (mode == 0 ? "heal" : "harm"))
        .withStyle(style -> style.withColor(mode == 0 ? 0xff9bbe : 0xd1a5ff));
  }

  @Override
  protected void init() {
    int x = width / 2 - 122, y = height / 2 - 83;
    addRenderableWidget(
        Button.builder(
                label(),
                b -> {
                  mode = 1 - mode;
                  b.setMessage(label());
                  DomainExpansionWandItem.configure(preview, radius, mode);
                  restart = true;
                })
            .bounds(x + 97, y + 49, 134, 20)
            .build());
    addRenderableWidget(
        new AbstractSliderButton(
            x + 97,
            y + 90,
            134,
            20,
            Component.translatable(KEY + "radius", radius),
            (radius - 1) / 31d) {
          @Override
          protected void updateMessage() {
            setMessage(Component.translatable(KEY + "radius", radius));
          }

          @Override
          protected void applyValue() {
            radius = 1 + (int) Math.round(value * 31);
            value = (radius - 1) / 31d;
          }
        });
    addRenderableWidget(
        Button.builder(Component.translatable("gui.cancel"), b -> onClose())
            .bounds(x + 13, y + 133, 106, 20)
            .build());
    addRenderableWidget(
        Button.builder(
                Component.translatable("gui.done"),
                b -> {
                  Entry.CH.sendToServer(
                      new SyncDomainWandPacket(open.hand(), open.id(), radius, mode));
                  onClose();
                })
            .bounds(x + 125, y + 133, 106, 20)
            .build());
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  @Override
  public void render(GuiGraphics g, int mx, int my, float partial) {
    renderBackground(g);
    int x = width / 2 - 122, y = height / 2 - 83;
    int accent = mode == 0 ? 0xffff8faf : 0xffbc94ff;
    g.fill(x - 2, y - 2, x + 246, y + 168, 0xff140e22);
    g.fill(x - 1, y - 1, x + 245, y + 167, 0xffb79862);
    g.fillGradient(x, y, x + 244, y + 166, 0xff27203f, 0xff100e20);
    g.fill(x + 13, y + 27, x + 231, y + 28, 0xff756045);
    g.drawCenteredString(font, title, width / 2, y + 10, 0xffffdf9c);
    g.drawString(font, Component.translatable(KEY + "effect"), x + 98, y + 36, accent);
    g.drawString(font, Component.translatable(KEY + "range"), x + 98, y + 77, 0xff9cddec);
    g.drawString(font, "1", x + 98, y + 113, 0xffc3bcd8);
    g.drawString(font, "32", x + 231 - font.width("32"), y + 113, 0xffc3bcd8);
    int cx = x + 49, cy = y + 78;
    for (int i = 0; i < 64; i++) {
      double a = i * Math.PI / 32;
      int r = i % 8 == 0 ? 35 : 32;
      int px = cx + (int) Math.round(Math.cos(a) * r), py = cy + (int) Math.round(Math.sin(a) * r);
      int size = i % 8 == 0 ? 3 : 1;
      g.fill(px, py, px + size, py + size, i % 8 == 0 ? accent : 0xff79628f);
    }
    g.pose().pushPose();
    g.pose().translate(cx - 31, cy - 31, 0);
    g.pose().scale(3.875f, 3.875f, 1);
    g.renderItem(preview, 0, 0);
    g.pose().popPose();
    super.render(g, mx, my, partial);
  }
}
