package com.einsteinmods.festiveseasons.client.night;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.particle.v1.ParticleGroupRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.BatRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the {@link ModelBatParticle}s with vanilla's bat renderer, the way vanilla's {@code
 * ItemPickupParticleGroup} draws a picked up item: a render state handed to {@code
 * EntityRenderDispatcher#submit}, without an entity. Costs nothing while no bat is flying (vanilla
 * skips empty groups); while a flock passes, one bat model per bat in view.
 */
public final class ModelBatGroup extends ParticleGroup<ModelBatParticle> {
  private final State state = new State(new ArrayList<>());

  private ModelBatGroup(ParticleEngine engine) {
    super(engine);
  }

  public static void register() {
    ParticleGroupRegistry.register(ModelBatParticle.GROUP, ModelBatGroup::new);
  }

  @Override
  public ParticleGroupRenderState extractRenderState(
      Frustum frustum, Camera camera, float partialTickTime) {
    Vec3 eye = camera.position();
    state.bats.clear();
    for (ModelBatParticle bat : particles) {
      if (bat.isInView(frustum)) {
        state.bats.add(bat.extract(eye.x, eye.y, eye.z, partialTickTime));
      }
    }
    return state;
  }

  private record State(List<BatRenderState> bats) implements ParticleGroupRenderState {
    @Override
    public void submit(SubmitNodeCollector collector, CameraRenderState camera) {
      EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
      PoseStack pose = new PoseStack();
      for (BatRenderState bat : bats) {
        dispatcher.submit(bat, camera, bat.x, bat.y, bat.z, pose, collector);
      }
    }

    @Override
    public void clear() {
      bats.clear();
    }
  }
}
