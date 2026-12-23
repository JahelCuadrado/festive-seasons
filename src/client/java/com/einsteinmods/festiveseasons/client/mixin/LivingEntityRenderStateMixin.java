package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.entity.MobCostumeState;
import com.einsteinmods.festiveseasons.core.MobCostumes;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Carries a mob's Halloween costume from extraction to {@code MobCostumeLayer}. */
@Mixin(LivingEntityRenderState.class)
abstract class LivingEntityRenderStateMixin implements MobCostumeState {
  @Unique private MobCostumes festiveseasons$costume = MobCostumes.NONE;

  @Override
  public MobCostumes festiveseasons$mobCostume() {
    return festiveseasons$costume;
  }

  @Override
  public void festiveseasons$setMobCostume(MobCostumes costume) {
    festiveseasons$costume = costume;
  }
}
