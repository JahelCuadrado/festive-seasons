package com.einsteinmods.festiveseasons.client.night;

import net.minecraft.util.Mth;

/**
 * How a bat of a flock moves: straight on at {@code speedX/Y/Z} blocks per tick, fluttering up and
 * down and a little sideways ({@code phase} shifts each bat's beat), climbing in its second half.
 */
record BatFlight(double speedX, double speedY, double speedZ, int lifetime, int phase) {
  /** Ticks it takes to come into sight and to get lost in the distance. */
  static final int FAR_TICKS = 70;

  /** Blocks per tick it climbs once past the player. */
  private static final double CLIMB = 0.035;

  private static final float FLUTTER_RATE = 0.45F;
  private static final double FLUTTER_HEIGHT = 0.06;
  private static final double SWERVE = 0.03;

  double stepX(int age) {
    return speedX - speedZ * swerve(age);
  }

  double stepY(int age) {
    return speedY + FLUTTER_HEIGHT * Mth.sin(beat(age)) + (age > lifetime / 2 ? CLIMB : 0.0);
  }

  double stepZ(int age) {
    return speedZ + speedX * swerve(age);
  }

  private double swerve(int age) {
    return SWERVE * Mth.cos(beat(age) * 0.5F);
  }

  private float beat(int age) {
    return (age + phase) * FLUTTER_RATE;
  }
}
