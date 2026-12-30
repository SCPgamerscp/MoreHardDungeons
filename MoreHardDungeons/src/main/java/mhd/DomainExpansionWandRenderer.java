package mhd;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class DomainExpansionWandRenderer extends GeoItemRenderer<DomainExpansionWandItem> {
  private static final ResourceLocation HEAL = Main.key("textures/item/domain_expansion_wand.png");
  private static final ResourceLocation HARM =
      Main.key("textures/item/domain_expansion_wand_harm.png");
  private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
  private static final RawAnimation ACTIVE = RawAnimation.begin().thenLoop("channeling");
  private static final RawAnimation OPEN =
      RawAnimation.begin().thenPlay("gui_open").thenLoop("idle");

  public DomainExpansionWandRenderer() {
    super(new Model());
  }

  @Override
  public ResourceLocation getTextureLocation(DomainExpansionWandItem item) {
    var current = getCurrentItemStack();
    return current != null && DomainExpansionWandItem.mode(current) == 1 ? HARM : HEAL;
  }

  static PlayState animate(AnimationState<DomainExpansionWandItem> state) {
    ItemStack stack = state.getData(DataTickets.ITEMSTACK);
    var client = Minecraft.getInstance();
    if (client.screen instanceof DomainWandConfigScreen screen && stack == screen.preview) {
      if (screen.restart) {
        state.getController().forceAnimationReset();
        screen.restart = false;
      }
      return state.setAndContinue(OPEN);
    }
    if (stack != null && client.level != null) {
      long id = GeoItem.getId(stack);
      for (var p : client.level.players()) {
        var held = p.getUseItem();
        if (p.isUsingItem()
            && held.is(stack.getItem())
            && (held == stack || (id != Long.MAX_VALUE && id == GeoItem.getId(held))))
          return state.setAndContinue(ACTIVE);
      }
    }
    return state.setAndContinue(IDLE);
  }

  private static final class Model extends GeoModel<DomainExpansionWandItem> {
    @Override
    public void applyMolangQueries(DomainExpansionWandItem item, double tick) {
      // A menu or recipe viewer can render the wand before a world exists.
      if (Minecraft.getInstance().level != null) super.applyMolangQueries(item, tick);
    }

    @Override
    public ResourceLocation getModelResource(DomainExpansionWandItem item) {
      return Main.key("geo/domain_expansion_wand.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(DomainExpansionWandItem item) {
      return HEAL;
    }

    @Override
    public ResourceLocation getAnimationResource(DomainExpansionWandItem item) {
      return Main.key("animations/domain_expansion_wand.animation.json");
    }
  }
}
