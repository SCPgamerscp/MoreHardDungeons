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
public class HolyKnightAliceRenderer extends GeoEntityRenderer<HolyKnightAliceEntity> {
  @SubscribeEvent
  public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
    event.registerEntityRenderer(Main.ALICE.get(), HolyKnightAliceRenderer::new);
  }

  public HolyKnightAliceRenderer(EntityRendererProvider.Context ctx) {
    super(ctx, new Model());
    shadowRadius = .44f;
    withScale(.78f);
  }

  @Override
  protected float getDeathMaxRotation(HolyKnightAliceEntity e) {
    return 0;
  }

  @Override
  public void preRender(
      PoseStack pose,
      HolyKnightAliceEntity e,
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
    model.getBone("potion_bottle").ifPresent(bone -> bone.setHidden(!e.isDrinkingPotion()));
  }

  static class Model extends GeoModel<HolyKnightAliceEntity> {
    public ResourceLocation getModelResource(HolyKnightAliceEntity e) {
      return Main.key("geo/holy_knight_alice.geo.json");
    }

    public ResourceLocation getAnimationResource(HolyKnightAliceEntity e) {
      return Main.key("animations/holy_knight_alice.animation.json");
    }

    public ResourceLocation getTextureResource(HolyKnightAliceEntity e) {
      return Main.key("textures/entity/holy_knight_alice.png");
    }
  }
}
