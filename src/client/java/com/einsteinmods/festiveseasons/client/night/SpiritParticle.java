package com.einsteinmods.festiveseasons.client.night;

import com.einsteinmods.festiveseasons.core.NightVisitors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * A glowing spirit: an upright, see-through figure that drifts slowly, bobs and sways, glows in the
 * dark (full brightness) and leaves a faint trail of {@link WispParticle}s, fading in and out. It
 * turns only around the vertical axis, so it stays upright whatever the camera's pitch.
 */
final class SpiritParticle extends SingleQuadParticle {
  private static final float SIZE = 0.85F;
  private static final float MAX_ALPHA = 0.6F;
  private static final int FADE_TICKS = 40;
  private static final float BOB_RATE = 0.08F;
  private static final double BOB_HEIGHT = 0.012;
  private static final float SWAY = 0.08F;
  private static final int TICKS_PER_WISP = 3;

  private final TextureAtlasSprite wisp;

  SpiritParticle(
      ClientLevel level,
      double x,
      double y,
      double z,
      double driftX,
      double driftZ,
      int lifetime,
      TextureAtlasSprite sprite,
      TextureAtlasSprite wisp) {
    super(level, x, y, z, sprite);
    this.wisp = wisp;
    this.xd = driftX;
    this.zd = driftZ;
    this.lifetime = lifetime;
    this.hasPhysics = false;
    this.quadSize = SIZE;
    this.alpha = 0.0F;
  }

  @Override
  public FacingCameraMode getFacingCameraMode() {
    return FacingCameraMode.LOOKAT_Y;
  }

  @Override
  public void tick() {
    xo = x;
    yo = y;
    zo = z;
    oRoll = roll;
    if (age++ >= lifetime) {
      remove();
      return;
    }
    x += xd;
    y += BOB_HEIGHT * Mth.sin(age * BOB_RATE);
    z += zd;
    roll = SWAY * Mth.sin(age * BOB_RATE * 0.5F);
    alpha = MAX_ALPHA * NightVisitors.fade(age, lifetime, FADE_TICKS);
    if (age % TICKS_PER_WISP == 0 && alpha > 0.05F) {
      Minecraft.getInstance()
          .particleEngine
          .add(new WispParticle(level, x, y - SIZE * 0.6, z, alpha, wisp));
    }
  }

  @Override
  protected int getLightCoords(float partialTick) {
    return LightCoordsUtil.FULL_BRIGHT;
  }

  @Override
  protected Layer getLayer() {
    return Layer.TRANSLUCENT;
  }
}
