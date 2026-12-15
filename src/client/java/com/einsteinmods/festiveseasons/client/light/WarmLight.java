package com.einsteinmods.festiveseasons.client.light;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Warmer block light: scales the block-light tint the lightmap shader mixes into mid light levels
 * ({@code lightmap.fsh}: {@code mix(BlockLightTint, vec3(1.0), 0.9 * parabolicMixFactor(level))}).
 * Only the colour moves: red up, green and blue down, chosen so the tint's luminance (Rec. 709)
 * stays the same as vanilla's (0.86 for the overworld's default), and the light level, the level
 * curve and the full-bright ends of the lightmap are untouched.
 *
 * <p>Runs when vanilla refreshes the lightmap, at most once per client tick, on the render thread:
 * three multiplications into one reused vector, no allocation.
 */
public final class WarmLight {
  private static final float RED = 1.2F;
  private static final float GREEN = 0.95F;
  private static final float BLUE = 0.65F;

  /** Reused for every refresh; only the render thread extracts and uploads the lightmap. */
  private static final Vector3f WARM_TINT = new Vector3f();

  private WarmLight() {}

  /**
   * The tint to upload instead of {@code vanilla} (never modified: it may be a shared constant).
   */
  public static Vector3fc tint(Vector3fc vanilla) {
    if (!FestiveSeasonsState.look().warmLight()) {
      return vanilla;
    }
    return WARM_TINT.set(vanilla.x() * RED, vanilla.y() * GREEN, vanilla.z() * BLUE);
  }
}
