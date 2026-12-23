package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.entity.ReaperTrader;
import com.einsteinmods.festiveseasons.client.entity.ReindeerRenderState;
import com.einsteinmods.festiveseasons.client.entity.SantaTrader;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.LlamaRenderer;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.equine.Llama;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The wandering trader's llamas drawn as reindeer: {@code LlamaRenderer#getTextureLocation} returns
 * the reindeer skin for adult trader llamas ({@code LlamaRenderState#isTraderLlama}, filled by
 * {@code LlamaRenderer#extractRenderState} from {@code Llama#isTraderLlama}); ordinary llamas keep
 * theirs. Extraction also marks the llama with the red nose: the one with an even entity id.
 */
@Mixin(LlamaRenderer.class)
abstract class LlamaRendererMixin {
  @ModifyReturnValue(
      method =
          "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/LlamaRenderState;)Lnet/minecraft/resources/Identifier;",
      at = @At("RETURN"))
  private Identifier festiveseasons$reindeerSkin(
      Identifier original, @Local(argsOnly = true) LlamaRenderState state) {
    return SantaTrader.isReindeer(state)
        ? SantaTrader.REINDEER
        : ReaperTrader.isDressed(state) ? ReaperTrader.LLAMA : original;
  }

  @ModifyExpressionValue(
      method =
          "extractRenderState(Lnet/minecraft/world/entity/animal/equine/Llama;Lnet/minecraft/client/renderer/entity/state/LlamaRenderState;F)V",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/entity/animal/equine/Llama;isTraderLlama()Z"))
  private boolean festiveseasons$markRedNose(
      boolean traderLlama,
      @Local(argsOnly = true) Llama llama,
      @Local(argsOnly = true) LlamaRenderState state) {
    if (state instanceof ReindeerRenderState reindeer) {
      reindeer.festiveseasons$setRedNose(traderLlama && (llama.getId() & 1) == 0);
    }
    return traderLlama;
  }
}
