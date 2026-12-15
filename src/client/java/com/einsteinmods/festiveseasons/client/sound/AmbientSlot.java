package com.einsteinmods.festiveseasons.client.sound;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import org.jspecify.annotations.Nullable;

/**
 * One far-off Christmas sound at a time: the sleigh bells and the music box share this slot, so
 * they never play over each other. A sound that comes due while the slot is busy waits a little.
 */
final class AmbientSlot {
  /** How long a sound that found the slot busy waits before trying again: 20 seconds. */
  static final int RETRY_TICKS = 20 * 20;

  private @Nullable SoundInstance playing;

  boolean isBusy(SoundManager sounds) {
    SoundInstance current = playing;
    return current != null && sounds.isActive(current);
  }

  void play(SoundManager sounds, SoundInstance sound) {
    playing = sound;
    sounds.play(sound);
  }
}
