package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.core.MobCostumes;

/**
 * Added to {@code LivingEntityRenderState} by {@code LivingEntityRenderStateMixin}: the Halloween
 * costume picked for this mob ({@link MobCostumeLayer}), filled in {@code
 * LivingEntityRendererMixin} from the entity's unique id, which render states do not carry.
 */
public interface MobCostumeState {
  MobCostumes festiveseasons$mobCostume();

  void festiveseasons$setMobCostume(MobCostumes costume);
}
