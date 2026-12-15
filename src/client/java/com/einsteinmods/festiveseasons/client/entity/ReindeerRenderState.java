package com.einsteinmods.festiveseasons.client.entity;

/**
 * Added to {@code LlamaRenderState} by {@code LlamaRenderStateMixin}: whether this reindeer is the
 * one with the glowing red nose. Filled in {@code LlamaRendererMixin} from the entity id, so one of
 * the trader's two llamas (spawned one after the other, consecutive ids) gets it.
 */
public interface ReindeerRenderState {
  boolean festiveseasons$hasRedNose();

  void festiveseasons$setRedNose(boolean redNose);
}
