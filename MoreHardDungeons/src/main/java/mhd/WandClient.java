package mhd;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Main.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WandClient {
  @SubscribeEvent
  public static void register(
      net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers e) {
    e.registerEntityRenderer(
        Main.DOMAIN.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
  }

  @SubscribeEvent
  public static void setup(FMLClientSetupEvent e) {
    e.enqueueWork(
        () ->
            ItemProperties.register(
                Main.WAND.get(),
                Main.key("wand_mode"),
                (stack, level, entity, seed) -> PotionWandItem.mode(stack) * .25f));
  }
}
