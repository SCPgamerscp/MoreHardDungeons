package mhd;

import com.mojang.blaze3d.audio.Channel;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.*;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

@Mod.EventBusSubscriber(modid = Main.ID, value = Dist.CLIENT)
public class Audio {
  static Loop loop, paused;
  static int refresh;

  @SubscribeEvent
  public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
    Entry.clientTrack = "";
    if (paused != null) paused.end();
    paused = null;
    if (loop != null) loop.end();
    loop = null;
  }

  @SubscribeEvent
  public static void sound(PlaySoundEvent e) {
    if (loop != null
        && e.getSound() != null
        && e.getSound().getSource() == SoundSource.MUSIC
        && !(e.getSound() instanceof Loop)) e.setSound(null);
  }

  @SubscribeEvent
  public static void tick(TickEvent.ClientTickEvent event) {
    if (event.phase != TickEvent.Phase.END) return;
    var mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null || mc.isPaused()) return;
    var manager = mc.getSoundManager();
    boolean boss =
        !mc.level
            .getEntitiesOfClass(
                MuscleKingEntity.class,
                mc.player.getBoundingBox().inflate(64),
                b -> b.isAlive() && mc.player.distanceToSqr(b) <= 4096)
            .isEmpty();
    String next = Entry.clientTrack;
    if (boss && exists(mc, "muscle_king")) next = "muscle_king";
    boolean alice =
        !mc.level
            .getEntitiesOfClass(
                HolyKnightAliceEntity.class,
                mc.player.getBoundingBox().inflate(64),
                b -> b.isAlive() && mc.player.distanceToSqr(b) <= 4096)
            .isEmpty();
    if (alice && exists(mc, "holy_knight_alice")) next = "holy_knight_alice";
    var sisters =
        mc.level.getEntitiesOfClass(
            NunMariaEntity.class,
            mc.player.getBoundingBox().inflate(64),
            b -> b.isAlive() && mc.player.distanceToSqr(b) <= 4096);
    if (!sisters.isEmpty()) {
      if (sisters.stream().anyMatch(NunMariaEntity::isNoMercyMode)
          && exists(mc, "nun_maria_phase2")) next = "nun_maria_phase2";
      else if (exists(mc, "nun_maria_phase1")) next = "nun_maria_phase1";
    }
    boolean fighting =
        next.startsWith("nun_maria_phase")
            || next.equals("muscle_king")
            || next.equals("holy_knight_alice");
    if (paused != null) {
      if (!Entry.clientTrack.equals(paused.id)) {
        paused.end();
        paused = null;
      } else if (fighting && refresh % 20 == 0) control(manager, paused, true);
    }
    if (loop != null && !loop.id.equals(next)) {
      if (fighting && loop.id.equals(Entry.clientTrack) && control(manager, loop, true))
        paused = loop;
      else loop.fade = true;
      loop = null;
      refresh = 0;
    }
    if (loop != null) {
      if (++refresh % 40 == 0 && !manager.isActive(loop)) {
        loop.end();
        loop = null;
      } else return;
    }
    if (paused != null && paused.id.equals(next)) {
      if (control(manager, paused, false)) {
        loop = paused;
        paused = null;
        return;
      }
      paused.end();
      paused = null;
    }
    if (next.isEmpty()
        || mc.options.getSoundSourceVolume(SoundSource.MUSIC) <= 0
        || !exists(mc, next)) return;
    var track =
        next.equals("nun_maria_phase2")
            ? Main.PHASE2.get()
            : next.equals("nun_maria_phase1")
                ? Main.PHASE1.get()
                : next.equals("holy_knight_alice")
                    ? Main.ALICE_MUSIC.get()
                    : next.equals("muscle_king")
                        ? Main.ROYAL_MUSIC.get()
                        : Main.TRACKS
                            .get(Kind.valueOf(next.toUpperCase(java.util.Locale.ROOT)))
                            .get();
    mc.getMusicManager().stopPlaying();
    loop = new Loop(next, track);
    manager.play(loop);
  }

  static boolean exists(Minecraft mc, String id) {
    return mc.getResourceManager().getResource(Main.key("sounds/music/" + id + ".ogg")).isPresent();
  }

  // Pause the individual streamed channel on the audio thread, leaving effects audible.
  static boolean control(SoundManager manager, Loop track, boolean pause) {
    SoundEngine engine =
        ObfuscationReflectionHelper.getPrivateValue(SoundManager.class, manager, "f_120349_");
    Map<SoundInstance, ChannelAccess.ChannelHandle> channels =
        ObfuscationReflectionHelper.getPrivateValue(SoundEngine.class, engine, "f_120226_");
    var handle = channels.get(track);
    if (handle == null || handle.isStopped()) return false;
    handle.execute(pause ? Channel::pause : Channel::unpause);
    return true;
  }

  static class Loop extends AbstractTickableSoundInstance {
    final String id;
    boolean fade;

    Loop(String id, SoundEvent sound) {
      super(sound, SoundSource.MUSIC, RandomSource.create());
      this.id = id;
      looping = true;
      relative = true;
      attenuation = SoundInstance.Attenuation.NONE;
      volume = 1;
    }

    public void tick() {
      if (fade && (volume -= 1f / 60f) <= 0) end();
    }

    void end() {
      stop();
    }
  }
}
