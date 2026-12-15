package com.einsteinmods.festiveseasons.core;

/**
 * Picks one of the festive chest wrappings for a chest. Both halves of a double chest pass the same
 * two positions (in any order) and so get the same wrapping.
 */
public final class ChestVariants {
  private static final int SALT = 0x3C6EF372;

  private ChestVariants() {}

  /**
   * Variant in {@code [0, count)} for a chest at {@code packedPosition} whose other half (or
   * itself, when single) is at {@code partnerPackedPosition}; positions are {@code
   * BlockPos#asLong}.
   */
  public static int pick(long packedPosition, long partnerPackedPosition, int count) {
    long canonical = Math.min(packedPosition, partnerPackedPosition);
    int hash = Hashing.mix((int) (canonical >>> 32), (int) canonical, 0, SALT);
    return Hashing.below(hash, count);
  }
}
