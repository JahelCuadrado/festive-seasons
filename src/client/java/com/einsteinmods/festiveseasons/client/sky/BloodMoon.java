package com.einsteinmods.festiveseasons.client.sky;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.BloodMoonNights;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import org.joml.Vector4f;

/**
 * A red moon on some Halloween nights ({@link BloodMoonNights}): vanilla's own moon with its colour
 * multiplied, so any resource pack's moon turns red too. Only the moon changes, not the light.
 *
 * <p>Per client tick: one settings read and, at Halloween, one clock lookup and a hash. Per frame:
 * one boolean, no extra draw and no allocation.
 */
public final class BloodMoon {
  private static final float GREEN = 0.2F;
  private static final float BLUE = 0.14F;

  private static boolean red;

  private BloodMoon() {}

  /** Client tick: whether tonight's moon is red. */
  public static void tick(Minecraft minecraft) {
    ClientLevel level = minecraft.level;
    if (level == null || !FestiveSeasonsState.look().halloween().bloodMoon()) {
      red = false;
      return;
    }
    Optional<Holder<WorldClock>> clock = level.dimensionType().defaultClock();
    red =
        clock.isPresent()
            && BloodMoonNights.isRed(level.clockManager().getInstance(clock.get()).totalTicks());
  }

  /** Reddens {@code colour}, the multiplier vanilla has just made for this frame's moon. */
  public static Vector4f tint(Vector4f colour) {
    return red ? colour.mul(1.0F, GREEN, BLUE, 1.0F) : colour;
  }
}
