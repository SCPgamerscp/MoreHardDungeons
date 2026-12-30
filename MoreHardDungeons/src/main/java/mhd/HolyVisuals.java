package mhd;

import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid = Main.ID, value = Dist.CLIENT)
public class HolyVisuals {
  record Trail(LightArts.Flash shape, long end) {}

  static final List<Trail> trails = new ArrayList<>();
  static final Vec3 UP = new Vec3(0, 1, 0);
  static Object world;

  static void show(LightArts.Flash f) {
    var l = Minecraft.getInstance().level;
    if (l == null) return;
    if (world != l) {
      world = l;
      trails.clear();
    }
    trails.add(new Trail(f, l.getGameTime() + f.life()));
    if (f.type() == LightArts.Shape.FAN || f.type() == LightArts.Shape.GLYPH) {
      boolean fan = f.type() == LightArts.Shape.FAN;
      for (int i = 0; i <= 42; i++) {
        double angle = fan ? (i / 21. - 1) * Math.PI / 3 : i * Math.PI / 21;
        Vec3 p =
            f.start()
                .add(f.end().subtract(f.start()).normalize().yRot((float) angle).scale(f.width()));
        l.addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, 0, .01, 0);
      }
    }
  }

  @SubscribeEvent
  public static void clear(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) {
    world = null;
    trails.clear();
  }

  @SubscribeEvent
  public static void render(RenderLevelStageEvent ev) {
    if (ev.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || trails.isEmpty()) return;
    var mc = Minecraft.getInstance();
    if (mc.level != world) {
      world = null;
      trails.clear();
      return;
    }
    long time = mc.level.getGameTime();
    trails.removeIf(t -> time >= t.end);
    var stack = ev.getPoseStack();
    var cam = ev.getCamera().getPosition();
    stack.pushPose();
    stack.translate(-cam.x, -cam.y, -cam.z);
    var buffers = mc.renderBuffers().bufferSource();
    var type = RenderType.lightning();
    var ctx = new Draw(buffers.getBuffer(type), stack.last().pose(), cam);
    for (var t : trails)
      ctx.draw(t.shape, (float) Math.min(1, (t.end - time) / (double) t.shape.life() + .15));
    buffers.endBatch(type);
    stack.popPose();
  }

  record Draw(VertexConsumer out, Matrix4f mat, Vec3 eye) {
    void v(Vec3 a, int color, int alpha) {
      out.vertex(mat, (float) a.x, (float) a.y, (float) a.z)
          .color(255, (color >> 8) & 255, color & 255, alpha)
          .endVertex();
    }

    void line(Vec3 a, Vec3 b, double size, float opacity) {
      Vec3 d = b.subtract(a), s = d.cross(eye.subtract(a)).normalize();
      if (s.lengthSqr() < .01) s = LightArts.side(d);
      for (int i = 0; i < 2; i++) {
        Vec3 w = s.scale(i == 0 ? size * 1.6 : size * .55);
        int c = i == 0 ? 0x9a10 : 0xf9be, alpha = (int) ((i == 0 ? 92 : 245) * opacity);
        v(a.subtract(w), c, alpha);
        v(a.add(w), c, alpha);
        v(b.add(w), c, alpha);
        v(b.subtract(w), c, alpha);
      }
    }

    void draw(LightArts.Flash f, float power) {
      var a = f.start();
      var b = f.end();
      var d = b.subtract(a).normalize();
      var s = LightArts.side(d);
      var w = f.width();
      switch (f.type()) {
        case LINE -> line(a, b, w, power);
        case SWORD -> {
          var h = a.lerp(b, .78);
          line(a, h, w, power);
          line(h, b, w * .47, power);
          line(h.add(s.scale(.37)), h.subtract(s.scale(.37)), .065, power);
        }
        case BEAM -> {
          line(a, b, w * .72, power);
          var u = s.cross(d);
          for (int i = 0; i < 10; i++) {
            var delta =
                s.scale(Math.cos(i * Math.PI / 5) * w).add(u.scale(Math.sin(i * Math.PI / 5) * w));
            line(a.add(delta), b.add(delta), w * .043, power);
          }
        }
        case FAN, GLYPH, SLASH -> {
          boolean fan = f.type() != LightArts.Shape.GLYPH;
          double arc = fan ? Math.PI / 3 : Math.PI;
          Vec3 prev = null;
          for (int i = 0; i <= 48; i++) {
            var p = a.add(d.yRot((float) ((i / 24. - 1) * arc)).scale(w));
            if (prev != null) line(prev, p, f.type() == LightArts.Shape.SLASH ? .15 : .046, power);
            if (fan && (i == 0 || i == 48) || !fan && i % 8 == 0) line(a, p, .04, power);
            prev = p;
          }
        }
      }
    }
  }
}
