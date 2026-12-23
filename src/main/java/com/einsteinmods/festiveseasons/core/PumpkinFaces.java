package com.einsteinmods.festiveseasons.core;

/**
 * Which face a carved pumpkin or jack o'lantern shows at Halloween. The answer depends only on the
 * block's coordinates, so a pumpkin keeps its face every time its chunk is rebuilt, and pumpkins
 * side by side usually differ.
 */
public final class PumpkinFaces {
  /** Faces of our own, drawn by {@code tools/make_textures.py}; vanilla's face is one more. */
  public static final int OWN_FACES = 5;

  /** {@link #pick} answer for vanilla's own face. */
  public static final int VANILLA_FACE = 0;

  private static final int SALT = 0x4C0FFEE5;

  private PumpkinFaces() {}

  /**
   * The face at {@code x, y, z}: {@link #VANILLA_FACE} or one of ours, numbered {@code 1} to {@link
   * #OWN_FACES}. Every face, vanilla's included, is equally likely.
   */
  public static int pick(int x, int y, int z) {
    return Hashing.below(Hashing.mix(x, y, z, SALT), OWN_FACES + 1);
  }
}
