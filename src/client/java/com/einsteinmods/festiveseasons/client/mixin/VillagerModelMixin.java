package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.entity.SantaHatLayer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A villager wearing the Santa hat does not also wear its profession or biome hat: {@code
 * VillagerModel}'s {@code hat} part (with its {@code hat_rim}) is where {@code
 * VillagerProfessionLayer} paints the straw hat, the fisherman's hat and the like, so it is hidden
 * at the end of {@code VillagerModel#setupAnim}. Models render deferred and call {@code setupAnim}
 * with their own state right before drawing, so the part is set (shown or hidden) for every entity
 * on every draw. Only villagers with villager data (not the wandering trader, whose Santa costume
 * keeps its beard on that shell); clothes stay. No allocation: the callback info is unused.
 */
@Mixin(VillagerModel.class)
abstract class VillagerModelMixin {
  @Unique private static final String HAT = "hat";

  @Shadow @Final private ModelPart head;

  /** Null on the no-hat models ({@code VILLAGER_NO_HAT}), whose head has no children. */
  @Unique private @Nullable ModelPart festiveseasons$hat;

  @Inject(method = "<init>", at = @At("TAIL"))
  private void festiveseasons$findHat(ModelPart root, CallbackInfo callbackInfo) {
    festiveseasons$hat = head.hasChild(HAT) ? head.getChild(HAT) : null;
  }

  @Inject(
      method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;)V",
      at = @At("TAIL"))
  private void festiveseasons$hideHatUnderSantaHat(
      VillagerRenderState state, CallbackInfo callbackInfo) {
    ModelPart hat = festiveseasons$hat;
    if (hat != null) {
      hat.visible = state.villagerData == null || !SantaHatLayer.isWornBy(state);
    }
  }
}
