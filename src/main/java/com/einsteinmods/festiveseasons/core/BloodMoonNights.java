package com.einsteinmods.festiveseasons.core;

/**
 * Which nights have a blood moon, from the day time alone: every player of a world sees the same.
 */
public final class BloodMoonNights {
  /** About one night in this many. */
  static final int NIGHTS_PER_BLOOD_MOON = 4;

  /** Nights are counted from noon to noon, so the moon never changes colour while it is up. */
  private static final int NOON = 6_000;

  private static final int SALT = 0x0B_100D;

  private BloodMoonNights() {}

  /** Whether the moon of the night around {@code dayTime} is red. Allocation-free. */
  public static boolean isRed(long dayTime) {
    long night = Math.floorDiv(dayTime - NOON, (long) SantaFlight.TICKS_PER_DAY);
    int hash = Hashing.mix((int) night, (int) (night >>> Integer.SIZE), 0, SALT);
    return Hashing.below(hash, NIGHTS_PER_BLOOD_MOON) == 0;
  }
}
