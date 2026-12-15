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
 * Far-off sleigh bells now and then while playing in the Overworld, on the Ambient/Environment
 * volume. The clips (several, picked at random by {@code sounds.json}) are made by {@code
 * tools/synthesize_bells.py}. Per client tick: one volatile read and one counter decrement; the
 * only allocation is the sound instance, every few minutes. Shares {@link AmbientSlot} with the
 * music box: never plays over it.
 */
public final class SleighBells {
  private static final SoundEvent SLEIGH_BELLS =
      SoundEvent.createVariableRangeEvent(FestiveSeasons.id("ambient.sleigh_bells"));
  private static final float VOLUME = 0.6F;
  private static final float PITCH_SPREAD = 0.08F;
  private static final int NOT_SCHEDULED = -1;

  private final RandomSource random = RandomSource.create();
  private final AmbientSlot slot;
  private int ticksLeft = NOT_SCHEDULED;

  SleighBells(AmbientSlot slot) {
    this.slot = slot;
  }

  public void tick(Minecraft minecraft) {
    FestiveLook look = FestiveSeasonsState.look();
    if (!look.sleighBells()
        || minecraft.level == null
        || minecraft.player == null
        || minecraft.isPaused()
        || minecraft.level.dimension() != Level.OVERWORLD) {
      return;
    }
    if (ticksLeft == NOT_SCHEDULED) {
      ticksLeft = look.bellFrequency().pauseTicks(random.nextDouble());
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
    float pitch = 1.0F + (random.nextFloat() - 0.5F) * 2.0F * PITCH_SPREAD;
    slot.play(
        minecraft.getSoundManager(),
        SimpleSoundInstance.forLocalAmbience(SLEIGH_BELLS, pitch, VOLUME));
  }
}
