package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.entity.ReindeerRenderState;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Carries the reindeer's red-nose flag from extraction to {@code ReindeerLayer}. */
@Mixin(LlamaRenderState.class)
abstract class LlamaRenderStateMixin implements ReindeerRenderState {
  @Unique private boolean festiveseasons$redNose;

  @Override
  public boolean festiveseasons$hasRedNose() {
    return festiveseasons$redNose;
  }

  @Override
  public void festiveseasons$setRedNose(boolean redNose) {
    festiveseasons$redNose = redNose;
  }
}
