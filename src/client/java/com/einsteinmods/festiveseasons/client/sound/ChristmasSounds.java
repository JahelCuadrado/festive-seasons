package com.einsteinmods.festiveseasons.client.sound;

import net.minecraft.client.Minecraft;

/** The far-off Christmas sounds: sleigh bells and the music box, one at a time. */
public final class ChristmasSounds {
  private final AmbientSlot slot = new AmbientSlot();
  private final SleighBells sleighBells = new SleighBells(slot);
  private final MusicBox musicBox = new MusicBox(slot);

  public void tick(Minecraft minecraft) {
    sleighBells.tick(minecraft);
    musicBox.tick(minecraft);
  }
}
