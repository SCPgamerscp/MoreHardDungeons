package mhd;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Main.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ArmedIllagers {
  // The server's ForgeData isn't synchronized. The hand stack already is.
  public static boolean marked(AbstractIllager mob) {
    var tag = mob.getMainHandItem().getTag();
    return tag != null && tag.getBoolean(Guard.SHOW_WEAPON);
  }

  public static boolean needsLayer(AbstractIllager mob) {
    if (!marked(mob)) return false;
    if (mob instanceof Vindicator) return !mob.isAggressive();
    if (mob instanceof Illusioner i) return !i.isCastingSpell() && !i.isAggressive();
    return false;
  }

  @SubscribeEvent
  public static void add(EntityRenderersEvent.AddLayers e) {
    attach(e, EntityType.VINDICATOR);

    attach(e, EntityType.ILLUSIONER);
  }

  private static <T extends AbstractIllager> void attach(
      EntityRenderersEvent.AddLayers event, EntityType<T> type) {
    LivingEntityRenderer<T, IllagerModel<T>> r = event.getRenderer(type);
    if (r == null || !(r.getModel() instanceof IllagerModel<?>)) return;
    r.addLayer(
        new ItemInHandLayer<T, IllagerModel<T>>(r, event.getContext().getItemInHandRenderer()) {
          @Override
          public void render(
              PoseStack pose,
              MultiBufferSource buffer,
              int light,
              T mob,
              float walk,
              float amount,
              float partial,
              float age,
              float yaw,
              float pitch) {
            if (needsLayer(mob))
              super.render(pose, buffer, light, mob, walk, amount, partial, age, yaw, pitch);
          }
        });
  }
}
