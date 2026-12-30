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
public class MuscleKingRenderer extends GeoEntityRenderer<MuscleKingEntity> {
  @SubscribeEvent
  public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
    event.registerEntityRenderer(Main.KING.get(), MuscleKingRenderer::new);
  }

  public MuscleKingRenderer(EntityRendererProvider.Context ctx) {
    super(ctx, new Model());
    shadowRadius = 1.45f;
    withScale(.88f);
  }

  @Override
  protected float getDeathMaxRotation(MuscleKingEntity e) {
    return 0;
  }

  @Override
  public void preRender(
      PoseStack pose,
      MuscleKingEntity e,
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
    model.getBone("protein_shaker").ifPresent(bone -> bone.setHidden(!e.isDrinkingProtein()));
  }

  static class Model extends GeoModel<MuscleKingEntity> {
    public ResourceLocation getModelResource(MuscleKingEntity e) {
      return Main.key("geo/muscle_king.geo.json");
    }

    public ResourceLocation getAnimationResource(MuscleKingEntity e) {
      return Main.key("animations/muscle_king.animation.json");
    }

    public ResourceLocation getTextureResource(MuscleKingEntity e) {
      return Main.key("textures/entity/muscle_king.png");
    }
  }
}
