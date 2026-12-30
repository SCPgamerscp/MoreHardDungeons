package mhd;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid = Main.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class NunMariaRenderer extends GeoEntityRenderer<NunMariaEntity> {
  @SubscribeEvent
  public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
    event.registerEntityRenderer(Main.MARIA.get(), NunMariaRenderer::new);
    event.registerEntityRenderer(
        Main.MIX.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
  }

  public NunMariaRenderer(EntityRendererProvider.Context ctx) {
    super(ctx, new Model());
    shadowRadius = .44f;
    withScale(.59f);
  }

  @Override
  protected float getDeathMaxRotation(NunMariaEntity e) {
    return 0;
  }

  @Override
  public void preRender(
      PoseStack pose,
      NunMariaEntity e,
      BakedGeoModel model,
      MultiBufferSource buffers,
      VertexConsumer consumer,
      boolean repeat,
      float partial,
      int light,
      int overlay,
      float r,
      float g,
      float b,
      float alpha) {
    super.preRender(
        pose, e, model, buffers, consumer, repeat, partial, light, overlay, r, g, b, alpha);
    model
        .getBone("potion_bottle")
        .ifPresent(bone -> bone.setHidden(!e.isDrinkingPotion() && !e.isThrowingPotion()));
  }

  static class Model extends GeoModel<NunMariaEntity> {
    public ResourceLocation getModelResource(NunMariaEntity e) {
      return Main.key("geo/nun_maria.geo.json");
    }

    public ResourceLocation getAnimationResource(NunMariaEntity e) {
      return Main.key("animations/nun_maria.animation.json");
    }

    public ResourceLocation getTextureResource(NunMariaEntity e) {
      return Main.key("textures/entity/nun_maria.png");
    }
  }
}
