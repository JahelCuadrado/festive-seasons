package com.einsteinmods.festiveseasons.client.sound;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveLook;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * A far-off music box playing a short carol phrase every 10 to 20 minutes in the Overworld, on the
 * Ambient/Environment volume. The clips ({@code sounds.json} picks one) are made by {@code
 * tools/synthesize_music_box.py}. Shares {@link AmbientSlot} with the sleigh bells, so the two
 * never overlap. Per client tick: one volatile read and one counter decrement; the only allocation
 * is the sound instance, every 10 to 20 minutes.
 */
public final class MusicBox {
  private static final SoundEvent MUSIC_BOX =
      SoundEvent.createVariableRangeEvent(FestiveSeasons.id("ambient.music_box"));
  private static final int TICKS_PER_MINUTE = 20 * 60;
  private static final int MINIMUM_PAUSE_TICKS = 10 * TICKS_PER_MINUTE;
  private static final int MAXIMUM_PAUSE_TICKS = 20 * TICKS_PER_MINUTE;

  /** Pitch 1: the carol stays in tune. */
  private static final float PITCH = 1.0F;

  private static final float VOLUME = 0.6F;
  private static final int NOT_SCHEDULED = -1;

  private final RandomSource random = RandomSource.create();
  private final AmbientSlot slot;
  private int ticksLeft = NOT_SCHEDULED;

  MusicBox(AmbientSlot slot) {
    this.slot = slot;
  }

  public void tick(Minecraft minecraft) {
    FestiveLook look = FestiveSeasonsState.look();
    if (!look.musicBox()
        || minecraft.level == null
        || minecraft.player == null
        || minecraft.isPaused()
        || minecraft.level.dimension() != Level.OVERWORLD) {
      return;
    }
    if (ticksLeft == NOT_SCHEDULED) {
      ticksLeft =
          MINIMUM_PAUSE_TICKS + random.nextInt(MAXIMUM_PAUSE_TICKS - MINIMUM_PAUSE_TICKS + 1);
      return;
    }
    if (--ticksLeft > 0) {
      return;
    }
    if (slot.isBusy(minecraft.getSoundManager())) {
      ticksLeft = AmbientSlot.RETRY_TICKS;
      return;
    }
    ticksLeft = NOT_SCHEDULED;
    slot.play(
        minecraft.getSoundManager(),
        SimpleSoundInstance.forLocalAmbience(MUSIC_BOX, PITCH, VOLUME));
  }
}
