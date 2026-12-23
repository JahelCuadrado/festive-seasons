package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.entity.MobCostumeLayer;
import com.einsteinmods.festiveseasons.client.entity.SantaHatLayer;
import com.einsteinmods.festiveseasons.core.MobCostumes;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The zombie and skeleton side of {@code VillagerModelMixin}: {@code ZombieVillagerModel} inherits
 * {@code HumanoidModel#setupAnim}, and its {@code hat} part carries the profession and biome hats
 * of {@code VillagerProfessionLayer}; zombies' and skeletons' {@code hat} is their headwear shell,
 * inflated 0.75 on the drowned and stray outer layers ({@code DrownedOuterLayer}, {@code
 * SkeletonClothingLayer}), wider than the Santa hat's 0.6. It is hidden while the Santa hat is
 * drawn ({@code SantaHatLayer#isWornBy}, which is false for every other zombie or skeleton type).
 * The same goes for the Halloween pumpkin ({@code MobCostumeLayer#wornBy}). Vanilla never writes
 * that part's visibility for these (only players, illagers and armor stands, which are skipped by
 * the state check). Every other humanoid pays two {@code instanceof} per draw.
 */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
  @Shadow @Final public ModelPart hat;

  @Inject(
      method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
      at = @At("TAIL"))
  private void festiveseasons$hideHatUnderSantaHat(
      HumanoidRenderState state, CallbackInfo callbackInfo) {
    if (state instanceof ZombieRenderState || state instanceof SkeletonRenderState) {
      hat.visible =
          !SantaHatLayer.isWornBy(state) && MobCostumeLayer.wornBy(state) != MobCostumes.PUMPKIN;
    }
  }
}
