package com.einsteinmods.festiveseasons.core;

/**
 * Stable, well-mixed integer hashes of block coordinates: the same input looks the same forever.
 */
public final class Hashing {
  private Hashing() {}

  /** Murmur3-style finaliser over the three coordinates and a salt. */
  public static int mix(int x, int y, int z, int salt) {
    int hash = salt;
    hash = round(hash, x);
    hash = round(hash, y);
    hash = round(hash, z);
    hash ^= hash >>> 16;
    hash *= 0x85EBCA6B;
    hash ^= hash >>> 13;
    hash *= 0xC2B2AE35;
    hash ^= hash >>> 16;
    return hash;
  }

  /** {@code mix} reduced to {@code [0, bound)}. */
  public static int below(int hash, int bound) {
    return Integer.remainderUnsigned(hash, bound);
  }

  private static int round(int hash, int value) {
    int mixed = value * 0xCC9E2D51;
    mixed = Integer.rotateLeft(mixed, 15);
    mixed *= 0x1B873593;
    return Integer.rotateLeft(hash ^ mixed, 13) * 5 + 0xE6546B64;
  }
}
