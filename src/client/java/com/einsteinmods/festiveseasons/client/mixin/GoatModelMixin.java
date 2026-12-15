package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.entity.GoatReindeerLayer;
import net.minecraft.client.model.animal.goat.GoatModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.GoatRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reindeer goats wear antlers instead of horns: {@code GoatModel#setupAnim} shows each horn from
 * {@code GoatRenderState#hasLeftHorn} / {@code hasRightHorn}; right after it both horns are hidden
 * while the goat is drawn as a reindeer ({@code GoatReindeerLayer} draws an antler for each horn
 * the goat still has). Models render deferred and run {@code setupAnim} with each submit's state
 * right before drawing, so this is set per goat on every draw. Only the model part's visibility
 * changes; the goat keeps its horns. No allocation: the callback info is unused.
 */
@Mixin(GoatModel.class)
abstract class GoatModelMixin {
  @Unique private static final String HEAD = "head";
  @Unique private static final String LEFT_HORN = "left_horn";
  @Unique private static final String RIGHT_HORN = "right_horn";

  @Unique private ModelPart festiveseasons$leftHorn;
  @Unique private ModelPart festiveseasons$rightHorn;

  @Inject(method = "<init>", at = @At("TAIL"))
  private void festiveseasons$findHorns(ModelPart root, CallbackInfo callbackInfo) {
    ModelPart head = root.getChild(HEAD);
    festiveseasons$leftHorn = head.getChild(LEFT_HORN);
    festiveseasons$rightHorn = head.getChild(RIGHT_HORN);
  }

  @Inject(
      method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/GoatRenderState;)V",
      at = @At("TAIL"))
  private void festiveseasons$hideHornsUnderAntlers(
      GoatRenderState state, CallbackInfo callbackInfo) {
    if (GoatReindeerLayer.isReindeer(state)) {
      festiveseasons$leftHorn.visible = false;
      festiveseasons$rightHorn.visible = false;
    }
  }
}
