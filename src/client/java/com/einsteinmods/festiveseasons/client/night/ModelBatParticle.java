package com.einsteinmods.festiveseasons.client.night;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.core.NightVisitors;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.BatRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;

/**
 * A bat of a flock drawn as vanilla's own bat: its model, texture (a resource pack's too) and
 * flying animation, through a {@link BatRenderState} filled in here. There is no bat entity: nobody
 * else sees it and nothing can touch it.
 */
final class ModelBatParticle extends Particle {
  /** Drawn by {@link ModelBatGroup}. */
  static final ParticleRenderType GROUP =
      new ParticleRenderType(FestiveSeasons.id("model_bats").toString(), "FB");

  /** Lit a little by itself: with the night's own light a brown bat is lost against the sky. */
  private static final int LIGHT = LightCoordsUtil.pack(11, 0);

  private final BatFlight flight;
  private final BatRenderState state = new BatRenderState();

  ModelBatParticle(ClientLevel level, double x, double y, double z, BatFlight flight) {
    super(level, x, y, z);
    this.flight = flight;
    this.lifetime = flight.lifetime();
    this.hasPhysics = false;
    state.entityType = EntityTypes.BAT;
    state.lightCoords = LIGHT;
    state.bodyRot = (float) (Mth.atan2(-flight.speedX(), flight.speedZ()) * Mth.RAD_TO_DEG);
    state.flyAnimationState.start(-flight.phase());
  }

  @Override
  public void tick() {
    xo = x;
    yo = y;
    zo = z;
    if (age++ >= lifetime) {
      remove();
      return;
    }
    x += flight.stepX(age);
    y += flight.stepY(age);
    z += flight.stepZ(age);
  }

  /** This frame's look, placed relative to the camera; the same object every frame. */
  BatRenderState extract(double cameraX, double cameraY, double cameraZ, float partialTick) {
    state.x = Mth.lerp(partialTick, xo, x) - cameraX;
    state.y = Mth.lerp(partialTick, yo, y) - cameraY;
    state.z = Mth.lerp(partialTick, zo, z) - cameraZ;
    state.ageInTicks = age + partialTick;
    state.scale = NightVisitors.fade(age, lifetime, BatFlight.FAR_TICKS);
    return state;
  }

  boolean isInView(Frustum frustum) {
    return frustum.pointInFrustum(x, y, z);
  }

  @Override
  public ParticleRenderType getGroup() {
    return GROUP;
  }
}
