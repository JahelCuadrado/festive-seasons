package com.einsteinmods.festiveseasons.core;

/**
 * Which Halloween costume a monster wears, picked from its id: always the same for the same
 * monster, and half of them or more wear none, so a dressed one is still a surprise.
 */
public enum MobCostumes {
  NONE,
  PUMPKIN,
  KNIFE;

  /** One in this many mobs wears each costume. */
  static final int ONE_IN = 4;

  /** Spreads ids that only differ in a few bits (the finalizer of MurmurHash3). */
  private static int spread(int hash) {
    int mixed = hash;
    mixed ^= mixed >>> 16;
    mixed *= 0x85EBCA6B;
    mixed ^= mixed >>> 13;
    mixed *= 0xC2B2AE35;
    return mixed ^ (mixed >>> 16);
  }

  /**
   * The costume of the mob whose unique id hashes to {@code hash}; {@code knives} is false for
   * those that never wear the joke knife. Allocation-free.
   */
  public static MobCostumes of(int hash, boolean knives) {
    return switch (Math.floorMod(spread(hash), ONE_IN)) {
      case 0 -> PUMPKIN;
      case 1 -> knives ? KNIFE : NONE;
      default -> NONE;
    };
  }
}
